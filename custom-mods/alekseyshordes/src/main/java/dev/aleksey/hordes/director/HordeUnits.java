package dev.aleksey.hordes.director;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.mob.BlightedKind;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.ZombieHorse;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * Which Blighted each horde class sends. They are the elite of a horde; most of it is regular infected
 * ({@link dev.aleksey.hordes.mob.RegularMix}, shares in the config). Signature powers for these kinds hook in at mob.Abilities (docs: night-loop-design.md drafts 11-14). Campaign weeks use fixed mixes; in
 * endless every class climbs its own ladder, one rung per two weeks ({@link NightPlan#rungs}):
 * Soldier walker, armored, heavy soldier. Cavalry runner, rider, armored rider, steed, warband lancer. Tank brute to
 * juggernaut. Commander screamer or captain, captains gain rank. Ranged spitter on foot, then on horseback. Breacher
 * miner to driller, bloater to fast bloater to mounted bloater.
 * Higher rungs are the same Blighted mobs with a rank: a name, better stats and a tag the abilities read.
 */
public final class HordeUnits {
    private HordeUnits() {}

    /** Tag on drillers: the miner ability digs much faster with it. */
    public static final String DRILLER = "ah_driller";
    private static final String MOUNT = "ah_mount";
    /** Persistent data key on mounts: game time since they have no rider. */
    private static final String EMPTY_SINCE = "ah_empty_since";
    /** Mounts without a rider (dismounted at a wall, or the rider died) vanish after this many ticks. */
    private static final int STRAY_TICKS = 200;

    public enum Mount { NONE, PLAIN, ARMORED }

    /** Stat upgrades of a ladder rung on top of the base mob. Multipliers are 1 for no change. */
    private enum Rank {
        BASE(null, 1, 1, 1, 0),
        HEAVY_SOLDIER("Heavy Soldier", 1.8, 1.4, 1, 6),
        ARMORED_RIDER("Armored Rider", 1.3, 1.2, 1, 0),
        LANCER("Warband Lancer", 1.5, 1.3, 1.1, 6),
        CAPTAIN_VETERAN("Veteran Captain", 1.4, 1.2, 1, 3),
        CAPTAIN_WARLORD("Warlord", 2.0, 1.4, 1, 6),
        DRILLER("Driller", 1.8, 1.5, 1, 4),
        FAST_BLOATER("Swift Bloater", 1, 1, 1.6, 0);

        final String title;
        final double health, damage, speed, armor;

        Rank(String title, double health, double damage, double speed, double armor) {
            this.title = title;
            this.health = health;
            this.damage = damage;
            this.speed = speed;
            this.armor = armor;
        }
    }

    public record Unit(EntityType<BlightedZombie> type, Rank rank, Mount mount) {}

    private static Unit foot(Supplier<EntityType<BlightedZombie>> type, Rank rank) { return new Unit(type.get(), rank, Mount.NONE); }

    private static Unit foot(Supplier<EntityType<BlightedZombie>> type) { return foot(type, Rank.BASE); }

    static Unit pick(NightPlan.HordeClass cls, int week, RandomSource rnd) {
        int tier = NightPlan.tier(week), rungs = NightPlan.rungs(week);
        return switch (cls) {
            case SOLDIER -> switch (Math.min(2, (tier >= 2 && rnd.nextInt(100) < 40 ? 1 : 0) + rungs)) {
                case 0 -> foot(ModEntities.BLIGHTED_WALKER);
                case 1 -> foot(ModEntities.BLIGHTED_ARMORED);
                default -> foot(ModEntities.BLIGHTED_ARMORED, Rank.HEAVY_SOLDIER);
            };
            case CAVALRY -> cavalry(week, tier, rungs, rnd);
            // Juggernauts take over slowly (10% more per rung, at most 60%): a night of only 400 HP mobs would never end.
            case TANK -> tier >= 5 && rnd.nextInt(100) < Math.min(60, 6 + 10 * rungs)
                    ? foot(ModEntities.BLIGHTED_JUGGERNAUT) : foot(ModEntities.BLIGHTED_BRUTE);
            case COMMANDER -> tier < 4 || rnd.nextInt(100) >= 40 ? foot(ModEntities.BLIGHTED_SCREAMER)
                    : foot(ModEntities.BLIGHTED_CAPTAIN, rungs >= 3 ? Rank.CAPTAIN_WARLORD : rungs >= 1 ? Rank.CAPTAIN_VETERAN : Rank.BASE);
            case RANGED -> new Unit(ModEntities.BLIGHTED_SPITTER.get(), Rank.BASE,
                    rungs >= 1 && rnd.nextInt(100) < 30 * rungs ? Mount.PLAIN : Mount.NONE);
            case BREACHER -> {
                if (tier < 2 || rnd.nextBoolean()) yield foot(ModEntities.BLIGHTED_MINER, rungs >= 1 ? Rank.DRILLER : Rank.BASE);
                yield new Unit(ModEntities.BLIGHTED_BLOATER.get(), rungs >= 1 ? Rank.FAST_BLOATER : Rank.BASE,
                        rungs >= 3 && rnd.nextBoolean() ? Mount.PLAIN : Mount.NONE);
            }
        };
    }

    /** Runners until night 3, half riders on night 4, riders on night 5, then steeds with the first lancers. */
    private static Unit cavalry(int week, int tier, int rungs, RandomSource rnd) {
        int night = NightPlan.nightNumber(week);
        if (night <= 3 || (night == 4 && rnd.nextBoolean())) return foot(ModEntities.BLIGHTED_RUNNER);
        if (night <= 5) return new Unit(ModEntities.BLIGHTED_WALKER.get(), Rank.BASE, Mount.PLAIN);
        int roll = rnd.nextInt(100);
        if (roll < Math.min(100, 20 + 25 * rungs)) return foot(ModEntities.BLIGHTED_STEED, Rank.LANCER);
        if (roll >= 80) return new Unit(ModEntities.BLIGHTED_ARMORED.get(), Rank.ARMORED_RIDER, Mount.ARMORED);
        return foot(ModEntities.BLIGHTED_STEED);
    }

    static void applyRank(BlightedZombie mob, Unit unit) {
        Rank r = unit.rank();
        if (r == Rank.BASE) return;
        HordeDirector.add(mob.getAttribute(Attributes.MAX_HEALTH), "rank_hp", r.health - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        HordeDirector.add(mob.getAttribute(Attributes.ATTACK_DAMAGE), "rank_damage", r.damage - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        HordeDirector.add(mob.getAttribute(Attributes.MOVEMENT_SPEED), "rank_speed", r.speed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        HordeDirector.add(mob.getAttribute(Attributes.ARMOR), "rank_armor", r.armor, AttributeModifier.Operation.ADD_VALUE);
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomName(Component.literal(r.title)); // shown by the info panel and when looked at
        if (mob.kind() == BlightedKind.MINER) mob.addTag(DRILLER);
    }

    /** Adds the mob on a zombie horse. The rider steers it (vanilla), and gets off at a wall (BreachGoal). */
    static void addMounted(ServerLevel level, BlightedZombie rider, Mount kind) {
        ZombieHorse horse = EntityType.ZOMBIE_HORSE.create(level);
        if (horse == null) { level.addFreshEntity(rider); return; }
        horse.moveTo(rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), 0f);
        horse.setTamed(true); // an untamed horse throws its rider off
        horse.setPersistenceRequired();
        horse.addTag(MOUNT);
        var speed = horse.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(kind == Mount.ARMORED ? 0.28 : 0.32);
        var follow = horse.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) follow.setBaseValue(110); // the horse's own range limits the routes the rider asks for
        var hp = horse.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(kind == Mount.ARMORED ? 50 : 25);
        var armor = horse.getAttribute(Attributes.ARMOR);
        if (armor != null) armor.setBaseValue(kind == Mount.ARMORED ? 10 : 0);
        horse.setHealth(horse.getMaxHealth());
        rider.startRiding(horse, true);
        level.addFreshEntityWithPassengers(horse);
    }

    /** Horde horses that lost their rider vanish after a while, so they never pile up around a base. */
    static void removeStrayMounts(ServerLevel level) {
        long now = level.getGameTime();
        for (ZombieHorse h : level.getEntities(EntityTypeTest.forClass(ZombieHorse.class), e -> e.isAlive() && e.getTags().contains(MOUNT))) {
            var data = h.getPersistentData();
            if (h.isVehicle()) { data.remove(EMPTY_SINCE); continue; }
            if (!data.contains(EMPTY_SINCE)) { data.putLong(EMPTY_SINCE, now); continue; }
            if (now - data.getLong(EMPTY_SINCE) < STRAY_TICKS) continue;
            level.sendParticles(ParticleTypes.POOF, h.getX(), h.getY() + 0.8, h.getZ(), 12, 0.5, 0.5, 0.5, 0.02);
            h.discard();
        }
    }
}
