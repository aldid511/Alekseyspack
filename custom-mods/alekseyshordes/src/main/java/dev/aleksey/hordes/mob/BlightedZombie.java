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
public class BlightedZombie extends Zombie implements GeoEntity, dev.aleksey.survival.world.LiesDown {
    private static final int ALERT_COOLDOWN = 200;
    /** 0 = awake; 1-6 = asleep in SleepPose ordinal+1; 11-16 = getting up from that pose. */
    private static final EntityDataAccessor<Byte> SLEEP = SynchedEntityData.defineId(BlightedZombie.class, EntityDataSerializers.BYTE);
    private static final String[] SLEEP_ANIMS = {"sleep_back", "sleep_face", "sleep_side", "sleep_slumped", "sleep_hunched", "sleep_standing"};

    /** H tier of a world walker (0-5), synced for the info overlay. Stat ladder: +25% health, +15% damage, +1 armor per tier. */
    private static final EntityDataAccessor<Byte> TIER = SynchedEntityData.defineId(BlightedZombie.class, EntityDataSerializers.BYTE);
    /** Debug text for the mob info overlay: "state|target", filled by the horde director for mobs near players. */
    private static final EntityDataAccessor<String> AI_INFO = SynchedEntityData.defineId(BlightedZombie.class, EntityDataSerializers.STRING);

    private final BlightedKind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final RawAnimation idle, walk, run, fallen;
    private final RawAnimation[] sleepAnims = new RawAnimation[SLEEP_ANIMS.length];

    @Nullable private LivingEntity attackTarget;
    @Nullable private BlightedKind.Attack attack;
    private int attackTicks;
    private int attackEnd;
    private int alertCooldown;

    public BlightedZombie(EntityType<? extends Zombie> type, Level level, BlightedKind kind) {
        super(type, level);
        this.kind = kind;
        this.idle = RawAnimation.begin().thenLoop(anim("idle"));
        this.walk = RawAnimation.begin().thenLoop(anim("walk"));
        this.run = RawAnimation.begin().thenLoop(anim(kind == BlightedKind.RUNNER || kind == BlightedKind.REGULAR_RUNNER || kind == BlightedKind.STEED ? "run" : "walk"));
        this.fallen = RawAnimation.begin().thenPlayAndHold(anim("death"));
        for (int i = 0; i < SLEEP_ANIMS.length; i++) sleepAnims[i] = RawAnimation.begin().thenLoop(anim(SLEEP_ANIMS[i]));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SLEEP, (byte) 0);
        builder.define(TIER, (byte) 0);
        builder.define(AI_INFO, "");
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

    public int worldTier() {
        return entityData.get(TIER);
    }

    /** Sets the H tier once at spawn and applies its stat ladder (permanent modifiers, saved with the mob). */
    public void setWorldTier(int tier) { setWorldTier(tier, tier); }

    /** Same, with fewer steps of the stat ladder than the tier: for kinds whose base stats are already of a higher tier. */
    public void setWorldTier(int tier, int steps) {
        entityData.set(TIER, (byte) tier);
        if (steps <= 0) return;
        multiply(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, dev.aleksey.hordes.AlekseysHordes.id("tier_health"), 1.0 + 0.25 * steps);
        multiply(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, dev.aleksey.hordes.AlekseysHordes.id("tier_damage"), 1.0 + 0.15 * steps);
        var armor = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        if (armor != null) armor.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                dev.aleksey.hordes.AlekseysHordes.id("tier_armor"), steps, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        setHealth(getMaxHealth());
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("WorldTier", entityData.get(TIER));
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(TIER, tag.getByte("WorldTier"));
    }

    public String aiInfo() { return entityData.get(AI_INFO); }

    public void setAiInfo(String info) {
        if (!info.equals(entityData.get(AI_INFO))) entityData.set(AI_INFO, info);
    }

    /** Plays one of this kind's extra animations (dig, spit, burst, scream, rally) or any attack animation. */
    public void play(String animName) {
        if (!level().isClientSide) triggerAnim("actions", animName);
    }

    /** Melee crosshair slack so arms and a leaning head can be targeted (bullets use HitShape). */
    @Override
    public float getPickRadius() {
        return 0.25f;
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
        attackEnd = kind.world() ? Math.round(attack.length() * dev.aleksey.hordes.WorldConfig.ATTACK_RECOVERY_MULT.get().floatValue()) : attack.length();
        // Brutes recover slowly, runners and screamers quickly (never before their hit lands).
        if (kind.brute()) attackEnd = Math.round(attackEnd * 1.5f);
        else if (kind.quick()) attackEnd = Math.max(attack.hitTick() + 2, Math.round(attackEnd * 0.7f));
        triggerAnim("actions", attack.anim());
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (alertCooldown > 0) alertCooldown--;
        if (dev.aleksey.hordes.melee.Stun.stunned(this)) return;
        Abilities.tick(this);
        if (attack == null) return;
        attackTicks++;
        LivingEntity t = attackTarget;
        if (t != null && t.isAlive()) getLookControl().setLookAt(t, 30f, 30f);
        if (kind.brute() && attackTicks < attack.hitTick()) getNavigation().stop();
        if (attackTicks == attack.hitTick() && t != null && t.isAlive() && !dev.aleksey.hordes.swarm.Senses.down(t) && inReach(t)) {
            if (super.doHurtTarget(t) && attack.extraKnockback() > 0) {
                Vec3 away = t.position().subtract(position()).multiply(1, 0, 1).normalize().scale(attack.extraKnockback());
                t.push(away.x, 0.25, away.z);
                t.hurtMarked = true;
            }
        }
        if (attackTicks >= attackEnd) {
            attack = null;
            attackTarget = null;
        }
    }

    /** Stunned (melee/Stun): the attack it had begun is lost. */
    public void interrupt() {
        BlightedPowers.interrupt(this);
        attack = null;
        attackTarget = null;
        stopTriggeredAnim("actions", null);
    }

    private boolean inReach(LivingEntity t) {
        return getAttackBoundingBox().inflate(kind.reachSlack, 0.25, kind.reachSlack).intersects(t.getHitbox());
    }

    /** Wide ones (brutes) don't fit up a ladder. */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(net.minecraft.world.level.Level level) {
        return getType().getWidth() <= 1.0f ? new ClimbNavigation(this, level) : super.createNavigation(level);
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

    private static final net.minecraft.resources.ResourceLocation CONFIG_HEALTH = dev.aleksey.hordes.AlekseysHordes.id("config_health");
    private static final net.minecraft.resources.ResourceLocation CONFIG_DAMAGE = dev.aleksey.hordes.AlekseysHordes.id("config_damage");
    private static final net.minecraft.resources.ResourceLocation CONFIG_SPEED = dev.aleksey.hordes.AlekseysHordes.id("config_speed");

    /** Applies the world walker config multipliers once at spawn (saved with the mob as permanent modifiers). */
    private void applyConfig() {
        multiply(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, CONFIG_HEALTH, dev.aleksey.hordes.WorldConfig.HEALTH_MULT.get());
        multiply(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, CONFIG_DAMAGE, dev.aleksey.hordes.WorldConfig.DAMAGE_MULT.get());
        multiply(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, CONFIG_SPEED, dev.aleksey.hordes.WorldConfig.SPEED_MULT.get());
        setHealth(getMaxHealth());
    }

    private void multiply(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            net.minecraft.resources.ResourceLocation id, double mult) {
        var inst = getAttribute(attr);
        if (inst == null || mult == 1.0 || inst.hasModifier(id)) return;
        inst.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, mult - 1.0,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Hit reaction flinch (world walkers only; the Blighted models have no hurt animation). */
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && kind.world() && !level().isClientSide && attack == null && isAlive() && getRandom().nextFloat() < 0.5f) triggerAnim("actions", "hurt");
        return hit;
    }

    /** Plays the death animation (every kind has one); the renderer does not tip the corpse over. */
    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (!level().isClientSide) triggerAnim("actions", "death");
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

    /** Nothing stops a juggernaut, cobwebs included. */
    @Override
    public void makeStuckInBlock(net.minecraft.world.level.block.state.BlockState state, Vec3 slow) {
        if (kind != BlightedKind.JUGGERNAUT) super.makeStuckInBlock(state, slow);
    }

    /** Blighted mobs never burn in daylight, world walkers included. */
    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    public static final net.minecraft.resources.ResourceLocation WEEK_HEALTH = dev.aleksey.hordes.AlekseysHordes.id("week_health");
    private static final net.minecraft.resources.ResourceLocation WEEK_DAMAGE = dev.aleksey.hordes.AlekseysHordes.id("week_damage");

    /** Regular infected and biome walkers grow with the H tier during the campaign (setWorldTier), then like the horde: per endless week +10% health, +4% damage (cap +60%). */
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType type,
            @Nullable net.minecraft.world.entity.SpawnGroupData data) {
        net.minecraft.world.entity.SpawnGroupData result = super.finalizeSpawn(level, difficulty, type, data);
        if (kind.world()) {
            applyConfig();
            int week = dev.aleksey.hordes.director.NightPlan.endlessWeek(
                    dev.aleksey.hordes.director.HordeState.get(level.getLevel().getServer()).week);
            var hp = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            var dmg = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            if (hp != null && week > 0 && !hp.hasModifier(WEEK_HEALTH)) {
                hp.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(WEEK_HEALTH, dev.aleksey.hordes.WorldConfig.WEEK_HEALTH.get() * week,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                setHealth(getMaxHealth());
            }
            if (dmg != null && week > 0 && !dmg.hasModifier(WEEK_DAMAGE)) {
                dmg.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(WEEK_DAMAGE, Math.min(dev.aleksey.hordes.WorldConfig.DAMAGE_CAP.get(), dev.aleksey.hordes.WorldConfig.WEEK_DAMAGE.get() * week),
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
            case BRUTE, REGULAR_BRUTE -> 0.65f;
            case RUNNER, REGULAR_RUNNER -> 1.2f;
            case REGULAR_SCREAMER -> 1.35f;
            case STEED -> 0.7f;
            default -> 0.9f;
        };
        return base + (getRandom().nextFloat() - 0.5f) * 0.15f;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (kind == BlightedKind.STEED) playSound(net.minecraft.sounds.SoundEvents.HORSE_STEP, 0.5f, 0.8f);
        else if (kind.brute()) playSound(net.minecraft.sounds.SoundEvents.RAVAGER_STEP, 0.35f, 1.2f);
        else super.playStepSound(pos, state);
    }

    /** Drops nothing: what it has is on its body (survival/BodyHooks). */
    private static final ResourceKey<LootTable> WORLD_LOOT = ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
            dev.aleksey.hordes.AlekseysHordes.id("entities/world_walker"));

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() { return WORLD_LOOT; }

    // ---------------------------------------------------------------- animation

    /** Only on the client, for the model of a dead one (survival's Corpse): 0 = alive, 1 = falls over, 2 = lies there. */
    private int down;

    @Override
    public void lieDown(boolean already) { down = already ? 2 : 1; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 4, state -> {
            if (isDeadOrDying()) return PlayState.STOP;
            if (down > 0) {
                state.getController().transitionLength(down == 2 ? 0 : 2);
                state.getController().setAnimationSpeed(down == 2 ? 100 : 1);
                return state.setAndContinue(fallen);
            }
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
        if (kind.world()) actions.triggerableAnim("hurt", RawAnimation.begin().thenPlay(anim("hurt")));
        for (String x : kind.extras()) actions.triggerableAnim(x, RawAnimation.begin().thenPlay(anim(x)));
        actions.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold(anim("death")));
        actions.triggerableAnim("alert", RawAnimation.begin().thenPlay(anim("alert")));
        controllers.add(actions);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
