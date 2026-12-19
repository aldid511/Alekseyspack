package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.defense.DefenseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Special abilities of the new Blighted kinds, driven from BlightedZombie.aiStep (server) with a tiny state in the
 * mob's persistent data: "ab_cd" cooldown ticks and "ab_t" ticks since the ability started (0 = idle).
 * Spitter spits acid, bloater bursts (also on death), screamer and captain buff nearby allies. Numbers are drafts.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Abilities {
    private static final String CD = "ab_cd", T = "ab_t";

    private Abilities() {}

    public static void tick(BlightedZombie z) {
        if (!(z.level() instanceof ServerLevel level)) return;
        CompoundTag d = z.getPersistentData();
        int cd = d.getInt(CD);
        if (cd > 0) d.putInt(CD, cd - 1);
        int t = d.getInt(T);
        switch (z.kind()) {
            case SPITTER -> spitter(z, level, d, t, cd);
            case BLOATER -> bloater(z, level, d, t);
            case SCREAMER -> buffer(z, level, d, t, cd, "scream", 10, 400, 24, 160, 0);
            case CAPTAIN -> { buffer(z, level, d, t, cd, "rally", 12, 300, 16, 200, 1); squad(z, level); }
            case MINER -> miner(z, level);
            case STEED -> charge(z, level, d, t, cd);
            default -> { }
        }
    }

    // ---- spitter: stands 6-14 blocks off and spits acid ------------------------------------------------------
    private static void spitter(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        LivingEntity target = z.getTarget();
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            if (t == 11 && target != null && target.isAlive() && z.distanceToSqr(target) < 18 * 18) {
                level.sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY() + 1, target.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
                target.hurt(z.damageSources().mobAttack(z), 4f);
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
                BlockPos at = target.blockPosition();
                BlockDamage.hit(level, at.below(), 20f);
            }
            if (t >= 22) { d.putInt(T, 0); d.putInt(CD, 60); }
            return;
        }
        if (cd > 0 || target == null || !target.isAlive() || !z.hasLineOfSight(target)) return;
        double dist = z.distanceTo(target);
        if (dist > 6 && dist <= 14) {
            z.play("spit");
            d.putInt(T, 1);
        } else if (dist <= 6) {
            z.getNavigation().stop(); // too close to walk in; the melee claw still works
        }
    }

    // ---- bloater: walks to a wall or defense block and bursts ------------------------------------------------
    private static void bloater(BlightedZombie z, ServerLevel level, CompoundTag d, int t) {
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            if (t == 1) level.playSound(null, z.blockPosition(), net.minecraft.sounds.SoundEvents.CREEPER_PRIMED,
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 0.7f);
            // Fuse: the swelling body leaks slime and smoke, faster and denser as it nears the burst.
            if (t % 2 == 0) {
                double r = 0.3 + t * 0.02;
                level.sendParticles(ParticleTypes.ITEM_SLIME, z.getX(), z.getY() + 1.0, z.getZ(), 2 + t / 6, r, 0.6, r, 0.02);
                if (t >= 15) level.sendParticles(ParticleTypes.SMOKE, z.getX(), z.getY() + 1.6, z.getZ(), 2, 0.3, 0.2, 0.3, 0.01);
                if (t >= 24) level.sendParticles(ParticleTypes.FLAME, z.getX(), z.getY() + 1.0, z.getZ(), 3, 0.4, 0.5, 0.4, 0.01);
            }
            if (t >= 30) burst(z, level);
            return;
        }
        if (z.tickCount % 5 != 0) return;
        LivingEntity target = z.getTarget();
        boolean near = target != null && z.distanceToSqr(target) < 2.5 * 2.5;
        if (!near) {
            BlockPos p = z.blockPosition();
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 1, 2))) {
                if (level.getBlockEntity(q) instanceof DefenseBlockEntity) { near = true; break; }
            }
        }
        if (near) {
            z.play("burst");
            d.putInt(T, 1);
        }
    }

    /** The burst: block damage in 3 blocks (defense blocks take a big hit), poison for living things, then it is gone. */
    static void burst(BlightedZombie z, ServerLevel level) {
        BlockPos p = z.blockPosition();
        level.playSound(null, p, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                net.minecraft.sounds.SoundSource.HOSTILE, 1.5f, 0.9f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, z.getX(), z.getY() + 1, z.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, z.getX(), z.getY() + 1, z.getZ(), 8, 1.5, 0.8, 1.5, 0);
        level.sendParticles(ParticleTypes.POOF, z.getX(), z.getY() + 1, z.getZ(), 30, 1.2, 0.8, 1.2, 0.05);
        level.sendParticles(ParticleTypes.ITEM_SLIME, z.getX(), z.getY() + 1, z.getZ(), 40, 1.5, 0.8, 1.5, 0.1);
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -1, -3), p.offset(3, 3, 3))) {
            if (level.getBlockEntity(q) instanceof DefenseBlockEntity be) be.damage(150);
            else BlockDamage.hit(level, q.immutable(), 80f);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, z.getBoundingBox().inflate(4))) {
            if (e == z || e instanceof BlightedZombie) continue;
            e.hurt(z.damageSources().mobAttack(z), e instanceof Player ? 6f : 4f);
            e.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        }
        z.discard();
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof BlightedZombie z && z.kind() == BlightedKind.BLOATER
                && z.level() instanceof ServerLevel level && z.getPersistentData().getInt(T) == 0) {
            burst(z, level);
        }
    }

    // ---- steed (warband lancer): a charge whose lance reaches 2 blocks deep ----------------------------------------
    private static void charge(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        LivingEntity target = z.getTarget();
        if (t > 0) {
            d.putInt(T, t + 1);
            if (target != null && t % 5 == 0) z.getNavigation().moveTo(target, 1.7);
            net.minecraft.world.phys.Vec3 look = z.getLookAngle().multiply(1, 0, 1).normalize();
            net.minecraft.world.phys.AABB lance = z.getBoundingBox().move(look.scale(2.0)).inflate(0.4);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, lance)) {
                if (e == z || e instanceof BlightedZombie) continue;
                if (e.hurt(z.damageSources().mobAttack(z), 8f)) e.push(look.x * 1.2, 0.3, look.z * 1.2);
            }
            for (int i = 1; i <= 2; i++) {
                BlockPos q = BlockPos.containing(z.getX() + look.x * (1.5 + i), z.getY() + 0.5, z.getZ() + look.z * (1.5 + i));
                BlockDamage.hit(level, q, 30f);
            }
            if (t >= 40) { d.putInt(T, 0); d.putInt(CD, 160); }
            return;
        }
        if (cd > 0 || target == null || !target.isAlive()) return;
        double dist = z.distanceTo(target);
        if (dist >= 5 && dist <= 14 && z.hasLineOfSight(target)) {
            z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 45, 2, true, false));
            d.putInt(T, 1);
        }
    }

    // ---- miner: digs through whatever blocks its way toward the target ------------------------------------------
    private static void miner(BlightedZombie z, ServerLevel level) {
        if (z.tickCount % 10 != 0) return;
        LivingEntity target = z.getTarget();
        if (target == null) return;
        boolean stuck = z.getNavigation().isDone() || z.getDeltaMovement().horizontalDistanceSqr() < 0.0004;
        if (!stuck) return;
        net.minecraft.world.phys.Vec3 dir = target.position().subtract(z.position()).multiply(1, 0, 1).normalize();
        BlockPos feet = BlockPos.containing(z.getX() + dir.x * 1.2, z.getY(), z.getZ() + dir.z * 1.2);
        boolean dug = false;
        for (BlockPos q : new BlockPos[] {feet, feet.above()}) {
            if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty()) { BlockDamage.hit(level, q, 45f); dug = true; }
        }
        if (dug) z.play("dig");
    }

    // ---- captain: the squad around it follows it ----------------------------------------------------------------
    private static void squad(BlightedZombie captain, ServerLevel level) {
        if (captain.tickCount % 40 != 0) return;
        for (BlightedZombie ally : level.getEntitiesOfClass(BlightedZombie.class, captain.getBoundingBox().inflate(24))) {
            if (ally == captain || ally.getTarget() != null || ally.kind() == BlightedKind.CAPTAIN) continue;
            if (ally.distanceToSqr(captain) > 6 * 6 && ally.getNavigation().isDone()) {
                ally.getNavigation().moveTo(captain, 1.0);
            }
        }
    }

    // ---- screamer / captain: periodic buff for allies near a hunt ----------------------------------------------
    private static void buffer(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd, String anim, int hitTick,
                               int cooldown, double radius, int buffTicks, int amplifier) {
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            if (t == hitTick) {
                for (BlightedZombie ally : level.getEntitiesOfClass(BlightedZombie.class, z.getBoundingBox().inflate(radius))) {
                    if (ally == z) continue;
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, buffTicks, amplifier));
                    if (amplifier > 0) ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, buffTicks, 0));
                }
            }
            if (t >= 40) { d.putInt(T, 0); d.putInt(CD, cooldown); }
            return;
        }
        if (cd > 0 || z.getTarget() == null || z.distanceToSqr(z.getTarget()) > 30 * 30) return;
        z.play(anim);
        d.putInt(T, 1);
    }
}
