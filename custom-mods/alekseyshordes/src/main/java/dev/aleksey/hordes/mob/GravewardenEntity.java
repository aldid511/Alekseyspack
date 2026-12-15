package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.breach.BlockDamage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.aleksey.hordes.AlekseysHordes;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Gravewarden: H3 den boss. A stitched giant with a concrete siege fist (smashes walls and
 * turrets), a bone-claw arm, a glowing blight heart in its open chest (weak point: projectiles that
 * hit the chest from the front deal double damage) and back sacs that burst into zombies.
 */
public class GravewardenEntity extends Monster implements GeoEntity {
    // Animations (see tools/mob-models/gen_anims.py)
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.gravewarden.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.gravewarden.walk");
    private static final RawAnimation SLAM = RawAnimation.begin().thenPlay("animation.gravewarden.slam");
    private static final RawAnimation SWIPE = RawAnimation.begin().thenPlay("animation.gravewarden.swipe");
    private static final RawAnimation SUMMON = RawAnimation.begin().thenPlay("animation.gravewarden.summon");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("animation.gravewarden.roar");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.gravewarden.death");

    /** Ticks each action lasts, and the tick (counted from the start) its effect lands. */
    private enum Action {
        NONE(0, 0), SLAM(32, 18), SWIPE(18, 9), SUMMON(40, 26), ROAR(40, 10);
        final int length, impact;
        Action(int length, int impact) { this.length = length; this.impact = impact; }
    }

    public static final String BROOD_TAG = "alekseyshordes_gravewarden_brood";
    private static final int DEATH_TICKS = 50;
    private static final float SLAM_DAMAGE = 22f, SWIPE_DAMAGE = 14f;
    private static final float SLAM_BLOCK_DAMAGE = 150f;
    private static final int MAX_BROOD = 6;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    private Action action = Action.NONE;
    private int actionTick;
    private int slamCooldown;
    private int summonCooldown = 200;
    private boolean roaredAtStart, enraged;

    public GravewardenEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600)
                .add(Attributes.ARMOR, 12)
                .add(Attributes.ARMOR_TOUGHNESS, 6)
                .add(Attributes.ATTACK_DAMAGE, SWIPE_DAMAGE)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new AttackGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Zombie.class, GravewardenEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ---------------------------------------------------------------- actions

    public boolean isBusy() { return action != Action.NONE; }

    private void start(Action a, String anim) {
        action = a;
        actionTick = 0;
        triggerAnim("actions", anim);
        getNavigation().stop();
    }

    /** Called by the attack goal when the target is in reach. */
    void startMelee(LivingEntity target) {
        if (isBusy()) return;
        if (slamCooldown <= 0) {
            start(Action.SLAM, "slam");
            slamCooldown = enraged ? 70 : 110;
        } else {
            start(Action.SWIPE, "swipe");
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        if (slamCooldown > 0) slamCooldown--;
        if (summonCooldown > 0) summonCooldown--;

        LivingEntity target = getTarget();
        if (!isBusy() && target != null && target.isAlive()) {
            if (!roaredAtStart && hasLineOfSight(target)) {
                roaredAtStart = true;
                start(Action.ROAR, "roar");
            } else if (!enraged && getHealth() < getMaxHealth() / 2) {
                enrage();
                start(Action.ROAR, "roar");
            } else if (summonCooldown <= 0 && distanceToSqr(target) < 24 * 24 && broodCount() < MAX_BROOD) {
                start(Action.SUMMON, "summon");
                summonCooldown = enraged ? 300 : 420;
            }
        }

        if (isBusy()) {
            getNavigation().stop();
            if (target != null) getLookControl().setLookAt(target, 30f, 30f);
            actionTick++;
            if (actionTick == action.impact) impact(target);
            if (actionTick >= action.length) action = Action.NONE;
        }
    }

    private void impact(LivingEntity target) {
        ServerLevel level = (ServerLevel) level();
        switch (action) {
            case SLAM -> slam(level);
            case SWIPE -> {
                if (target != null && target.isAlive() && distanceToSqr(target) < 5.5 * 5.5 && inFront(target.position(), 0.2)) {
                    doHurtTarget(target);
                }
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
            }
            case SUMMON -> summonBrood(level);
            case ROAR -> roar(level);
            default -> {}
        }
    }

    /** Fist slam: area damage in front, knocks things up, and hits blocks hard (walls, turrets). */
    private void slam(ServerLevel level) {
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        Vec3 c = position().add(look.scale(2.8));
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 0.55f);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.0f, 0.5f);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 3, 0.8, 0.2, 0.8, 0);

        AABB box = new AABB(c.x - 3.5, c.y - 1, c.z - 3.5, c.x + 3.5, c.y + 3, c.z + 3.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive() && !(e instanceof Enemy))) {
            double d = e.position().distanceTo(c);
            if (d > 3.8) continue;
            float dmg = (float) (SLAM_DAMAGE * (d < 1.8 ? 1.0 : 0.6)) * (enraged ? 1.25f : 1f);
            if (e.hurt(damageSources().mobAttack(this), dmg)) {
                Vec3 push = e.position().subtract(c).normalize().scale(0.9);
                e.push(push.x, 0.65, push.z);
                e.hurtMarked = true;
            }
        }

        BlockPos center = BlockPos.containing(c);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 2; dy++) {
            BlockPos p = center.offset(dx, dy, dz);
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            float amount = SLAM_BLOCK_DAMAGE * (dx == 0 && dz == 0 ? 1f : 0.5f);
            BlockDamage.hit(level, p, amount);
        }
        BlockState ground = level.getBlockState(center.below());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.1, c.z, 60, 1.6, 0.1, 1.6, 0.25);
        }
    }

    private void summonBrood(ServerLevel level) {
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 2f, 0.4f);
        Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-2.0);
        int count = Math.min(enraged ? 4 : 3, MAX_BROOD - broodCount());
        for (int i = 0; i < count; i++) {
            Zombie z = EntityType.ZOMBIE.create(level);
            if (z == null) continue;
            double a = (i - (count - 1) / 2.0) * 0.9;
            Vec3 pos = position().add(back).add(Math.cos(getYRot() * Math.PI / 180 + a) * 1.5, 0.5, Math.sin(getYRot() * Math.PI / 180 + a) * 1.5);
            z.moveTo(pos.x, pos.y, pos.z, getYRot(), 0);
            z.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(pos)), MobSpawnType.MOB_SUMMONED, null);
            z.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            z.addTag(BROOD_TAG);
            if (getTarget() != null) z.setTarget(getTarget());
            level.addFreshEntity(z);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1, pos.z, 12, 0.3, 0.5, 0.3, 0.02);
        }
        Vec3 sac = position().add(back.scale(0.5)).add(0, 3.2, 0);
        level.sendParticles(ParticleTypes.LAVA, sac.x, sac.y, sac.z, 14, 0.8, 0.4, 0.8, 0);
    }

    private int broodCount() {
        return level().getEntitiesOfClass(Zombie.class, getBoundingBox().inflate(32), z -> z.getTags().contains(BROOD_TAG)).size();
    }

    private void roar(ServerLevel level) {
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3f, 0.55f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.5f, 0.7f);
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14))) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        }
    }

    private void enrage() {
        enraged = true;
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(AlekseysHordes.id("gravewarden_enraged"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private boolean inFront(Vec3 pos, double minDot) {
        Vec3 look = Vec3.directionFromRotation(0, this.yBodyRot);
        Vec3 to = pos.subtract(position()).multiply(1, 0, 1).normalize();
        return look.dot(to) > minDot;
    }

    // ---------------------------------------------------------------- damage

    /**
     * Weak point: projectiles (arrows, TaCZ bullets, tridents) hitting the chest heart from the
     * front do double damage. Fast projectiles deal damage before they move for the tick, so the
     * hit point is where the projectile's path this tick crosses the hitbox, not where it is now.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile) {
            Vec3 hit = impactPoint(direct);
            double h = hit.y - getY();
            if (h > 2.0 && h < 3.4 && inFront(hit, 0.35)) {
                amount *= 2f;
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CRIT, hit.x, hit.y, hit.z, 10, 0.2, 0.2, 0.2, 0.3);
                    sl.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.5f, 0.6f);
                }
            }
        }
        return super.hurt(source, amount);
    }

    private Vec3 impactPoint(Entity projectile) {
        Vec3 from = projectile.position();
        Vec3 motion = projectile.getDeltaMovement();
        AABB box = getBoundingBox().inflate(0.3);
        if (box.contains(from) || motion.lengthSqr() < 1.0E-6) return from;
        // Look back one tick too, in case the projectile already moved past the front face.
        Vec3 start = from.subtract(motion);
        return box.clip(start, from.add(motion.scale(2))).orElse(from);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        action = Action.NONE;
        triggerAnim("actions", "death");
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        // Brood dies with its master.
        for (Zombie z : level.getEntitiesOfClass(Zombie.class, getBoundingBox().inflate(32), z -> z.getTags().contains(BROOD_TAG))) {
            z.kill();
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ---------------------------------------------------------------- boss bar

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(net.minecraft.network.chat.Component name) {
        super.setCustomName(name);
        bossEvent.setName(getDisplayName());
    }

    // ---------------------------------------------------------------- sounds

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() { return SoundEvents.ZOMBIE_AMBIENT; }
    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) { return SoundEvents.RAVAGER_HURT; }
    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override
    public float getVoicePitch() { return 0.55f; }
    @Override
    protected float getSoundVolume() { return 2.0f; }
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.RAVAGER_STEP, 0.8f, 0.6f);
    }

    // ---------------------------------------------------------------- animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 5, state -> {
            if (isDeadOrDying()) return PlayState.STOP;
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "actions", 3, state -> PlayState.STOP)
                .triggerableAnim("slam", SLAM)
                .triggerableAnim("swipe", SWIPE)
                .triggerableAnim("summon", SUMMON)
                .triggerableAnim("roar", ROAR)
                .triggerableAnim("death", DEATH));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // ---------------------------------------------------------------- goals

    /** Chases like a melee mob, but swings through the boss's own timed actions. */
    static final class AttackGoal extends MeleeAttackGoal {
        private final GravewardenEntity gw;

        AttackGoal(GravewardenEntity gw) {
            super(gw, 1.0, true);
            this.gw = gw;
        }

        @Override
        public void tick() {
            if (gw.isBusy()) return;
            super.tick();
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (canPerformAttack(target)) {
                resetAttackCooldown();
                gw.startMelee(target);
            }
        }
    }
}
