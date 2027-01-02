package dev.aleksey.hordes.hotzone.arena;

import dev.aleksey.hordes.hotzone.HotZoneConfig;
import dev.aleksey.hordes.swarm.Senses;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The first miniboss: an armored lancer on a dead horse (the steed's model and animations, in its own colors).
 * <p>
 * To win: get into its sight, and step behind a pillar while it rears up. It runs in a straight line, hits the pillar and
 * stands there stunned, and only then do hits really hurt it. To lose: shoot at its armor in the open and run from it in
 * a straight line. Below half health it warns shorter, and a charge that hit no pillar is followed by a second one.
 * <p>
 * Lives only in an arena ({@link Arenas} makes and removes it) and is never saved.
 */
public class OutriderEntity extends Monster implements GeoEntity {
    enum Act { ASLEEP, HUNT, WARN, CHARGE, STUNNED, STAGGER }

    private static final String ANIM = "animation.blighted_steed.";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop(ANIM + "idle"), WALK = RawAnimation.begin().thenLoop(ANIM + "walk"),
            RUN = RawAnimation.begin().thenLoop(ANIM + "run"), SLUMPED = RawAnimation.begin().thenLoop(ANIM + "sleep_hunched");
    private static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(OutriderEntity.class, EntityDataSerializers.BYTE);

    private static final int STAGGER_TICKS = 20, CHARGE_MOST = 70, LANCE_HIT = 8, LANCE_REST = 30;
    /** A pillar counts only after a run of this many blocks, so one it already leans on does not stun it again. */
    private static final double RUN_UP = 3, CHARGE_FROM = 4, LANCE_REACH = 1.6;

    /** The middle of the hall. */
    Vec3 middle = Vec3.ZERO;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int ticks, rest, lance, lanceRest, lastClang;
    private boolean rage, second;
    @Nullable private ServerPlayer target;
    private Vec3 way = Vec3.ZERO, from = Vec3.ZERO;
    private final Set<Integer> trampled = new HashSet<>();

    public OutriderEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 600).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACT, (byte) 0);
    }

    private Act act() { return Act.values()[entityData.get(ACT)]; }

    private void act(Act next) {
        entityData.set(ACT, (byte) next.ordinal());
        ticks = 0;
    }

    /** Health for this many players. What it has lost already stays lost. */
    void scaleTo(int players) {
        float share = getHealth() / getMaxHealth();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HotZoneConfig.BOSS_HEALTH.get() * (1 + HotZoneConfig.BOSS_HEALTH_PER_PLAYER.get() * (players - 1)));
        setHealth(getMaxHealth() * share);
    }

    void wakeUp() {
        act(Act.HUNT);
        rest = 40;
        roar();
    }

    private void roar() {
        triggerAnim("actions", "alert");
        sound(SoundEvents.RAVAGER_ROAR, 3f, 0.7f);
    }

    private void sound(SoundEvent what, float volume, float pitch) { level().playSound(null, blockPosition(), what, SoundSource.HOSTILE, volume, pitch); }

    // ---- what it does -----------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (!rage && act() != Act.ASLEEP && getHealth() < getMaxHealth() / 2) {
            rage = true;
            roar();
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.5, getZ(), 20, 1, 0.6, 1, 0);
        }
        ticks++;
        if (rest > 0) rest--;
        if (lanceRest > 0) lanceRest--;
        switch (act()) {
            case ASLEEP -> getNavigation().stop();
            case HUNT -> hunt();
            case WARN -> warn(level);
            case CHARGE -> charge(level);
            case STUNNED -> {
                getNavigation().stop();
                if (ticks % 4 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() + 0.2, getZ(), 8, 0.7, 0.1, 0.7, 0.05);
                if (ticks >= HotZoneConfig.STUN_SECONDS.get() * 20) hunting(30);
            }
            case STAGGER -> {
                getNavigation().stop();
                if (ticks < STAGGER_TICKS) return;
                if (rage && !second && valid(target)) {
                    second = true;
                    warnNow();
                } else hunting(HotZoneConfig.CHARGE_REST.get() * 20);
            }
        }
    }

    private void hunting(int restTicks) {
        act(Act.HUNT);
        second = false;
        rest = restTicks;
        target = null; // somebody else's turn, maybe
    }

    private boolean valid(@Nullable ServerPlayer p) {
        return p != null && p.isAlive() && p.level() == level() && !p.isCreative() && !p.isSpectator() && !Senses.down(p) && p.distanceToSqr(middle) < 30 * 30;
    }

    private void hunt() {
        if (!valid(target)) {
            List<ServerPlayer> all = Senses.players((ServerLevel) level()).stream().filter(this::valid).toList();
            target = all.isEmpty() ? null : all.get(getRandom().nextInt(all.size()));
            lance = 0;
        }
        if (target == null) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(target, 30f, 30f);
        if (lance > 0) {
            getNavigation().stop();
            if (++lance == LANCE_HIT && near(target) && target.hurt(damageSources().mobAttack(this), HotZoneConfig.LANCE_DAMAGE.get().floatValue())) shove(target, target.position().subtract(position()), 0.8);
            if (lance > LANCE_HIT + 12) lance = 0;
            return;
        }
        if (near(target) && lanceRest == 0) {
            lance = 1;
            lanceRest = LANCE_REST;
            triggerAnim("actions", "lance");
            return;
        }
        if (rest == 0 && onGround() && distanceTo(target) >= CHARGE_FROM && hasLineOfSight(target) && clearWay(target)) warnNow();
        else if (ticks % 10 == 1) getNavigation().moveTo(target, 1.0);
    }

    /** Whether its whole body fits through to there. Without this it would run into the pillar beside somebody who just stands still. */
    private boolean clearWay(LivingEntity e) {
        Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
        Vec3 dir = to.normalize(), side = new Vec3(-dir.z, 0, dir.x).scale(getBbWidth() / 2 + 0.1), end = dir.scale(Math.max(0, to.length() - 1.5));
        for (int s = -1; s <= 1; s += 2) {
            Vec3 start = position().add(side.scale(s)).add(0, 1, 0);
            if (level().clip(new ClipContext(start, start.add(end), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) return false;
        }
        return true;
    }

    private boolean near(LivingEntity e) { return getBoundingBox().inflate(LANCE_REACH, 1, LANCE_REACH).intersects(e.getBoundingBox()); }

    private void warnNow() {
        act(Act.WARN);
        lance = 0;
        getNavigation().stop();
        triggerAnim("actions", "trample");
        sound(SoundEvents.HORSE_ANGRY, 3f, 0.6f);
    }

    /** It rears up and follows you with its lance; sparks show the way it will take. */
    private void warn(ServerLevel level) {
        if (!valid(target)) {
            hunting(20);
            return;
        }
        getNavigation().stop();
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        if (to.lengthSqr() > 0.01) {
            way = to.normalize();
            face();
        }
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 3, 0.8, 0.1, 0.8, 0.02);
        if (ticks % 4 == 0) for (int i = 2; i < to.length(); i++)
            level.sendParticles(ParticleTypes.CRIT, getX() + way.x * i, getY() + 0.3, getZ() + way.z * i, 2, 0.1, 0.05, 0.1, 0);
        if (ticks >= Math.round(HotZoneConfig.WARN_SECONDS.get() * 20 * (rage ? 0.7 : 1))) run();
    }

    private void run() {
        act(Act.CHARGE);
        from = position();
        trampled.clear();
        sound(SoundEvents.HORSE_GALLOP, 3f, 0.7f);
        sound(SoundEvents.RAVAGER_ROAR, 1.5f, 1.1f);
    }

    /** Straight on, through everybody, until something stops it. */
    private void charge(ServerLevel level) {
        face();
        double run = position().subtract(from).horizontalDistance();
        if (ticks > 2 && horizontalCollision) {
            boolean pillar = position().subtract(middle).horizontalDistance() < ArenaRoom.PILLARS_END;
            setDeltaMovement(Vec3.ZERO);
            if (pillar && run >= RUN_UP) stun();
            else {
                act(Act.STAGGER);
                sound(SoundEvents.RAVAGER_STEP, 2f, 0.6f);
            }
            return;
        }
        if (ticks > CHARGE_MOST) {
            act(Act.STAGGER);
            return;
        }
        setDeltaMovement(way.x * HotZoneConfig.CHARGE_SPEED.get(), getDeltaMovement().y, way.z * HotZoneConfig.CHARGE_SPEED.get());
        hasImpulse = true;
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 4, 0.6, 0.1, 0.6, 0.03);
        AABB lanceBox = getBoundingBox().move(way.scale(1.2)).inflate(0.4, 0, 0.4).expandTowards(0, 2, 0); // up to the ceiling: flying is no way out
        for (ServerPlayer p : Senses.players(level)) {
            if (!valid(p) || !lanceBox.intersects(p.getBoundingBox()) || !trampled.add(p.getId())) continue;
            if (p.hurt(damageSources().mobAttack(this), HotZoneConfig.CHARGE_DAMAGE.get().floatValue())) shove(p, way, 1.5);
        }
    }

    void stun() {
        act(Act.STUNNED);
        second = false;
        sound(SoundEvents.ANVIL_LAND, 2f, 0.6f);
        sound(SoundEvents.RAVAGER_STUNNED, 3f, 0.8f);
        ((ServerLevel) level()).sendParticles(ParticleTypes.EXPLOSION, getX() + way.x, getY() + 1.5, getZ() + way.z, 4, 0.5, 0.5, 0.5, 0);
    }

    private void face() {
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private static void shove(LivingEntity e, Vec3 to, double strength) {
        Vec3 flat = to.multiply(1, 0, 1).normalize();
        e.push(flat.x * strength, 0.4, flat.z * strength);
        e.hurtMarked = true;
    }

    /** For tests: runs at the nearest pillar from the middle of the hall. */
    void testCharge() {
        int zone = ArenaRoom.zoneAt(middle.x);
        moveTo(middle.x, middle.y, middle.z, 0f, 0f);
        way = ArenaRoom.pillar(zone, 0).getBottomCenter().subtract(middle).multiply(1, 0, 1).normalize();
        run();
    }

    // ---- what it takes ----------------------------------------------------------------------------------

    /** Its plates stop most of it, unless it is stunned. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (act() == Act.ASLEEP) return false;
        boolean open = act() == Act.STUNNED;
        amount = Math.min(amount, HotZoneConfig.HIT_MOST.get().floatValue()) * (open ? HotZoneConfig.STUNNED_SHARE : HotZoneConfig.ARMORED_SHARE).get().floatValue();
        if (!open && tickCount - lastClang > 5) {
            lastClang = tickCount;
            sound(SoundEvents.SHIELD_BLOCK, 1f, 0.7f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.6, getZ(), 6, 0.6, 0.6, 0.6, 0.2);
            if (source.getEntity() instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("message.alekseyshordes.arena.armored").withStyle(ChatFormatting.YELLOW), true);
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) {
            triggerAnim("actions", "death");
            sound(SoundEvents.HORSE_DEATH, 3f, 0.5f);
        }
    }

    String describe() {
        return String.format(Locale.ROOT, "%s, health %.0f of %.0f%s", act(), getHealth(), getMaxHealth(), rage ? ", in rage" : "");
    }

    @Override protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected SoundEvent getAmbientSound() { return act() == Act.ASLEEP ? null : SoundEvents.ZOMBIE_HORSE_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ZOMBIE_HORSE_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_HORSE_DEATH; }

    // ---- how it moves -----------------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 4, state -> {
            if (isDeadOrDying()) return PlayState.STOP;
            return state.setAndContinue(switch (act()) {
                case STUNNED, ASLEEP -> SLUMPED;
                case CHARGE -> RUN;
                default -> state.isMoving() ? WALK : IDLE;
            });
        }));
        AnimationController<OutriderEntity> actions = new AnimationController<>(this, "actions", 2, state -> PlayState.STOP);
        for (String a : new String[] {"lance", "trample", "alert"}) actions.triggerableAnim(a, RawAnimation.begin().thenPlay(ANIM + a));
        actions.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold(ANIM + "death"));
        controllers.add(actions);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
