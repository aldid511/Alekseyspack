package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.breach.BlockHealth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Gravewarden: H3 den boss at the top of the den skyscraper (design: "Gravewarden boss
 * redesign" doc, 2026-12-16).
 * <ul>
 * <li>Throws cement pallets from the stacks on his floor; each impact breaks blocks and fills the
 * boss floor and the floors above and below with dust. With no pallets left he tears chunks off
 * concrete and stone brick cover instead (double cooldown).</li>
 * <li>Charges through cover: breaks blocks in a 3x3 path, up to 3 layers deep, and is stunned when
 * he hits a 4th layer or the reinforced shell.</li>
 * <li>Fist slam and claw swipe up close. Every attack needs line of sight.</li>
 * <li>Chases players through the tower's stairs; leaves the tower never.</li>
 * <li>Rage at 40% HP: a scream that wakes every den_skyscraper zombie in the tower and sends it at
 * the player, 30% less damage taken, 20% shorter cooldowns, 20% faster.</li>
 * <li>Damage: chest heart from the front x1.5, at most 75 damage per hit.</li>
 * </ul>
 */
public class GravewardenEntity extends Monster implements GeoEntity {
    // Animations (see tools/mob-models/gen_anims.py)
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.gravewarden.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.gravewarden.walk");
    private static final RawAnimation CARRY = RawAnimation.begin().thenLoop("animation.gravewarden.carry");
    private static final RawAnimation SLAM = RawAnimation.begin().thenPlay("animation.gravewarden.slam");
    private static final RawAnimation SWIPE = RawAnimation.begin().thenPlay("animation.gravewarden.swipe");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("animation.gravewarden.roar");
    private static final RawAnimation LIFT = RawAnimation.begin().thenPlay("animation.gravewarden.lift");
    private static final RawAnimation THROW = RawAnimation.begin().thenPlay("animation.gravewarden.throw");
    private static final RawAnimation CHARGE_WINDUP = RawAnimation.begin().thenPlay("animation.gravewarden.charge_windup");
    private static final RawAnimation CHARGE = RawAnimation.begin().thenLoop("animation.gravewarden.charge");
    private static final RawAnimation STUNNED = RawAnimation.begin().thenPlay("animation.gravewarden.stunned");
    private static final RawAnimation RECOVER = RawAnimation.begin().thenPlay("animation.gravewarden.recover");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.gravewarden.death");

    /** Ticks each action lasts, and the tick (counted from the start) its effect lands. */
    private enum Action {
        NONE(0, 0), SLAM(32, 18), BASH(32, 18), SWIPE(18, 9), ROAR(40, 10), SCREAM(40, 10),
        LIFT(30, 12), THROW(16, 7), CHARGE_WINDUP(20, 20), CHARGE(44, -1), STUN(40, -1);
        final int length, impact;
        Action(int length, int impact) { this.length = length; this.impact = impact; }
    }

    /** What he is holding overhead. */
    public static final byte HELD_NONE = 0, HELD_PALLET = 1, HELD_CHUNK = 2;

    // Den tags (set by the den builder; see den-design notes).
    public static final String TAG_TOWER = "den_skyscraper", TAG_ASLEEP = "den_asleep", TAG_ALERT = "den_alert";

    public static final float MAX_HEALTH = 1200f;
    private static final float SLAM_DAMAGE = 22f, SWIPE_DAMAGE = 14f, CHARGE_DAMAGE = 20f;
    private static final float SLAM_BLOCK_DAMAGE = 150f;
    private static final float WEAK_POINT_MULTIPLIER = 1.5f, HIT_CAP = 75f;
    private static final float RAGE_HEALTH = 0.4f, RAGE_DAMAGE_TAKEN = 0.7f, RAGE_COOLDOWN = 0.8f;
    private static final int SLAM_COOLDOWN = 110, THROW_COOLDOWN = 180, CHARGE_COOLDOWN = 240;
    private static final int MELEE_INTERVAL = 20;
    private static final double THROW_MIN = 8, THROW_MAX = 32, CHARGE_MIN = 6, CHARGE_MAX = 20;
    private static final double PALLET_GRAB_REACH = 3.5, PALLET_SEARCH = 24, TEAR_REACH = 3.5;
    private static final double CHARGE_SPEED = 0.65, CHARGE_MAX_DISTANCE = 22;
    private static final int CHARGE_MAX_LAYERS = 3;
    private static final int DUST_PER_IMPACT = 400, DUST_MAX = 1200;
    private static final double DUST_SIGHT = 12;
    private static final int LEASH_TICKS = 600;
    private static final int DEATH_TICKS = 50;
    private static final TagKey<Block> CONCRETES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "concretes"));

    private static final EntityDataAccessor<Byte> HELD = SynchedEntityData.defineId(GravewardenEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(GravewardenEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    private ArenaBounds arena;
    private boolean arenaFromDen;
    private BlockPos home;

    private Action action = Action.NONE;
    private int actionTick;
    private int slamCooldown, throwCooldown = 60, chargeCooldown = 100;
    private boolean roaredAtStart, enraged;

    // Pallet fetching and lifting
    private BlockPos fetchPos;
    private int fetchTicks;
    private BlockPos liftPos;
    private boolean liftIsTear;

    // Charge
    private Vec3 chargeDir = Vec3.ZERO, chargeStart = Vec3.ZERO;
    private double chargeLength;
    private final Set<Integer> chargeLayers = new HashSet<>();

    // Dust and leash
    private int dustTicks;
    private int leashTicks;

    // Stuck detection: if he has a path but hasn't moved for a while, he smashes through what's in front.
    private Vec3 stuckFrom = Vec3.ZERO;
    private int stuckTicks;

    // Per-hit damage cap: hits from one attacker in one tick share a single cap.
    private long capTick = -1;
    private int capAttacker;
    private float capUsed;

    public GravewardenEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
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
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HELD, HELD_NONE);
        builder.define(ENRAGED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new ChaseGoal(this));
        goalSelector.addGoal(5, new ReturnHomeGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Zombie.class, GravewardenEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, p -> arena == null || arena.inFootprint(p)));
    }

    // ---------------------------------------------------------------- state

    public byte held() { return entityData.get(HELD); }
    public boolean isEnraged() { return entityData.get(ENRAGED); }
    public boolean isBusy() { return action != Action.NONE; }
    boolean isFetching() { return fetchPos != null; }

    /** The tower this boss fights in. */
    public void setArena(ArenaBounds arena) {
        this.arena = arena;
        this.arenaFromDen = true;
    }

    private ArenaBounds arena() {
        if (arena == null) arena = ArenaBounds.around(blockPosition());
        return arena;
    }

    private int cooldown(int ticks) {
        return enraged ? Math.round(ticks * RAGE_COOLDOWN) : ticks;
    }

    int meleeInterval() {
        return cooldown(MELEE_INTERVAL);
    }

    private boolean dusty() {
        return dustTicks > 0;
    }

    /** Line of sight for attacks: a clear line from his eyes, and no further than 12 blocks in dust. */
    boolean canSee(LivingEntity target) {
        if (target == null || !target.isAlive() || !hasLineOfSight(target)) return false;
        return !dusty() || distanceToSqr(target) < DUST_SIGHT * DUST_SIGHT;
    }

    private void start(Action a, String anim) {
        action = a;
        actionTick = 0;
        triggerAnim("actions", anim);
        getNavigation().stop();
    }

    /** Called by the chase goal when the target is in reach and visible. */
    void startMelee(LivingEntity target) {
        if (isBusy()) return;
        if (slamCooldown <= 0) {
            start(Action.SLAM, "slam");
            slamCooldown = cooldown(SLAM_COOLDOWN);
        } else {
            start(Action.SWIPE, "swipe");
        }
    }

    // ---------------------------------------------------------------- main loop

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (home == null) home = blockPosition();
        arena();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        if (slamCooldown > 0) slamCooldown--;
        if (throwCooldown > 0) throwCooldown--;
        if (chargeCooldown > 0) chargeCooldown--;
        tickDust(level);

        LivingEntity target = getTarget();
        tickLeash(target);
        tickStuck();
        target = getTarget();

        // Rage goes off at 40% HP whether or not he has a target (creative players are never targets).
        if (!isBusy() && !enraged && !isDeadOrDying() && getHealth() < getMaxHealth() * RAGE_HEALTH) {
            start(Action.SCREAM, "roar");
        } else if (!isBusy() && target != null && target.isAlive()) {
            chooseAction(level, target);
        }
        if (isFetching() && !isBusy()) tickFetch(target);

        if (isBusy()) {
            getNavigation().stop();
            actionTick++;
            switch (action) {
                case CHARGE -> tickCharge(level);
                case STUN -> {}
                default -> {
                    if (target != null) getLookControl().setLookAt(target, 30f, 30f);
                    // A ranged wind-up is cancelled when the player ducks out of sight.
                    if ((action == Action.THROW || action == Action.CHARGE_WINDUP) && actionTick < action.impact && !canSee(target)) {
                        if (action == Action.THROW) throwCooldown = cooldown(THROW_COOLDOWN) / 2;
                        else chargeCooldown = cooldown(CHARGE_COOLDOWN) / 2;
                        action = Action.NONE;
                        triggerAnim("actions", "recover");
                        return;
                    }
                    if (actionTick == action.impact) impact(level, target);
                }
            }
            if (action != Action.NONE && actionTick >= action.length) endAction();
        }
    }

    private void endAction() {
        if (action == Action.CHARGE) triggerAnim("actions", "recover");
        action = Action.NONE;
    }

    private void chooseAction(ServerLevel level, LivingEntity target) {
        if (!roaredAtStart && canSee(target)) {
            roaredAtStart = true;
            start(Action.ROAR, "roar");
            return;
        }
        if (!canSee(target)) return;
        double d = Math.sqrt(distanceToSqr(target));

        if (held() != HELD_NONE) {
            if (d >= 5 && d <= THROW_MAX) start(Action.THROW, "throw");
            return;
        }
        if (chargeCooldown <= 0 && d >= CHARGE_MIN && d <= CHARGE_MAX && Math.abs(target.getY() - getY()) < 1.5 && onGround()) {
            chargeCooldown = cooldown(CHARGE_COOLDOWN);
            fetchPos = null;
            start(Action.CHARGE_WINDUP, "charge_windup");
            return;
        }
        if (throwCooldown <= 0 && d >= THROW_MIN && d <= THROW_MAX && !isFetching()) {
            BlockPos pallet = findPallet(level);
            if (pallet != null) {
                if (inGrabReach(pallet)) startLift(pallet, false);
                else { fetchPos = pallet; fetchTicks = 0; }
                return;
            }
            BlockPos chunk = findTearable(level);
            if (chunk != null) startLift(chunk, true);
            else throwCooldown = 40; // nothing to throw here; look again in 2 s
        }
    }

    private void tickFetch(LivingEntity target) {
        fetchTicks++;
        ServerLevel level = (ServerLevel) level();
        if (fetchTicks > 120 || target == null || !isPallet(level, fetchPos)) {
            fetchPos = null;
            throwCooldown = 40;
            return;
        }
        if (inGrabReach(fetchPos)) {
            BlockPos p = fetchPos;
            fetchPos = null;
            startLift(p, false);
        } else if (fetchTicks % 10 == 1) {
            // The stack itself is solid, so walk to within 2 blocks of it rather than onto it.
            var path = getNavigation().createPath(fetchPos, 2);
            if (path != null) getNavigation().moveTo(path, 1.0);
            else { fetchPos = null; throwCooldown = 40; }
        }
    }

    /** Pallet close enough to grab: within reach of his arms horizontally, and not above his head. */
    private boolean inGrabReach(BlockPos p) {
        double dx = p.getX() + 0.5 - getX(), dz = p.getZ() + 0.5 - getZ();
        double dy = p.getY() - getY();
        return dx * dx + dz * dz <= PALLET_GRAB_REACH * PALLET_GRAB_REACH && dy >= -1 && dy <= 3;
    }

    /** Large mobs catch on corners. When he has somewhere to go but hasn't moved in 1.5 s, he smashes the way open. */
    private void tickStuck() {
        if (isBusy() || getNavigation().isDone()) { stuckTicks = 0; stuckFrom = position(); return; }
        if (position().distanceToSqr(stuckFrom) > 0.25) { stuckTicks = 0; stuckFrom = position(); return; }
        if (++stuckTicks >= 30) {
            stuckTicks = 0;
            Vec3 next = getNavigation().getPath() != null && !getNavigation().getPath().isDone()
                    ? Vec3.atBottomCenterOf(getNavigation().getPath().getNextNodePos()) : null;
            if (next != null && next.subtract(position()).multiply(1, 0, 1).lengthSqr() > 0.01) {
                Vec3 d = next.subtract(position());
                setYRot((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f);
                yBodyRot = getYRot();
                yHeadRot = getYRot();
            }
            start(Action.BASH, "slam");
        }
    }

    /** Smashes the 3-wide, 4-tall slice in front of him (never the reinforced shell, stairs or slabs). */
    private void bash(ServerLevel level) {
        Vec3 dir = Vec3.directionFromRotation(0, getYRot());
        Vec3 perp = new Vec3(-dir.z, 0, dir.x);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f, 0.6f);
        for (double ahead : new double[] {1.5, 2.3}) for (int l = -1; l <= 1; l++) for (int h = 0; h < 4; h++) {
            BlockPos p = BlockPos.containing(position().add(dir.scale(ahead)).add(perp.scale(l)).add(0, h + 0.5, 0));
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.getCollisionShape(level, p).isEmpty() || s.is(Blocks.REINFORCED_DEEPSLATE) || BlockHealth.INSTANCE.hp(s) < 0) continue;
            // Keep the stairs: they are the chase route between floors.
            if (s.is(BlockTags.STAIRS) || s.is(BlockTags.SLABS)) continue;
            level.destroyBlock(p, false, this);
        }
    }

    private void impact(ServerLevel level, LivingEntity target) {
        switch (action) {
            case SLAM -> slam(level);
            case BASH -> bash(level);
            case SWIPE -> {
                if (target != null && target.isAlive() && distanceToSqr(target) < 5.5 * 5.5 && inFront(target.position(), 0.2) && hasLineOfSight(target)) {
                    doHurtTarget(target);
                }
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
            }
            case ROAR -> roar(level);
            case SCREAM -> rage(level, target);
            case LIFT -> lift(level);
            case THROW -> throwHeld(level, target);
            case CHARGE_WINDUP -> beginCharge(level, target);
            default -> {}
        }
    }

    // ---------------------------------------------------------------- melee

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
            float dmg = (float) (SLAM_DAMAGE * (d < 1.8 ? 1.0 : 0.6));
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
            if (s.isAir() || s.is(Blocks.REINFORCED_DEEPSLATE)) continue;
            BlockDamage.hit(level, p, SLAM_BLOCK_DAMAGE * (dx == 0 && dz == 0 ? 1f : 0.5f));
        }
        BlockState ground = level.getBlockState(center.below());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.1, c.z, 60, 1.6, 0.1, 1.6, 0.25);
        }
    }

    private void roar(ServerLevel level) {
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3f, 0.55f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.5f, 0.7f);
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(14))) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        }
    }

    // ---------------------------------------------------------------- rage

    /** The scream at 40% HP: wakes every zombie in the tower and sends it at the player. */
    private void rage(ServerLevel level, LivingEntity target) {
        enraged = true;
        entityData.set(ENRAGED, true);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(AlekseysHordes.id("gravewarden_enraged"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        slamCooldown = Math.min(slamCooldown, cooldown(SLAM_COOLDOWN));
        throwCooldown = Math.min(throwCooldown, cooldown(THROW_COOLDOWN));
        chargeCooldown = Math.min(chargeCooldown, cooldown(CHARGE_COOLDOWN));

        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4f, 0.5f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4f, 0.4f);
        level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2.8, getZ(), 30, 1.0, 0.6, 1.0, 0);
        level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 3.2, getZ(), 1, 0, 0, 0, 0);

        ArenaBounds a = arena();
        Player victim = target instanceof Player p ? p : null;
        List<Player> inTower = new ArrayList<>();
        for (Player p : level.players()) if (p.isAlive() && !p.isSpectator() && a.inFootprint(p)) inTower.add(p);
        if (victim == null && !inTower.isEmpty()) victim = inTower.get(0);

        AABB column = a.column(level.getMinBuildHeight(), level.getMaxBuildHeight());
        for (Mob m : level.getEntitiesOfClass(Mob.class, column, m -> m.isAlive() && m.getTags().contains(TAG_TOWER))) {
            m.setNoAi(false);
            m.setSilent(false);
            m.removeTag(TAG_ASLEEP);
            m.addTag(TAG_ALERT);
            var follow = m.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null && !follow.hasModifier(AlekseysHordes.id("gravewarden_scream"))) {
                follow.addPermanentModifier(new AttributeModifier(AlekseysHordes.id("gravewarden_scream"), 64, AttributeModifier.Operation.ADD_VALUE));
            }
            Player prey = victim;
            if (prey == null || !inTower.isEmpty() && Math.abs(prey.getY() - m.getY()) > 40) prey = nearest(inTower, m);
            if (prey != null) m.setTarget(prey);
        }
    }

    private static Player nearest(List<Player> players, Entity from) {
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player p : players) {
            double d = p.distanceToSqr(from);
            if (d < bestD) { bestD = d; best = p; }
        }
        return best;
    }

    // ---------------------------------------------------------------- pallets

    private static boolean isPallet(ServerLevel level, BlockPos p) {
        return p != null && level.getBlockState(p).is(Blocks.LIGHT_GRAY_CONCRETE_POWDER);
    }

    /** Nearest cement pallet block (light gray concrete powder) on this floor, inside the tower. */
    private BlockPos findPallet(ServerLevel level) {
        BlockPos me = blockPosition();
        int r = (int) PALLET_SEARCH;
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int dy = -1; dy <= 3; dy++) {
            p.set(me.getX() + dx, me.getY() + dy, me.getZ() + dz);
            if (arenaFromDen && !arena.inFootprint(Vec3.atCenterOf(p))) continue;
            if (!level.getBlockState(p).is(Blocks.LIGHT_GRAY_CONCRETE_POWDER)) continue;
            double d = dx * dx + dz * dz + dy * dy * 4;
            if (d < bestD) { bestD = d; best = p.immutable(); }
        }
        return best;
    }

    /** A concrete or stone brick block within reach that he can tear off and throw. */
    private BlockPos findTearable(ServerLevel level) {
        BlockPos me = blockPosition();
        int r = (int) Math.ceil(TEAR_REACH);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int dy = 0; dy <= 3; dy++) {
            BlockPos p = me.offset(dx, dy, dz);
            if (!isTearable(level.getBlockState(p))) continue;
            double d = Vec3.atCenterOf(p).distanceToSqr(position().add(0, 1, 0));
            if (d <= TEAR_REACH * TEAR_REACH * 1.5 && d < bestD) { bestD = d; best = p; }
        }
        return best;
    }

    private static boolean isTearable(BlockState s) {
        return !s.is(Blocks.REINFORCED_DEEPSLATE) && (s.is(CONCRETES) || s.is(BlockTags.STONE_BRICKS));
    }

    private void startLift(BlockPos pos, boolean tear) {
        liftPos = pos;
        liftIsTear = tear;
        getLookControl().setLookAt(Vec3.atCenterOf(pos));
        start(Action.LIFT, "lift");
    }

    /** Grab tick of the lift: the pallet (or chunk) leaves the world and goes overhead. */
    private void lift(ServerLevel level) {
        if (liftPos == null) return;
        if (liftIsTear) {
            if (!isTearable(level.getBlockState(liftPos))) { action = Action.NONE; return; }
            int torn = 0;
            for (BlockPos p : BlockPos.betweenClosed(liftPos.offset(-1, -1, -1), liftPos.offset(1, 1, 1))) {
                if (torn >= 4) break;
                if (isTearable(level.getBlockState(p))) {
                    level.destroyBlock(p, false, this);
                    torn++;
                }
            }
            entityData.set(HELD, HELD_CHUNK);
            throwCooldown = cooldown(THROW_COOLDOWN) * 2;
        } else {
            if (!isPallet(level, liftPos)) { action = Action.NONE; return; }
            removeStack(level, liftPos);
            entityData.set(HELD, HELD_PALLET);
            throwCooldown = cooldown(THROW_COOLDOWN);
        }
        level.playSound(null, liftPos, SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.5f, 0.6f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.5f, 0.5f);
        liftPos = null;
    }

    /** Removes the whole 2x2 pallet stack: connected concrete powder and the spruce slab base. */
    private static void removeStack(ServerLevel level, BlockPos start) {
        List<BlockPos> open = new ArrayList<>(List.of(start));
        Set<BlockPos> seen = new HashSet<>(open);
        int removed = 0;
        while (!open.isEmpty() && removed < 16) {
            BlockPos p = open.remove(open.size() - 1);
            BlockState s = level.getBlockState(p);
            if (!s.is(Blocks.LIGHT_GRAY_CONCRETE_POWDER) && !s.is(Blocks.SPRUCE_SLAB)) continue;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.1);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            removed++;
            for (BlockPos n : new BlockPos[] {p.above(), p.below(), p.north(), p.south(), p.east(), p.west()}) {
                if (seen.add(n)) open.add(n);
            }
        }
    }

    /** Release tick of the throw: the pallet flies in an arc at where the target is now. */
    private void throwHeld(ServerLevel level, LivingEntity target) {
        byte kind = held();
        entityData.set(HELD, HELD_NONE);
        if (kind == HELD_NONE) return;
        CementPalletEntity pallet = new CementPalletEntity(level, this, kind);
        Vec3 from = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.0)).add(0, 4.0, 0);
        pallet.moveTo(from.x, from.y, from.z, getYRot(), 0);
        Vec3 aim = target != null ? target.position().add(0, target.getBbHeight() * 0.4, 0) : from.add(Vec3.directionFromRotation(0, getYRot()).scale(10));
        pallet.setDeltaMovement(ballistic(from, aim));
        level.addFreshEntity(pallet);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 2.0f, 0.4f);
    }

    /** Launch velocity that lands on aim, flat enough to stay under a 9-block ceiling. */
    private static Vec3 ballistic(Vec3 from, Vec3 aim) {
        Vec3 flat = new Vec3(aim.x - from.x, 0, aim.z - from.z);
        double dist = flat.length();
        double speed = 1.6;
        double t = Math.max(4, dist / speed);
        // Projectiles lose 1% of their speed every tick; aim a little long to make up for it.
        double drag = 1 + 0.005 * t;
        double vy = (aim.y - from.y) / t + 0.5 * CementPalletEntity.GRAVITY * t;
        Vec3 h = dist < 1e-3 ? Vec3.ZERO : flat.scale(speed * drag / dist);
        return new Vec3(h.x, vy * drag, h.z);
    }

    // ---------------------------------------------------------------- dust

    /** A pallet impact: starts or extends the dust over the boss floor and the floors above and below. */
    public void addDust() {
        dustTicks = Math.min(DUST_MAX, dustTicks + DUST_PER_IMPACT);
    }

    private void tickDust(ServerLevel level) {
        if (dustTicks <= 0) return;
        dustTicks--;
        if (dustTicks % 10 != 0) return;
        AABB zone = arena().dustZone();
        for (Player p : level.getEntitiesOfClass(Player.class, zone, p -> p.isAlive() && !p.isSpectator())) {
            p.addEffect(new MobEffectInstance(ModEntities.DUST, 40, 0, true, false, true));
            level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1.5, p.getZ(), 60, 6, 2.5, 6, 0.01);
            level.sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 1.5, p.getZ(), 30, 6, 2.5, 6, 0.01);
        }
    }

    // ---------------------------------------------------------------- charge

    /** End of the wind-up: lock the line toward where the player stands now and run. */
    private void beginCharge(ServerLevel level, LivingEntity target) {
        if (target == null || !canSee(target)) { action = Action.NONE; return; }
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1) { action = Action.NONE; return; }
        chargeDir = to.normalize();
        chargeStart = position();
        chargeLength = Math.min(CHARGE_MAX_DISTANCE, to.length() + 3);
        chargeLayers.clear();
        float yaw = (float) (Mth.atan2(chargeDir.z, chargeDir.x) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        action = Action.CHARGE;
        actionTick = 0;
        triggerAnim("actions", "charge");
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.5f, 0.8f);
    }

    private void tickCharge(ServerLevel level) {
        float yaw = (float) (Mth.atan2(chargeDir.z, chargeDir.x) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;

        if (actionTick > 2 && horizontalCollision) { hardStop(level); return; }
        if (!breakAhead(level)) { hardStop(level); return; }

        setDeltaMovement(chargeDir.x * CHARGE_SPEED, getDeltaMovement().y, chargeDir.z * CHARGE_SPEED);
        hurtMarked = true;
        BlockState ground = level.getBlockState(blockPosition().below());
        if (!ground.isAir() && actionTick % 2 == 0) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 10, 1.0, 0.1, 1.0, 0.1);
        }

        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5),
                e -> e != this && e.isAlive() && !(e instanceof Enemy))) {
            if (e.hurt(damageSources().mobAttack(this), CHARGE_DAMAGE)) {
                e.push(chargeDir.x * 1.6, 0.55, chargeDir.z * 1.6);
                e.hurtMarked = true;
                level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 2f, 0.5f);
            }
            endAction();
            return;
        }

        if (position().subtract(chargeStart).multiply(1, 0, 1).length() >= chargeLength) endAction();
    }

    /**
     * Breaks the 3x3 path just ahead (3 wide, 3 tall). Returns false when he must stop: a block he
     * can't break (the reinforced shell, defense blocks) or a 4th layer of solid blocks.
     */
    private boolean breakAhead(ServerLevel level) {
        Vec3 perp = new Vec3(-chargeDir.z, 0, chargeDir.x);
        List<BlockPos> solid = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (double ahead : new double[] {1.4, 2.1}) {
            for (int l = -1; l <= 1; l++) for (int h = 0; h < 3; h++) {
                Vec3 v = position().add(chargeDir.scale(ahead)).add(perp.scale(l)).add(0, h + 0.5, 0);
                BlockPos p = BlockPos.containing(v);
                if (!seen.add(p)) continue;
                BlockState s = level.getBlockState(p);
                if (s.isAir() || s.getCollisionShape(level, p).isEmpty()) continue;
                if (s.is(Blocks.REINFORCED_DEEPSLATE) || BlockHealth.INSTANCE.hp(s) < 0) return false;
                solid.add(p);
            }
        }
        if (solid.isEmpty()) return true;
        Set<Integer> layers = new HashSet<>(chargeLayers);
        for (BlockPos p : solid) layers.add((int) Math.floor(Vec3.atCenterOf(p).subtract(chargeStart).dot(chargeDir)));
        if (layers.size() > CHARGE_MAX_LAYERS) return false;
        chargeLayers.addAll(layers);
        for (BlockPos p : solid) level.destroyBlock(p, false, this);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.0f, 0.8f);
        return true;
    }

    private void hardStop(ServerLevel level) {
        triggerAnim("actions", "recover");
        setDeltaMovement(0, getDeltaMovement().y, 0);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2f, 0.4f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 0.6f);
        Vec3 c = position().add(chargeDir.scale(1.5)).add(0, 2, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 2, 0.5, 0.5, 0.5, 0);
        start(Action.STUN, "stunned");
    }

    // ---------------------------------------------------------------- leash

    /** He never leaves the tower: drops a target that stays outside it for 30 s. */
    private void tickLeash(LivingEntity target) {
        if (!arenaFromDen || target == null) { leashTicks = 0; return; }
        if (arena.inFootprint(target)) { leashTicks = 0; return; }
        if (++leashTicks > LEASH_TICKS) {
            setTarget(null);
            leashTicks = 0;
        }
    }

    BlockPos home() { return home; }

    boolean outsideTower(Vec3 p) {
        return arenaFromDen && !arena.inFootprint(p);
    }

    private boolean inFront(Vec3 pos, double minDot) {
        Vec3 look = Vec3.directionFromRotation(0, this.yBodyRot);
        Vec3 to = pos.subtract(position()).multiply(1, 0, 1).normalize();
        return look.dot(to) > minDot;
    }

    // ---------------------------------------------------------------- damage

    /**
     * Projectiles hitting the chest heart from the front do x1.5. Every hit is capped at 75 damage
     * (all hits from one attacker in the same tick share the cap, since TaCZ splits a bullet's
     * armor-piercing part into a second hit). Rage cuts what is left by 30%.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile) {
            Vec3 hit = impactPoint(direct);
            double h = hit.y - getY();
            if (h > 2.0 && h < 3.4 && inFront(hit, 0.35)) {
                amount *= WEAK_POINT_MULTIPLIER;
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CRIT, hit.x, hit.y, hit.z, 10, 0.2, 0.2, 0.2, 0.3);
                    sl.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.5f, 0.6f);
                }
            }
        }
        Entity attacker = source.getEntity() != null ? source.getEntity() : direct;
        int attackerId = attacker == null ? Integer.MIN_VALUE : attacker.getId();
        long now = level().getGameTime();
        if (now == capTick && attackerId == capAttacker) {
            amount = Math.min(amount, Math.max(0, HIT_CAP - capUsed));
            capUsed += amount;
        } else {
            capTick = now;
            capAttacker = attackerId;
            amount = Math.min(amount, HIT_CAP);
            capUsed = amount;
        }
        if (enraged) amount *= RAGE_DAMAGE_TAKEN;
        if (amount <= 0) return false;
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
        entityData.set(HELD, HELD_NONE);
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
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ---------------------------------------------------------------- save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (arenaFromDen && arena != null) tag.put("Arena", arena.save());
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        tag.putBoolean("Enraged", enraged);
        tag.putBoolean("Roared", roaredAtStart);
        tag.putInt("Dust", dustTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Arena", Tag.TAG_COMPOUND)) setArena(ArenaBounds.load(tag.getCompound("Arena")));
        NbtUtils.readBlockPos(tag, "Home").ifPresent(p -> home = p);
        roaredAtStart = tag.getBoolean("Roared");
        dustTicks = tag.getInt("Dust");
        if (tag.getBoolean("Enraged")) {
            enraged = true;
            entityData.set(ENRAGED, true);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(AlekseysHordes.id("gravewarden_enraged"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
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
        controllers.add(new AnimationController<>(this, "carry", 4, state -> {
            if (isDeadOrDying() || held() == HELD_NONE) return PlayState.STOP;
            return state.setAndContinue(CARRY);
        }));
        controllers.add(new AnimationController<>(this, "actions", 3, state -> PlayState.STOP)
                .triggerableAnim("slam", SLAM)
                .triggerableAnim("swipe", SWIPE)
                .triggerableAnim("roar", ROAR)
                .triggerableAnim("lift", LIFT)
                .triggerableAnim("throw", THROW)
                .triggerableAnim("charge_windup", CHARGE_WINDUP)
                .triggerableAnim("charge", CHARGE)
                .triggerableAnim("stunned", STUNNED)
                .triggerableAnim("recover", RECOVER)
                .triggerableAnim("death", DEATH));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // ---------------------------------------------------------------- goals

    /**
     * Chase: when he can see the target he walks at it and swings when in reach. When he loses
     * sight he goes to the last spot he saw it, then tracks it through the tower (gunfire and
     * footsteps), up and down the stairs.
     */
    static final class ChaseGoal extends Goal {
        private final GravewardenEntity gw;
        private Vec3 lastSeen;
        private int unseenTicks, repath, meleeTimer;

        ChaseGoal(GravewardenEntity gw) {
            this.gw = gw;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = gw.getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            repath = 0;
            unseenTicks = 0;
        }

        @Override
        public void stop() {
            gw.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (meleeTimer > 0) meleeTimer--;
            if (gw.isBusy() || gw.isFetching()) return;
            LivingEntity t = gw.getTarget();
            if (t == null) return;
            boolean sees = gw.canSee(t);
            if (sees) {
                lastSeen = t.position();
                unseenTicks = 0;
                gw.getLookControl().setLookAt(t, 30f, 30f);
                if (gw.isWithinMeleeAttackRange(t) && meleeTimer <= 0) {
                    meleeTimer = gw.meleeInterval();
                    gw.startMelee(t);
                    return;
                }
            } else {
                unseenTicks++;
            }
            if (--repath > 0) return;
            repath = 8 + gw.getRandom().nextInt(5);
            Vec3 goal;
            if (sees || lastSeen == null || unseenTicks > 100 || gw.position().distanceToSqr(lastSeen) < 4) goal = t.position();
            else goal = lastSeen;
            if (gw.outsideTower(goal)) {
                gw.getNavigation().stop();
                return;
            }
            gw.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0);
        }
    }

    /** With nobody to fight, he walks back to where he was placed. */
    static final class ReturnHomeGoal extends Goal {
        private final GravewardenEntity gw;

        ReturnHomeGoal(GravewardenEntity gw) {
            this.gw = gw;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            BlockPos h = gw.home();
            return gw.getTarget() == null && h != null && !gw.isBusy() && gw.blockPosition().distSqr(h) > 9;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !gw.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos h = gw.home();
            gw.getNavigation().moveTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5, 0.9);
        }
    }
}
