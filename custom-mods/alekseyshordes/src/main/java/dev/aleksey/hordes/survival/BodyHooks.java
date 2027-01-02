package dev.aleksey.hordes.survival;

import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.defense.HomeRules;
import dev.aleksey.hordes.gear.GearDamage;
import dev.aleksey.hordes.gear.GearScaling;
import dev.aleksey.hordes.gear.GearTuning;
import dev.aleksey.hordes.infection.Revenant;
import dev.aleksey.hordes.loot.LootPlace;
import dev.aleksey.hordes.loot.Scavenge;
import dev.aleksey.hordes.loot.SupplyCrateBlockEntity;
import dev.aleksey.hordes.mob.BlightedKind;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.GravewardenEntity;
import dev.aleksey.hordes.mob.WorldSpawner;
import dev.aleksey.hordes.mob.WorldWalkers;
import dev.aleksey.hordes.sleep.Sleepers;
import dev.aleksey.hordes.swarm.SwarmMob;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.gear.Carrier;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the Survival mod asks about this world: our light, armor and zombie tiers, and where the nearest horde is. */
public final class BodyHooks implements SurvivalHooks {
    /** This many zombies this close together are a horde. */
    private static final int HORDE = 4, TOGETHER = 16;
    private static final int GATHERED = 8, ARENA = 64;

    @Override
    public boolean nearLight(ServerPlayer p, int blocks) {
        for (DefenseRegistry.Entry e : DefenseRegistry.get(p.server).entries()) {
            if (e.dimension().equals(p.level().dimension()) && e.pos().closerToCenterThan(p.position(), blocks)) return true;
        }
        return false;
    }

    @Override
    public boolean noSleepTonight(ServerPlayer p) {
        return dev.aleksey.hordes.director.HordeDirector.hordeTonight(p.server, p.level().getDayTime());
    }

    @Override
    public int armorTier(ItemStack stack) {
        return stack.is(GearDamage.POWER_ARMOR) ? GearTuning.POWER_ARMOR_TIER : -1;
    }

    @Override
    public boolean gun(ItemStack stack) { return GearScaling.gunTier(stack) >= 0; }

    @Override
    public boolean longGun(ItemStack stack) { return GearScaling.longGun(stack); }

    @Override
    public boolean storable(ItemStack stack) { return !HomeRules.isBound(stack); }

    @Override
    public int attackerTier(Entity attacker) { return attacker instanceof Zombie z ? GearDamage.mobTier(z) : attacker instanceof GravewardenEntity ? GearTuning.BOSS_TIER : 1; }

    /** On a zombie, in its saved data: it surely wears something (/horde loot dead). */
    public static final String DRESSED = "ah_dressed";

    /** What a dead zombie was: its tier, whether it was a soldier, and the place it belonged to, which dresses it. */
    @Override
    public @Nullable CompoundTag dead(LivingEntity mob) {
        if (!(mob instanceof Zombie z)) return null;
        CompoundTag about = new CompoundTag();
        about.putInt("Tier", GearDamage.mobTier(z));
        if (z.getTags().contains(Revenant.TAG)) return null;
        about.putBoolean("Soldier", z instanceof BlightedZombie b && switch (b.kind()) {
            case ARMORED, CAPTAIN, JUGGERNAUT -> true;
            default -> false;
        });
        about.putString("Place", about.getBoolean("Soldier") ? "army" : z instanceof BlightedZombie b && b.kind() == BlightedKind.MINER ? "work"
                : z.level() instanceof ServerLevel level ? LootPlace.at(level, Sleepers.home(z)) : "street");
        if (z.getPersistentData().getBoolean(DRESSED)) about.putBoolean("Dressed", true);
        return about;
    }

    /** Pools dead_* of scripts/gen-loot-tables.py. Its clothes are worn; with a bag on its back it carried more. */
    @Override
    public List<ItemStack> searchDead(ServerLevel level, BlockPos at, CompoundTag about, @Nullable ServerPlayer who) {
        int tier = about.getInt("Tier");
        String place = about.getString("Place");
        List<ItemStack> out = new ArrayList<>(Scavenge.body(level, about.getBoolean("Dressed") ? "dressed" : "dead_clothes", tier, place, who));
        for (ItemStack piece : out) if (piece.isDamageableItem()) piece.setDamageValue(piece.getMaxDamage() * (30 + level.random.nextInt(60)) / 100);
        String pockets = about.getBoolean("Soldier") ? "dead_soldier" : "dead_pockets";
        int rolls = out.stream().anyMatch(Carrier::is) ? 4 : 1;
        for (int i = 0; i < rolls; i++) out.addAll(Scavenge.body(level, pockets, tier, place, who));
        return out;
    }

    /** Searched boxes count only once a player has put something in. */
    @Override
    public boolean playersBox(BaseContainerBlockEntity box) { return !(box instanceof SupplyCrateBlockEntity crate) || crate.playersBox(); }

    @Override
    public boolean inArena(ServerPlayer p) {
        return dev.aleksey.hordes.hotzone.arena.Arenas.inside(p) || !p.serverLevel().getEntitiesOfClass(GravewardenEntity.class, p.getBoundingBox().inflate(ARENA),
                g -> g.isAlive() && !g.getTags().contains(GravewardenEntity.TAG_ASLEEP)).isEmpty();
    }

    @Override
    public @Nullable Vec3 nearestHorde(ServerPlayer p, int within, int distance) {
        ServerLevel level = p.serverLevel();
        List<BlightedZombie> all = level.getEntitiesOfClass(BlightedZombie.class, p.getBoundingBox().inflate(within), Entity::isAlive);
        BlightedZombie best = null;
        for (BlightedZombie z : all) {
            if (best != null && z.distanceToSqr(p) >= best.distanceToSqr(p)) continue;
            if (all.stream().filter(o -> o.closerThan(z, TOGETHER)).limit(HORDE).count() == HORDE) best = z;
        }
        Vec3 horde = best != null ? best.position() : gather(level, p);
        if (horde == null) return null;
        // on the near side first, then around
        double toward = Math.atan2(p.getZ() - horde.z, p.getX() - horde.x);
        for (int i = 0; i < 16; i++) {
            double angle = toward + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 8;
            Vec3 at = stand(level, p, horde.x + Math.cos(angle) * distance, horde.y, horde.z + Math.sin(angle) * distance);
            if (at != null) return at;
        }
        return horde; // a tight place: right among them
    }

    /** Free ground there, at most 6 blocks higher or lower. */
    private static @Nullable Vec3 stand(ServerLevel level, Entity who, double x, double y, double z) {
        for (int i = 0; i < 13; i++) {
            BlockPos at = BlockPos.containing(x, y + (i % 2 == 0 ? i / 2 : -(i + 1) / 2), z);
            Vec3 feet = Vec3.atBottomCenterOf(at);
            if (level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP) && level.getFluidState(at).isEmpty()
                    && level.noCollision(who, who.getType().getDimensions().makeBoundingBox(feet))) return feet;
        }
        return null;
    }

    /** Nobody around: a herd turns up a little way off, or underground a few walkers right here. */
    private static @Nullable Vec3 gather(ServerLevel level, ServerPlayer p) {
        for (int i = 0; i < 6; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            BlockPos at = BlockPos.containing(p.getX() + Math.cos(angle) * 32, p.getY(), p.getZ() + Math.sin(angle) * 32);
            if (!level.isLoaded(at) || !level.canSeeSky(p.blockPosition())) continue;
            BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            if (WorldSpawner.herd(level, top, GATHERED, null) >= HORDE) return Vec3.atBottomCenterOf(top);
        }
        int n = 0;
        for (int i = 0; i < 60 && n < GATHERED; i++) {
            Vec3 at = stand(level, p, p.getX() + level.random.nextInt(17) - 8, p.getY(), p.getZ() + level.random.nextInt(17) - 8);
            BlightedZombie z = at == null || at.closerThan(p.position(), 4) ? null : ModEntities.REGULAR_WALKER.get().create(level);
            if (z == null) continue;
            z.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360f, 0f);
            z.addTag(WorldSpawner.TAG);
            z.finalizeSpawn(level, level.getCurrentDifficultyAt(z.blockPosition()), MobSpawnType.EVENT, null);
            int tier = WorldWalkers.pickTier(level, level.random);
            z.setWorldTier(tier, tier);
            if (level.addFreshEntity(z)) n++;
        }
        return n == 0 ? null : p.position();
    }

    @Override
    public void wakeHorde(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (BlightedZombie z : level.getEntitiesOfClass(BlightedZombie.class, new AABB(p.blockPosition()).inflate(24), Entity::isAlive)) {
            if (Sleepers.isAsleep(z)) {
                Sleepers.wake(level, z, p.position(), p.getUUID());
                continue;
            }
            z.setTarget(p);
            ((SwarmMob) z).ah$setSeen(level.getGameTime(), p.blockPosition());
        }
    }
}
