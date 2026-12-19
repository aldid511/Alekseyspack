package dev.aleksey.hordes.mob;

import net.minecraft.core.BlockPos;
import dev.aleksey.hordes.sleep.SleepPayload;
import dev.aleksey.hordes.sleep.SleepPose;
import dev.aleksey.hordes.sleep.Sleepers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A Blighted horde zombie (walker, runner, brute). Still a {@link Zombie}, so everything that works
 * on horde zombies (swarm AI, breaching, den sleepers, infection, door breaking) works on these too.
 * <p>
 * Attacks are telegraphed: when the vanilla melee goal swings, the zombie starts one of its attack
 * animations, and the hit only lands at the animation's hit frame if the target is still in reach
 * (plus a little slack). Backing off during the wind-up dodges it.
 * <p>
 * Differences from vanilla zombies: never babies, no reinforcements, no random gear (the model has no
 * hands to hold it), do not burn in daylight, do not turn into drowned, and drop vanilla zombie loot.
 * <p>
 * Den sleepers: the den state (persistent data {@link Sleepers#KEY}) is mirrored to the client, where the
 * mob plays its own sleep pose animation, and on waking blends from it back to standing over the get-up time.
 */
public class BlightedZombie extends Zombie implements GeoEntity {
    private static final int ALERT_COOLDOWN = 200;
    /** 0 = awake; 1-6 = asleep in SleepPose ordinal+1; 11-16 = getting up from that pose. */
    private static final EntityDataAccessor<Byte> SLEEP = SynchedEntityData.defineId(BlightedZombie.class, EntityDataSerializers.BYTE);
    private static final String[] SLEEP_ANIMS = {"sleep_back", "sleep_face", "sleep_side", "sleep_slumped", "sleep_hunched", "sleep_standing"};

    private final BlightedKind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final RawAnimation idle, walk, run;
    private final RawAnimation[] sleepAnims = new RawAnimation[SLEEP_ANIMS.length];

    @Nullable private LivingEntity attackTarget;
    @Nullable private BlightedKind.Attack attack;
    private int attackTicks;
    private int alertCooldown;

    public BlightedZombie(EntityType<? extends Zombie> type, Level level, BlightedKind kind) {
        super(type, level);
        this.kind = kind;
        this.idle = RawAnimation.begin().thenLoop(anim("idle"));
        this.walk = RawAnimation.begin().thenLoop(anim("walk"));
        this.run = RawAnimation.begin().thenLoop(anim(kind == BlightedKind.RUNNER ? "run" : "walk"));
        for (int i = 0; i < SLEEP_ANIMS.length; i++) sleepAnims[i] = RawAnimation.begin().thenLoop(anim(SLEEP_ANIMS[i]));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SLEEP, (byte) 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 4 == 0) entityData.set(SLEEP, sleepCode());
    }

    /** Reads the den sleep state the den module keeps in persistent data. */
    private byte sleepCode() {
        CompoundTag d = getPersistentData().getCompound(Sleepers.KEY);
        if (!d.contains("state")) return 0;
        int pose = SleepPose.byId(d.getInt("pose")).ordinal();
        return switch (d.getInt("state")) {
            case SleepPayload.ASLEEP -> (byte) (1 + pose);
            case SleepPayload.WAKING -> (byte) (11 + pose);
            default -> 0;
        };
    }

    public BlightedKind kind() {
        return kind;
    }

    private String anim(String name) {
        return "animation." + kind.id + "." + name;
    }

    // ---------------------------------------------------------------- attacks

    /** Called by the melee goal when in reach: start the wind-up instead of hitting at once. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (attack != null || !(target instanceof LivingEntity living)) return false;
        BlightedKind.Attack[] all = kind.attacks;
        attack = all[getRandom().nextInt(all.length)];
        attackTarget = living;
        attackTicks = 0;
        triggerAnim("actions", attack.anim());
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (alertCooldown > 0) alertCooldown--;
        if (attack == null) return;
        attackTicks++;
        LivingEntity t = attackTarget;
        if (t != null && t.isAlive()) getLookControl().setLookAt(t, 30f, 30f);
        if (kind == BlightedKind.BRUTE && attackTicks < attack.hitTick()) getNavigation().stop();
        if (attackTicks == attack.hitTick() && t != null && t.isAlive() && inReach(t)) {
            if (super.doHurtTarget(t) && attack.extraKnockback() > 0) {
                Vec3 away = t.position().subtract(position()).multiply(1, 0, 1).normalize().scale(attack.extraKnockback());
                t.push(away.x, 0.25, away.z);
                t.hurtMarked = true;
            }
        }
        if (attackTicks >= attack.length()) {
            attack = null;
            attackTarget = null;
        }
    }

    private boolean inReach(LivingEntity t) {
        return getAttackBoundingBox().inflate(kind.reachSlack, 0.25, kind.reachSlack).intersects(t.getHitbox());
    }

    /** Spotting a target after being idle (or woken up) plays the alert roar. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity old = getTarget();
        super.setTarget(target);
        if (!level().isClientSide && old == null && target != null && alertCooldown <= 0 && !isNoAi()) {
            alertCooldown = ALERT_COOLDOWN;
            triggerAnim("actions", "alert");
        }
    }

    // ---------------------------------------------------------------- vanilla zombie behaviour we drop

    @Override
    public void setBaby(boolean baby) {
        super.setBaby(false);
    }

    @Override
    protected void handleAttributes(float difficulty) {
        // no random leader / reinforcement / knockback bonuses: stats come from BlightedKind
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
    }

    /** Blighted mobs never burn; world walkers burn at dawn like zombies, except the husk-like parched walker. */
    @Override
    protected boolean isSunSensitive() {
        return kind.world() && kind != BlightedKind.PARCHED;
    }

    private static final net.minecraft.resources.ResourceLocation WEEK_HEALTH = dev.aleksey.hordes.AlekseysHordes.id("week_health");
    private static final net.minecraft.resources.ResourceLocation WEEK_DAMAGE = dev.aleksey.hordes.AlekseysHordes.id("week_damage");

    /** World walkers get slightly stronger each week of world time: health +10% per week, damage +4% per week (cap +60%). */
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType type,
            @Nullable net.minecraft.world.entity.SpawnGroupData data) {
        net.minecraft.world.entity.SpawnGroupData result = super.finalizeSpawn(level, difficulty, type, data);
        if (kind.world()) {
            long week = level.getLevel().getDayTime() / 24000L / 7L;
            var hp = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            var dmg = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            if (hp != null && week > 0 && !hp.hasModifier(WEEK_HEALTH)) {
                hp.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(WEEK_HEALTH, 0.10 * week,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                setHealth(getMaxHealth());
            }
            if (dmg != null && week > 0 && !dmg.hasModifier(WEEK_DAMAGE)) {
                dmg.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(WEEK_DAMAGE, Math.min(0.60, 0.04 * week),
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
        return result;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public float getVoicePitch() {
        float base = switch (kind) {
            case BRUTE -> 0.65f;
            case RUNNER -> 1.2f;
            default -> 0.9f;
        };
        return base + (getRandom().nextFloat() - 0.5f) * 0.15f;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (kind == BlightedKind.BRUTE) playSound(net.minecraft.sounds.SoundEvents.RAVAGER_STEP, 0.35f, 1.2f);
        else super.playStepSound(pos, state);
    }

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        return EntityType.ZOMBIE.getDefaultLootTable();
    }

    // ---------------------------------------------------------------- animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 4, state -> {
            if (isDeadOrDying()) return PlayState.STOP;
            int sleep = entityData.get(SLEEP);
            if (sleep >= 1 && sleep <= 6) {
                state.getController().transitionLength(4);
                return state.setAndContinue(sleepAnims[sleep - 1]);
            }
            if (sleep >= 11) {
                // getting up: blend from the sleep pose to standing over the den's get-up time
                state.getController().transitionLength(SleepPose.byId(sleep - 11).wakeTicks);
                return state.setAndContinue(idle);
            }
            state.getController().transitionLength(4);
            if (!state.isMoving()) return state.setAndContinue(idle);
            return state.setAndContinue(isAggressive() ? run : walk);
        }));
        AnimationController<BlightedZombie> actions = new AnimationController<>(this, "actions", 2, state -> PlayState.STOP);
        for (BlightedKind.Attack a : kind.attacks) actions.triggerableAnim(a.anim(), RawAnimation.begin().thenPlay(anim(a.anim())));
        actions.triggerableAnim("alert", RawAnimation.begin().thenPlay(anim("alert")));
        controllers.add(actions);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
