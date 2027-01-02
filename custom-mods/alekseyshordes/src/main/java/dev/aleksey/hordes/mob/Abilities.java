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
 * Spitter spits acid, the steed warns and then charges, bloater bursts (also on death), screamer and captain buff nearby allies. Numbers are drafts.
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
            case REGULAR_SCREAMER -> scream(z, level, d, t, cd);
            case SCREAMER -> buffer(z, level, d, t, cd, "scream", 10, 400, 24, 160, 0);
            case CAPTAIN -> { buffer(z, level, d, t, cd, "rally", 12, 300, 16, 200, 1); squad(z, level); }
            case MINER -> miner(z, level);
            case STEED -> charge(z, level, d, t, cd);
            case BRUTE -> rockThrow(z, level, d, t, cd);
            default -> { }
        }
    }

    // ---- brute: slow wind-up, tears a rock from the ground (no blocks are destroyed) and throws it a short way -------
    private record Rock(ServerLevel level, net.minecraft.world.phys.Vec3[] pos, net.minecraft.world.phys.Vec3 vel,
                        BlightedZombie owner, net.minecraft.world.level.block.state.BlockState chunk, int[] age) {}

    private static final java.util.List<Rock> ROCKS = new java.util.ArrayList<>();
    private static final int ROCK_WINDUP = 32, ROCK_COOLDOWN = 160;

    private static void rockThrow(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        LivingEntity target = z.getTarget();
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            net.minecraft.world.level.block.state.BlockState ground = level.getBlockState(z.blockPosition().below());
            if (!ground.isAir() && t % 4 == 0) {
                // The rock is pulled out of the ground in front of it: chips and a grinding sound, nothing is removed.
                level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground),
                        z.getX(), z.getY() + 0.2, z.getZ(), 6, 0.4, 0.1, 0.4, 0.05);
                level.playSound(null, z.blockPosition(), ground.getSoundType().getBreakSound(), net.minecraft.sounds.SoundSource.HOSTILE, 0.7f, 0.6f);
            }
            if (t == ROCK_WINDUP && target != null && target.isAlive() && z.distanceToSqr(target) < 16 * 16) {
                net.minecraft.world.phys.Vec3 from = z.getEyePosition().add(0, 0.4, 0);
                net.minecraft.world.phys.Vec3 to = target.getEyePosition().add(0, -0.2, 0);
                net.minecraft.world.phys.Vec3 dir = to.subtract(from);
                net.minecraft.world.phys.Vec3 v = dir.normalize().scale(0.95).add(0, dir.length() * 0.015, 0);
                net.minecraft.world.level.block.state.BlockState chunk = ground.isAir() ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : ground;
                ROCKS.add(new Rock(level, new net.minecraft.world.phys.Vec3[] {from}, v, z, chunk, new int[1]));
                level.playSound(null, z.blockPosition(), net.minecraft.sounds.SoundEvents.RAVAGER_ATTACK, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.6f);
            }
            if (t >= ROCK_WINDUP + 8) { d.putInt(T, 0); d.putInt(CD, ROCK_COOLDOWN); }
            return;
        }
        if (cd > 0 || target == null || !target.isAlive() || !z.hasLineOfSight(target)) return;
        double dist = z.distanceTo(target);
        // A short throw, to answer players who rush a brute with shotguns: 6 to 13 blocks.
        if (dist > 6 && dist <= 13) {
            z.play("smash"); // the heavy overhead animation doubles as the wind-up
            d.putInt(T, 1);
        }
    }

    @SubscribeEvent
    public static void onRockTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (ROCKS.isEmpty()) return;
        java.util.Iterator<Rock> it = ROCKS.iterator();
        while (it.hasNext()) {
            Rock r = it.next();
            ServerLevel level = r.level();
            net.minecraft.world.phys.Vec3 p = r.pos()[0];
            int age = ++r.age()[0];
            net.minecraft.world.phys.Vec3 v = r.vel().add(0, -0.03 * age, 0); // heavy: it drops fast
            net.minecraft.world.phys.Vec3 next = p.add(v);
            net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(p, next,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, r.owner()));
            net.minecraft.world.phys.Vec3 end = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? next : hit.getLocation();
            LivingEntity victim = null;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(p, end).inflate(0.7))) {
                if (e instanceof BlightedZombie || e instanceof net.minecraft.world.entity.monster.Enemy) continue;
                if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                victim = e;
                break;
            }
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, r.chunk()), p.x, p.y, p.z, 3, 0.1, 0.1, 0.1, 0.02);
            if (victim != null || hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS || age > 40) {
                net.minecraft.world.phys.Vec3 at = victim != null ? victim.position().add(0, 1, 0) : end;
                level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, r.chunk()), at.x, at.y, at.z, 24, 0.3, 0.3, 0.3, 0.1);
                level.playSound(null, net.minecraft.core.BlockPos.containing(at), r.chunk().getSoundType().getBreakSound(),
                        net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 0.7f);
                if (victim != null) {
                    victim.hurt(r.owner().damageSources().mobAttack(r.owner()), 9f);
                    net.minecraft.world.phys.Vec3 push = v.multiply(1, 0, 1).normalize();
                    victim.push(push.x * 1.4, 0.45, push.z * 1.4);
                    victim.hurtMarked = true;
                    victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                }
                it.remove();
            } else {
                r.pos()[0] = next;
            }
        }
    }

    // ---- spitter: stands 6-14 blocks off and spits acid ------------------------------------------------------
    private static void spitter(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        LivingEntity target = z.getTarget();
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            if (t == 11 && target != null && target.isAlive() && z.distanceToSqr(target) < 18 * 18) {
                launchSpit(z, level, target);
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

    // Acid spit: a real projectile that flies in an arc, splashes on the first entity or block it meets.
    private record Spit(ServerLevel level, net.minecraft.world.phys.Vec3[] pos, net.minecraft.world.phys.Vec3[] vel,
                        BlightedZombie owner, int[] age) {}

    private static final java.util.List<Spit> SPITS = new java.util.ArrayList<>();

    private static void launchSpit(BlightedZombie z, ServerLevel level, LivingEntity target) {
        net.minecraft.world.phys.Vec3 from = z.getEyePosition().add(0, -0.2, 0);
        net.minecraft.world.phys.Vec3 to = target.getEyePosition().add(0, -0.3, 0);
        net.minecraft.world.phys.Vec3 dir = to.subtract(from);
        double dist = dir.length();
        net.minecraft.world.phys.Vec3 v = dir.normalize().scale(1.1).add(0, dist * 0.012, 0);
        SPITS.add(new Spit(level, new net.minecraft.world.phys.Vec3[] {from}, new net.minecraft.world.phys.Vec3[] {v}, z, new int[1]));
        level.playSound(null, z.blockPosition(), net.minecraft.sounds.SoundEvents.LLAMA_SPIT,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 0.7f);
    }

    @SubscribeEvent
    public static void onTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (SPITS.isEmpty()) return;
        java.util.Iterator<Spit> it = SPITS.iterator();
        while (it.hasNext()) {
            Spit sp = it.next();
            ServerLevel level = sp.level();
            net.minecraft.world.phys.Vec3 p = sp.pos()[0], v = sp.vel()[0];
            net.minecraft.world.phys.Vec3 next = p.add(v);
            boolean done = ++sp.age()[0] > 80;
            net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(p, next,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, sp.owner()));
            net.minecraft.world.phys.Vec3 end = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? next : hit.getLocation();
            LivingEntity victim = null;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(p, end).inflate(0.6))) {
                if (e instanceof BlightedZombie || e instanceof net.minecraft.world.entity.monster.Enemy) continue;
                if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                victim = e;
                break;
            }
            level.sendParticles(ParticleTypes.ITEM_SLIME, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0);
            level.sendParticles(ParticleTypes.SNEEZE, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
            if (victim != null || hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                net.minecraft.world.phys.Vec3 at = victim != null ? victim.position().add(0, victim.getBbHeight() * 0.6, 0) : end;
                level.sendParticles(ParticleTypes.ITEM_SLIME, at.x, at.y, at.z, 20, 0.4, 0.4, 0.4, 0.1);
                level.sendParticles(ParticleTypes.SNEEZE, at.x, at.y, at.z, 6, 0.3, 0.3, 0.3, 0.05);
                level.playSound(null, net.minecraft.core.BlockPos.containing(at), net.minecraft.sounds.SoundEvents.SLIME_SQUISH,
                        net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 1.2f);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.5))) {
                    if (e instanceof BlightedZombie || e instanceof net.minecraft.world.entity.monster.Enemy) continue;
                    if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                    acid(sp.owner(), e, 4f, 80);
                }
                BlockDamage.splash(level, net.minecraft.core.BlockPos.containing(end.add(v.normalize().scale(0.3))), 20f);
                done = true;
            }
            sp.pos()[0] = end;
            sp.vel()[0] = v.add(0, -0.03, 0).scale(0.99);
            if (done) it.remove();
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

    /** Players get an acid burn from the Survival mod, unless a shield caught it; everything else is poisoned. */
    private static void acid(BlightedZombie by, LivingEntity victim, float damage, int poison) {
        net.minecraft.world.damagesource.DamageSource source = by.damageSources().mobAttack(by);
        boolean blocked = victim.isDamageSourceBlocked(source);
        victim.hurt(source, damage);
        if (!(victim instanceof net.minecraft.server.level.ServerPlayer p)) victim.addEffect(new MobEffectInstance(MobEffects.POISON, poison, 0));
        else if (!blocked) dev.aleksey.survival.body.Injuries.acid(p, by);
    }

    /** The burst: block damage in 3 blocks (defense blocks take a big hit), poison for living things, then it is gone. */
    static void burst(BlightedZombie z, ServerLevel level) {
        // Horde bloaters hit harder every night after the third: +10% each, at most double.
        int night = dev.aleksey.hordes.director.NightPlan.nightNumber(z.getPersistentData().getInt(dev.aleksey.hordes.director.HordeDirector.WEEK_KEY));
        double scale = 1.0 + Math.min(1.0, 0.10 * Math.max(0, night - 3));
        BlockPos p = z.blockPosition();
        level.playSound(null, p, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                net.minecraft.sounds.SoundSource.HOSTILE, 1.5f, 0.9f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, z.getX(), z.getY() + 1, z.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, z.getX(), z.getY() + 1, z.getZ(), 8, 1.5, 0.8, 1.5, 0);
        level.sendParticles(ParticleTypes.POOF, z.getX(), z.getY() + 1, z.getZ(), 30, 1.2, 0.8, 1.2, 0.05);
        level.sendParticles(ParticleTypes.ITEM_SLIME, z.getX(), z.getY() + 1, z.getZ(), 40, 1.5, 0.8, 1.5, 0.1);
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -1, -3), p.offset(3, 3, 3))) {
            if (level.getBlockEntity(q) instanceof DefenseBlockEntity be) be.damage((int) Math.round(150 * scale));
            else BlockDamage.splash(level, q.immutable(), (float) (80 * scale));
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, z.getBoundingBox().inflate(4))) {
            if (e == z || e instanceof BlightedZombie) continue;
            acid(z, e, e instanceof Player ? 6f : 4f, 120);
        }
        dev.aleksey.hordes.hotzone.HotZoneFight.died(level, z);
        z.discard();
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof BlightedZombie z && z.kind() == BlightedKind.BLOATER
                && z.level() instanceof ServerLevel level && z.getPersistentData().getInt(T) == 0) {
            burst(z, level);
        }
    }

    // ---- steed (warband lancer): a warned charge whose lance reaches 2 blocks deep ---------------------------------
    private static final int CHARGE_WARNING = 30, CHARGE_TICKS = 40;

    private static void charge(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        LivingEntity target = z.getTarget();
        if (t > 0 && t <= CHARGE_WARNING) {
            d.putInt(T, t + 1);
            if (target == null || !target.isAlive()) {
                d.putInt(T, 0);
                z.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                return;
            }
            z.getNavigation().stop();
            z.getLookControl().setLookAt(target, 30f, 30f);
            // Dust at the hooves and a line of sparks along the way it is about to come.
            level.sendParticles(ParticleTypes.POOF, z.getX(), z.getY() + 0.2, z.getZ(), 3, 0.6, 0.1, 0.6, 0.02);
            if (t % 5 == 0) {
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, z.getX(), z.getY() + z.getBbHeight() + 0.3, z.getZ(), 3, 0.4, 0.2, 0.4, 0);
                net.minecraft.world.phys.Vec3 way = target.position().subtract(z.position());
                for (int i = 1; i < way.length(); i++) {
                    net.minecraft.world.phys.Vec3 at = z.position().add(way.normalize().scale(i));
                    level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.3, at.z, 2, 0.1, 0.05, 0.1, 0);
                }
            }
            if (t == CHARGE_WARNING) {
                z.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, CHARGE_TICKS + 5, 2, true, false));
                level.playSound(null, z.blockPosition(), net.minecraft.sounds.SoundEvents.HORSE_GALLOP, net.minecraft.sounds.SoundSource.HOSTILE, 2.0f, 0.7f);
            }
            return;
        }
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
                BlockDamage.splash(level, q, 30f);
            }
            if (t >= CHARGE_WARNING + CHARGE_TICKS) { d.putInt(T, 0); d.putInt(CD, 160); }
            return;
        }
        if (cd > 0 || target == null || !target.isAlive()) return;
        double dist = z.distanceTo(target);
        if (dist >= 5 && dist <= 14 && z.hasLineOfSight(target)) {
            // It stops and rears up first, so there is time to get out of the way.
            z.play("trample");
            z.getNavigation().stop();
            z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CHARGE_WARNING, 6, true, false));
            level.playSound(null, z.blockPosition(), net.minecraft.sounds.SoundEvents.HORSE_ANGRY, net.minecraft.sounds.SoundSource.HOSTILE, 3.0f, 0.6f);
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
            if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty()) { BlockDamage.hit(level, q, z.getTags().contains(dev.aleksey.hordes.director.HordeUnits.DRILLER) ? 120f : 45f); dug = true; }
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

    // ---- regular screamer: only noise. Everything in earshot comes to look; no buff, no harm by itself ----------
    private static final int SCREAM_AT = 19, SCREAM_TICKS = 60, SCREAM_COOLDOWN = 400;
    private static final double SCREAM_SIGHT = 30, SCREAM_WAKES = 32;

    private static void scream(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd) {
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            if (t == SCREAM_AT) {
                shriek(z, level);
                Lure.noise(level, z.position(), dev.aleksey.hordes.WorldConfig.SCREAM_RANGE.get());
                dev.aleksey.hordes.sleep.Sleepers.noise(level, z.position(), SCREAM_WAKES, z);
            }
            if (t >= SCREAM_TICKS) { d.putInt(T, 0); d.putInt(CD, SCREAM_COOLDOWN); }
            return;
        }
        LivingEntity target = z.getTarget();
        if (cd > 0 || target == null || !target.isAlive() || z.distanceToSqr(target) > SCREAM_SIGHT * SCREAM_SIGHT || !z.hasLineOfSight(target)) return;
        z.play("scream");
        d.putInt(T, 1);
    }

    /**
     * A scream the player can't miss. A sound can't be set louder than full volume: a high volume keeps it near full
     * farther out, and a second scream on top adds to it. How far zombies hear it is separate (Lure, Sleepers).
     */
    private static void shriek(BlightedZombie z, ServerLevel level) {
        level.playSound(null, z.blockPosition(), net.minecraft.sounds.SoundEvents.GHAST_SCREAM, net.minecraft.sounds.SoundSource.HOSTILE, 8.0f, 0.75f);
        level.playSound(null, z.blockPosition(), net.minecraft.sounds.SoundEvents.ENDERMAN_SCREAM, net.minecraft.sounds.SoundSource.HOSTILE, 8.0f, 0.6f);
    }

    // ---- screamer / captain: periodic buff for allies near a hunt ----------------------------------------------
    private static void buffer(BlightedZombie z, ServerLevel level, CompoundTag d, int t, int cd, String anim, int hitTick,
                               int cooldown, double radius, int buffTicks, int amplifier) {
        if (t > 0) {
            z.getNavigation().stop();
            d.putInt(T, t + 1);
            if (t == hitTick) {
                if (z.kind() == BlightedKind.SCREAMER) {
                    shriek(z, level);
                    Rally.call(level, z);
                    dev.aleksey.hordes.hotzone.HotZoneView.screamed(level, z);
                }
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
