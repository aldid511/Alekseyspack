package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.breach.BreachEvents;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.swarm.Senses;
import dev.aleksey.hordes.swarm.Swarm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

/**
 * One signature power per Blighted kind that had none: the scout marks you, the stalker leaps from where you are not
 * looking, the screamer's scream hurts your hearts, the captain turns regulars into weaker Blighted, the bloater leaves
 * blighted ground, spit eats turrets and nothing slows a juggernaut. Every one that can hurt is warned first, and a stun
 * breaks the warning off. Numbers: "blighted_powers" in alekseyshordes-world-walkers.toml.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BlightedPowers {
    private static final String T = "ab_pt", CD = "ab_pcd", MADE = "ab_made";
    /** How often each power has landed since the server started, for /horde power status and the smoke test. */
    public static final Map<String, Integer> FIRED = new java.util.TreeMap<>();

    private static final DustParticleOptions VIRUS = new DustParticleOptions(new Vector3f(0.35f, 0.9f, 0.15f), 1.4f);
    private static final Map<UUID, Long> MARKED = new HashMap<>();
    private static final Map<UUID, List<UUID>> RECRUITS = new HashMap<>();

    private record Ground(ServerLevel level, Vec3 at, long until) {}

    private static final List<Ground> GROUND = new ArrayList<>();
    private static final double GROUND_RADIUS = 3.5;

    private BlightedPowers() {}

    /** Every server tick of a Blighted that is not stunned. */
    public static void tick(BlightedZombie z, ServerLevel level) {
        if (!WorldConfig.POWERS.get()) return;
        CompoundTag d = z.getPersistentData();
        int cd = d.getInt(CD);
        if (cd > 0) d.putInt(CD, cd - 1);
        switch (z.kind()) {
            case WALKER -> mark(z, level, d, d.getInt(T), cd);
            case RUNNER -> leap(z, level, d, d.getInt(T), cd);
            case SCREAMER -> scream(z, level, d, d.getInt(T), cd);
            case CAPTAIN -> recruit(z, level, d, d.getInt(T), cd);
            default -> { }
        }
    }

    /** A stun breaks off the warning, and the power has to wait before it starts again. */
    public static void interrupt(BlightedZombie z) {
        CompoundTag d = z.getPersistentData();
        if (d.getInt(T) == 0) return;
        d.putInt(T, 0);
        d.putInt(CD, 100);
        RECRUITS.remove(z.getUUID());
    }

    private static void done(CompoundTag d, int cooldown) {
        d.putInt(T, 0);
        d.putInt(CD, cooldown);
    }

    // ---- scout: marks you; every zombie around it then knows where you are ---------------------------------------
    private static void mark(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        LivingEntity target = z.getTarget();
        if (t > 0) {
            if (!valid(target) || !z.hasLineOfSight(target)) { done(d, 100); return; } // broke line of sight
            z.getNavigation().stop();
            z.getLookControl().setLookAt(target, 30f, 30f);
            d.putInt(T, t + 1);
            if (t % 4 == 0) line(level, z.getEyePosition(), target.getEyePosition().add(0, -0.4, 0), ParticleTypes.END_ROD);
            if (t >= WorldConfig.MARK_WARNING.get()) {
                done(d, WorldConfig.MARK_COOLDOWN.get() * 20);
                landMark(z, level, target);
            }
            return;
        }
        if (cd > 0 || z.tickCount % 10 != 0 || !valid(target) || z.distanceToSqr(target) > 24 * 24 || !z.hasLineOfSight(target)) return;
        // one scout at a time per player
        if (MARKED.getOrDefault(target.getUUID(), 0L) > level.getGameTime()) return;
        MARKED.put(target.getUUID(), level.getGameTime() + WorldConfig.MARK_SECONDS.get() * 20L);
        d.putInt(T, 1);
        z.play("claw");
        sound(level, z, SoundEvents.WARDEN_SONIC_CHARGE, 2.0f, 1.4f);
        warn(target, "message.alekseyshordes.power.mark");
    }

    private static void landMark(BlightedZombie z, ServerLevel level, LivingEntity target) {
        fired("mark");
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, WorldConfig.MARK_SECONDS.get() * 20, 0));
        sound(level, z, SoundEvents.BELL_RESONATE, 2.0f, 0.6f);
        BlockPos where = target.blockPosition();
        for (Mob m : level.getEntitiesOfClass(Mob.class, z.getBoundingBox().inflate(48, 24, 48))) {
            if (!(m instanceof BlightedZombie) || m == z) continue;
            if (m.getTags().contains(HordeDirector.TAG)) {
                if (m.getTarget() == null && m.distanceToSqr(target) < 32 * 32) m.setTarget(target);
            } else {
                Swarm.suspect(m, where);
            }
        }
    }

    // ---- stalker: leaps at you while you look the other way ------------------------------------------------------
    private static void leap(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        LivingEntity target = z.getTarget();
        if (t > 0) {
            // turning to face it makes it think again
            if (!valid(target) || watched(target, z)) { done(d, 60); return; }
            z.getNavigation().stop();
            z.getLookControl().setLookAt(target, 60f, 60f);
            d.putInt(T, t + 1);
            if (t % 3 == 0) level.sendParticles(ParticleTypes.SMOKE, z.getX(), z.getY() + 0.3, z.getZ(), 6, 0.3, 0.1, 0.3, 0.01);
            if (t >= WorldConfig.LEAP_WARNING.get()) {
                done(d, WorldConfig.LEAP_COOLDOWN.get() * 20);
                Vec3 way = target.position().subtract(z.position());
                Vec3 flat = way.multiply(1, 0, 1);
                double push = Math.min(1.4, 0.2 + flat.length() * 0.12);
                z.setDeltaMovement(flat.normalize().scale(push).add(0, 0.42 + Math.max(0, way.y) * 0.08, 0));
                z.hasImpulse = true;
                z.play("pounce");
                sound(level, z, SoundEvents.PHANTOM_SWOOP, 1.4f, 0.8f);
                fired("leap");
            }
            return;
        }
        if (cd > 0 || z.tickCount % 5 != 0 || !valid(target) || !z.onGround()) return;
        double dist = z.distanceTo(target);
        if (dist < 4 || dist > 10 || watched(target, z) || !z.hasLineOfSight(target)) return;
        d.putInt(T, 1);
        sound(level, z, SoundEvents.CAT_HISS, 1.8f, 0.5f);
    }

    /** Whether the target faces the mob, roughly the middle of its view. */
    private static boolean watched(LivingEntity target, Entity mob) {
        Vec3 look = target.getViewVector(1f).multiply(1, 0, 1).normalize();
        Vec3 way = mob.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        return look.dot(way) > 0.4;
    }

    // ---- screamer: a long breath, then a scream that goes for your will to fight and enrages its own -------------
    private static void scream(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        int breath = WorldConfig.SCREAM_BREATH.get();
        double radius = WorldConfig.SCREAM_RADIUS.get();
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            if (t < breath && t % 3 == 0) {
                // air and virus being drawn in: a ring that closes on her
                double r = 3.0 * (1 - (double) t / breath) + 0.4;
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * 2 * i / 12;
                    level.sendParticles(VIRUS, z.getX() + Math.cos(a) * r, z.getY() + 1.4, z.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
                }
            }
            if (t == breath - 10) z.play("scream");
            if (t == breath) landScream(z, level, radius);
            if (t >= breath + 30) done(d, 400);
            return;
        }
        LivingEntity target = z.getTarget();
        if (cd > 0 || !valid(target) || z.distanceToSqr(target) > 30 * 30) return;
        d.putInt(T, 1);
        sound(level, z, SoundEvents.WARDEN_ROAR, 1.5f, 1.8f);
        for (ServerPlayer p : players(level, z, radius + 8)) warn(p, "message.alekseyshordes.power.scream");
    }

    private static void landScream(BlightedZombie z, ServerLevel level, double radius) {
        level.playSound(null, z.blockPosition(), SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 8.0f, 0.75f);
        level.playSound(null, z.blockPosition(), SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 8.0f, 0.6f);
        level.sendParticles(ParticleTypes.SONIC_BOOM, z.getX(), z.getEyeY(), z.getZ(), 1, 0, 0, 0, 0);
        Rally.call(level, z);
        dev.aleksey.hordes.hotzone.HotZoneView.screamed(level, z);
        for (ServerPlayer p : players(level, z, radius)) {
            if (!z.hasLineOfSight(p)) continue; // a wall between you and her stops it
            float hurt = WorldConfig.SCREAM_DAMAGE.get().floatValue();
            // straight through armor, no body part, and never enough to put you on the ground by itself
            p.setHealth(Math.max(Math.min(1f, p.getHealth()), p.getHealth() - hurt));
            if (p.connection != null) level.broadcastDamageEvent(p, level.damageSources().magic());
            dev.aleksey.survival.bars.Stress.add(p, WorldConfig.SCREAM_STRESS.get());
            fired("scream");
        }
        int rage = WorldConfig.RAGE_SECONDS.get() * 20;
        for (BlightedZombie ally : level.getEntitiesOfClass(BlightedZombie.class, z.getBoundingBox().inflate(24))) {
            if (ally == z) continue;
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, rage, ally.kind().world() ? 1 : 0));
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, ally.getX(), ally.getY() + ally.getBbHeight() + 0.2, ally.getZ(), 2, 0.3, 0.1, 0.3, 0);
        }
    }

    // ---- captain: turns the regulars around it into weaker Blighted --------------------------------------------
    private static void recruit(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            List<UUID> chosen = RECRUITS.getOrDefault(z.getUUID(), List.of());
            if (t % 4 == 0) {
                for (UUID id : chosen) {
                    if (level.getEntity(id) instanceof BlightedZombie r && r.isAlive()) {
                        line(level, z.getEyePosition(), r.getEyePosition(), VIRUS);
                        level.sendParticles(VIRUS, r.getX(), r.getY() + 1, r.getZ(), 8, 0.35, 0.8, 0.35, 0);
                        r.getNavigation().stop();
                    }
                }
            }
            if (t >= WorldConfig.TURN_SECONDS.get() * 20) {
                for (UUID id : chosen) {
                    if (d.getInt(MADE) < WorldConfig.TURN_LIMIT.get() && level.getEntity(id) instanceof BlightedZombie r && r.isAlive() && turn(level, r)) {
                        d.putInt(MADE, d.getInt(MADE) + 1);
                        fired("turn");
                    }
                }
                RECRUITS.remove(z.getUUID());
                done(d, WorldConfig.TURN_COOLDOWN.get() * 20);
            }
            return;
        }
        if (cd > 0 || z.tickCount % 20 != 0 || d.getInt(MADE) >= WorldConfig.TURN_LIMIT.get()) return;
        boolean fighting = z.getTarget() != null || dev.aleksey.hordes.defense.DefenseRegistry.get(level.getServer()).entries().stream()
                .anyMatch(e -> e.dimension().equals(level.dimension()) && e.pos().closerThan(z.blockPosition(), 48));
        if (!fighting) return;
        List<UUID> chosen = level.getEntitiesOfClass(BlightedZombie.class, z.getBoundingBox().inflate(10), r -> r.isAlive() && into(r.kind()) != null)
                .stream().limit(2).map(Entity::getUUID).toList();
        if (chosen.isEmpty()) return;
        RECRUITS.put(z.getUUID(), chosen);
        d.putInt(T, 1);
        z.play("rally");
        sound(level, z, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 2.0f, 0.5f);
        for (ServerPlayer p : players(level, z, 32)) warn(p, "message.alekseyshordes.power.turn");
    }

    private static net.minecraft.world.entity.EntityType<BlightedZombie> into(BlightedKind kind) {
        return switch (kind) {
            case REGULAR_RUNNER -> ModEntities.BLIGHTED_RUNNER.get();
            case REGULAR_WALKER, REGULAR_SCREAMER -> ModEntities.BLIGHTED_WALKER.get();
            default -> null;
        };
    }

    /** A regular becomes a Blighted with that kind's base stats (no tier growth), keeping its place in the horde. */
    private static boolean turn(ServerLevel level, BlightedZombie old) {
        BlightedZombie mob = into(old.kind()) == null ? null : into(old.kind()).create(level);
        if (mob == null) return false;
        mob.moveTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(old.blockPosition()), MobSpawnType.CONVERSION, null);
        mob.setPersistenceRequired();
        old.getTags().forEach(mob::addTag);
        CompoundTag data = old.getPersistentData().copy();
        data.remove(T);
        data.remove(CD);
        mob.getPersistentData().merge(data);
        mob.setGlowingTag(old.hasGlowingTag());
        AttributeInstance follow = mob.getAttribute(Attributes.FOLLOW_RANGE), was = old.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null && was != null) follow.setBaseValue(Math.max(follow.getBaseValue(), was.getValue()));
        old.discard(); // no death: counts of the night and of a hot zone stay as they are
        level.addFreshEntity(mob);
        level.sendParticles(ParticleTypes.EXPLOSION, mob.getX(), mob.getY() + 1, mob.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(VIRUS, mob.getX(), mob.getY() + 1, mob.getZ(), 30, 0.4, 0.8, 0.4, 0);
        return true;
    }

    // ---- bloater: its burst leaves blighted ground -------------------------------------------------------------
    static void spill(ServerLevel level, Vec3 at) {
        int seconds = WorldConfig.GROUND_SECONDS.get();
        if (!WorldConfig.POWERS.get() || seconds == 0) return;
        GROUND.add(new Ground(level, at, level.getGameTime() + seconds * 20L));
        fired("ground");
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (GROUND.isEmpty()) return;
        Iterator<Ground> it = GROUND.iterator();
        while (it.hasNext()) {
            Ground g = it.next();
            long now = g.level().getGameTime();
            if (now >= g.until() || g.level().getServer() != event.getServer()) { it.remove(); continue; }
            if (now % 5 != 0) continue;
            g.level().sendParticles(VIRUS, g.at().x, g.at().y + 0.15, g.at().z, 25, GROUND_RADIUS * 0.5, 0.1, GROUND_RADIUS * 0.5, 0);
            g.level().sendParticles(ParticleTypes.SNEEZE, g.at().x, g.at().y + 0.3, g.at().z, 6, GROUND_RADIUS * 0.5, 0.2, GROUND_RADIUS * 0.5, 0.01);
            if (now % 20 != 0) continue;
            for (ServerPlayer p : players(g.level(), g.at(), GROUND_RADIUS)) {
                if (Math.abs(p.getY() - g.at().y) > 2.5) continue;
                dev.aleksey.survival.bars.Infection.add(p, WorldConfig.GROUND_INFECTION.get().floatValue(), dev.aleksey.survival.bars.Infection.FULL);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0));
                warn(p, "message.alekseyshordes.power.ground");
            }
        }
    }

    // ---- spitter and bloater acid eats turrets ------------------------------------------------------------------
    /** True if the victim was a turret and the acid has been dealt with. */
    static boolean acidTurret(BlightedZombie by, LivingEntity victim, float damage) {
        if (!BreachEvents.isTurret(victim)) return false;
        float eat = (float) Math.max(damage, victim.getMaxHealth() * WorldConfig.TURRET_ACID.get());
        if (victim.hurt(by.damageSources().indirectMagic(by, by), eat)) fired("turretAcid");
        return true;
    }

    // ---- juggernaut: nothing slows or stops it (stuns and knockback it already ignores) --------------------------
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof BlightedZombie z && z.kind() == BlightedKind.JUGGERNAUT && event.getEffectInstance() != null
                && event.getEffectInstance().is(MobEffects.MOVEMENT_SLOWDOWN)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    // ---- helpers ------------------------------------------------------------------------------------------------
    private static boolean valid(LivingEntity t) {
        return t != null && t.isAlive() && !Senses.down(t);
    }

    /** Survival players within the radius, and the load-test player, who is not in the level's list. */
    private static List<ServerPlayer> players(ServerLevel level, Entity at, double radius) {
        return players(level, at.position(), radius);
    }

    private static List<ServerPlayer> players(ServerLevel level, Vec3 at, double radius) {
        List<ServerPlayer> out = new ArrayList<>();
        List<ServerPlayer> all = new ArrayList<>(level.players());
        if (Swarm.testPlayer instanceof ServerPlayer fake && fake.level() == level) all.add(fake);
        for (ServerPlayer p : all) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator() && !Senses.down(p) && p.position().distanceToSqr(at) < radius * radius) out.add(p);
        }
        return out;
    }

    private static void warn(LivingEntity who, String key) {
        if (who instanceof ServerPlayer p && p.connection != null) {
            p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
        }
    }

    private static void sound(ServerLevel level, Entity at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.blockPosition(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    private static void line(ServerLevel level, Vec3 from, Vec3 to, net.minecraft.core.particles.ParticleOptions particle) {
        Vec3 way = to.subtract(from);
        int steps = (int) (way.length() * 1.5);
        for (int i = 1; i < steps; i++) {
            Vec3 at = from.add(way.scale((double) i / steps));
            level.sendParticles(particle, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    public static void fired(String power) {
        FIRED.merge(power, 1, Integer::sum);
    }
}
