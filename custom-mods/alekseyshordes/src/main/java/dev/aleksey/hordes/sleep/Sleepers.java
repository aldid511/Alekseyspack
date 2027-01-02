package dev.aleksey.hordes.sleep;

import dev.aleksey.hordes.melee.GunNoise;
import dev.aleksey.hordes.melee.Melee;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.MobInfo;
import dev.aleksey.hordes.loot.LootDanger;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.WorldWalkers;
import dev.aleksey.hordes.swarm.Muffle;
import dev.aleksey.hordes.swarm.Senses;
import dev.aleksey.hordes.swarm.Swarm;
import dev.aleksey.hordes.swarm.SwarmMob;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Den sleepers: asleep (posed, no AI, unloaded with their chunk like any mob) -> waking (getting up)
 * -> alert (normal AI, hunting whoever made the noise).
 * <ul>
 * <li>Mobs tagged {@code den_asleep} (the den skyscraper template, /hordeden) fall asleep on first load in a
 *     pose that fits the spot: slumped against a wall, lying, hunched or standing.</li>
 * <li>Noise wakes them: gunfire (any TaCZ projectile, owner's position), explosions, arrows. Floors muffle
 *     sound (height counts 1.5x, and {@link Muffle} takes off for walls), deep (lying) sleepers only hear 60% as far.</li>
 * <li>Walking up to them wakes them (light sleepers 7 blocks, deep 4; sneaking halves it, sprinting 1.4x),
 *     and so does hurting them. A waking mob groans and wakes its cluster (4 blocks) a moment later.</li>
 * <li>Anything that clears NoAI by itself (the Gravewarden's rage scream, commands) counts as woken.</li>
 * <li>Culling (lag): an awake den mob more than 20 blocks from every player with 3+ walls/floors in between
 *     goes DORMANT (AI off, keeps its target, no pose). It resumes the moment a player is within 18 blocks or
 *     has fewer than 2 walls between them. Mobs past 64 blocks go dormant regardless.</li>
 * </ul>
 * State lives in the mob's persistent data, so it survives saves and chunk unloads.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Sleepers {
    public static final String KEY = "alekseyshordes_sleep";
    public static final String TAG_ASLEEP = "den_asleep", TAG_ALERT = "den_alert", TAG_SLEEPER = "den_sleeper";
    public static final String TAG_RIDER_ZOMBIE = "den_rider_zombie", TAG_RIDER_SKELETON = "den_rider_skeleton";
    public static final String TAG_ARMOR_IRON = "den_armor_iron", TAG_ARMOR_DIAMOND = "den_armor_diamond";

    /** Awake sub-states. HUNTING (= SleepPayload.AWAKE, 2) has seen a player and belongs to the swarm AI. */
    public static final int HUNTING = SleepPayload.AWAKE, DORMANT = 3, ROAMING = 4, SHUFFLING = 5;
    public static final String TAG_ROAMING = "den_roaming";
    private static final double CULL_DIST = 20, RESUME_DIST = 18, FAR_DIST = 64;
    private static final int CULL_WALLS = 3, RESUME_WALLS = 2;
    /** Hard cap on den mobs running AI at once; the farthest extra ones go dormant. */
    private static final int MAX_ACTIVE = 40;
    private static final int HUNT_TICKS = 300;
    /** Asleep -> waking takes 1-2 s (stirring), waking -> alert 2.5-3.5 s (getting up): about 5 s in all. */
    private static final int STIR_MIN = 20, STIR_RAND = 20;
    public static final double GUN_RADIUS = 48, EXPLOSION_RADIUS = 64, ARROW_RADIUS = 10;
    private static final double LIGHT_NEAR = 7, DEEP_NEAR = 4, CLUSTER = 4;
    /** Sneaking up from behind wakes a sleeper only this close, so a quiet kill is possible. */
    private static final double BEHIND_NEAR = 1.5;
    /** Roamers this close that can see a mob spot a player join the hunt. */
    private static final double SHOUT = 12;
    private static final ResourceLocation ALERT_RANGE = AlekseysHordes.id("den_alert_range");

    private static final class LevelState {
        final Map<Integer, Mob> asleep = new HashMap<>();
        final Map<Integer, Waking> waking = new HashMap<>();
        final List<Mob> needsPose = new ArrayList<>();
        final List<Mob> needsRider = new ArrayList<>();
        final List<PendingWake> pending = new ArrayList<>();
        final Map<UUID, Long> lastShot = new HashMap<>();
        /** Awake den mobs (alert or dormant), checked for culling. */
        final Map<Integer, Mob> awake = new HashMap<>();
        /** Dormant mobs woken by gunfire hunt the noise for a while before culling may stop them again. */
        final Map<Integer, Long> huntUntil = new HashMap<>();
    }

    private record Waking(Mob mob, long doneAt, Vec3 source, UUID sourcePlayer) {}

    private record PendingWake(Mob mob, long at, Vec3 source, UUID sourcePlayer, boolean spread) {}

    private static final Map<ServerLevel, LevelState> STATES = new java.util.WeakHashMap<>();

    private Sleepers() {}

    private static LevelState state(ServerLevel level) {
        return STATES.computeIfAbsent(level, l -> new LevelState());
    }

    // ---------------------------------------------------------------- data

    private static CompoundTag data(Mob m) {
        return m.getPersistentData().getCompound(KEY);
    }

    private static int stateOf(Mob m) {
        CompoundTag d = data(m);
        return d.contains("state") ? d.getInt("state") : -1;
    }

    private static SleepPose poseOf(Mob m) {
        return SleepPose.byId(data(m).getInt("pose"));
    }

    private static void write(Mob m, int state, SleepPose pose) {
        CompoundTag d = data(m).copy();   // keeps home and prev
        d.putInt("state", state);
        d.putInt("pose", pose.ordinal());
        m.getPersistentData().put(KEY, d);
    }

    static int state(Mob m) {
        return stateOf(m);
    }

    static void setState(Mob m, int state) {
        write(m, state, poseOf(m));
    }

    /** Where the mob slept: the middle of the area it guards until it spots a player. */
    public static BlockPos home(Mob m) {
        CompoundTag d = data(m);
        return d.contains("hx") ? new BlockPos(d.getInt("hx"), d.getInt("hy"), d.getInt("hz")) : m.blockPosition();
    }

    private static void setHome(Mob m, BlockPos p) {
        CompoundTag d = data(m).copy();
        d.putInt("hx", p.getX());
        d.putInt("hy", p.getY());
        d.putInt("hz", p.getZ());
        m.getPersistentData().put(KEY, d);
    }

    public static boolean isAsleep(Entity e) {
        return e instanceof Mob m && stateOf(m) == SleepPayload.ASLEEP;
    }

    /** True while this module controls the mob (asleep, getting up, or culled dormant): swarm/group AI should skip it. */
    public static boolean isInactive(Entity e) {
        if (!(e instanceof Mob m)) return false;
        int st = stateOf(m);
        return st == SleepPayload.ASLEEP || st == SleepPayload.WAKING || st == DORMANT || st == ROAMING || st == SHUFFLING;
    }

    // ---------------------------------------------------------------- lifecycle

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity e = event.getEntity();
        if (e instanceof Projectile p) {
            onProjectile(level, p);
            return;
        }
        if (!(e instanceof Mob m)) return;
        LevelState s = state(level);
        if (m.getTags().contains(TAG_RIDER_ZOMBIE) || m.getTags().contains(TAG_RIDER_SKELETON)) s.needsRider.add(m);
        int st = stateOf(m);
        if (st < 0 && m.getTags().contains(TAG_ASLEEP)) {
            // fresh from the template: pose is chosen on the next tick (no block reads while loading)
            m.setNoAi(true);
            m.setSilent(true);
            s.needsPose.add(m);
        } else if (st == SleepPayload.ASLEEP) {
            m.setNoAi(true);
            m.setSilent(true);
            s.asleep.put(m.getId(), m);
        } else if (st == SleepPayload.WAKING) {
            s.pending.add(new PendingWake(m, level.getGameTime() + 2, m.position(), null, false));
        } else if (st == DORMANT) {
            m.setNoAi(true);
            s.awake.put(m.getId(), m);
            DenRoamGoal.attach(m);
        } else if ((st == HUNTING || st == ROAMING || st == SHUFFLING) && m.getTags().contains(TAG_SLEEPER)) {
            s.awake.put(m.getId(), m);
            DenRoamGoal.attach(m);
        }
        if (m.getTags().contains(TAG_SLEEPER)) DenCombat.arm(m);
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob m)) return;
        LevelState s = STATES.get(level);
        if (s == null) return;
        s.asleep.remove(m.getId());
        s.waking.remove(m.getId());
        s.awake.remove(m.getId());
        s.huntUntil.remove(m.getId());
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof Mob m) || !(event.getEntity() instanceof ServerPlayer player)) return;
        int st = stateOf(m);
        if (st == SleepPayload.ASLEEP || st == SleepPayload.WAKING) {
            PacketDistributor.sendToPlayer(player, new SleepPayload(m.getId(), st, poseOf(m).ordinal(), poseOf(m).wakeTicks));
        }
    }

    private static void sync(Mob m, int state, SleepPose pose) {
        PacketDistributor.sendToPlayersTrackingEntity(m, new SleepPayload(m.getId(), state, pose.ordinal(), pose.wakeTicks));
    }

    // ---------------------------------------------------------------- falling asleep

    /** Puts a mob to sleep now, in a pose picked from its surroundings. */
    public static void sleep(ServerLevel level, Mob m) {
        SleepPose pose = pickPose(level, m);
        m.setNoAi(true);
        m.setSilent(true);
        m.setTarget(null);
        m.getNavigation().stop();
        m.removeTag(TAG_ALERT);
        m.removeTag(TAG_ROAMING);
        m.addTag(TAG_ASLEEP);
        write(m, SleepPayload.ASLEEP, pose);
        setHome(m, m.blockPosition());
        LevelState s = state(level);
        s.asleep.put(m.getId(), m);
        s.waking.remove(m.getId());
        s.awake.remove(m.getId());
        sync(m, SleepPayload.ASLEEP, pose);
    }

    /** Lets a sleeping mob sleep somewhere else. */
    public static void move(Mob m, BlockPos to, float yaw) {
        m.moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        if (data(m).contains("hx")) setHome(m, to);
    }

    private static SleepPose pickPose(ServerLevel level, Mob m) {
        RandomSource r = m.getRandom();
        if (m instanceof AbstractHorse || m.isPassenger() || m.isVehicle()) return SleepPose.STANDING;
        if (m instanceof Spider) return r.nextInt(3) == 0 ? SleepPose.LYING_BACK : SleepPose.STANDING;
        if (m instanceof Creeper) return r.nextBoolean() ? SleepPose.HUNCHED : SleepPose.STANDING;
        if (m instanceof BlightedZombie) return r.nextBoolean() ? SleepPose.HUNCHED : SleepPose.STANDING; // on their feet, head down
        BlockPos at = m.blockPosition();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos w = at.relative(d);
            if (level.getBlockState(w).isCollisionShapeFullBlock(level, w)
                    && level.getBlockState(w.above()).isCollisionShapeFullBlock(level, w.above()) && r.nextInt(5) < 3) {
                face(m, d.getOpposite().toYRot());   // back to the wall
                return SleepPose.SLUMPED_WALL;
            }
        }
        int roll = r.nextInt(100);
        if (roll < 20) return SleepPose.LYING_BACK;
        if (roll < 38) return SleepPose.LYING_FACE;
        if (roll < 52) return SleepPose.LYING_SIDE;
        if (roll < 76) return SleepPose.HUNCHED;
        return SleepPose.STANDING;
    }

    private static void face(Mob m, float yaw) {
        m.setYRot(yaw);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.yBodyRotO = yaw;
        m.yRotO = yaw;
    }

    // ---------------------------------------------------------------- waking

    /** Noise at a point: wakes every sleeper that hears it (with a short, distance-based delay). */
    public static void noise(ServerLevel level, Vec3 at, double radius, Entity source) {
        noise(level, at, radius, source, 1);
    }

    private static boolean hears(ServerLevel level, Mob m, Vec3 at, double eff, double reach, double walls) {
        double spare = reach - eff;
        return spare >= 0 && walls * Muffle.cost(level, at.add(0, 1.5, 0), m.getEyePosition(), spare / walls) <= spare;
    }

    private static void noise(ServerLevel level, Vec3 at, double radius, Entity source, double walls) {
        LevelState s = STATES.get(level);
        if (s == null || s.asleep.isEmpty() && s.awake.isEmpty()) return;
        long now = level.getGameTime();
        if (Senses.down(source)) return;
        UUID who = source instanceof Player p ? p.getUUID() : null;
        for (Mob m : s.asleep.values()) {
            double eff = hearing(m, at);
            double reach = poseOf(m).deep ? radius * 0.6 : radius;
            if (hears(level, m, at, eff, reach, walls)) schedule(s, m, now + STIR_MIN + (long) (eff / 8) + m.getRandom().nextInt(STIR_RAND), at, who, false);
        }
        // dormant (culled) mobs hear it too: they come back and hunt the noise for a while
        Player shooter = who != null ? level.getPlayerByUUID(who) : null;
        for (Mob m : s.awake.values()) {
            if (stateOf(m) != DORMANT || !hears(level, m, at, hearing(m, at), radius, walls)) continue;
            resume(m);
            s.huntUntil.put(m.getId(), now + HUNT_TICKS);
            if (stateOf(m) != HUNTING) continue;   // roamers stay put and listen; they still have to see you
            if (shooter != null && !shooter.isCreative() && !shooter.isSpectator()) Swarm.suspect(m, BlockPos.containing(at));
            else m.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
        }
    }

    private static double hearing(Mob m, Vec3 at) {
        double dx = m.getX() - at.x, dz = m.getZ() - at.z;
        return Math.sqrt(dx * dx + dz * dz) + Math.abs(m.getY() - at.y) * 1.5;
    }

    private static void schedule(LevelState s, Mob m, long at, Vec3 source, UUID who, boolean fromCluster) {
        for (PendingWake p : s.pending) if (p.mob == m) return;
        s.pending.add(new PendingWake(m, at, source, who, !fromCluster));
    }

    /** Wake one sleeper now (getting up, then alert). */
    public static void wake(ServerLevel level, Mob m, Vec3 source, UUID who) {
        wake(level, m, source, who, true);
    }

    /** @param spread whether this mob's groan wakes its cluster (only first-hand wakes spread: no chain reactions). */
    private static void wake(ServerLevel level, Mob m, Vec3 source, UUID who, boolean spread) {
        LevelState s = state(level);
        if (s.asleep.remove(m.getId()) == null && stateOf(m) != SleepPayload.WAKING) return;
        SleepPose pose = poseOf(m);
        toughen(level, m);
        write(m, SleepPayload.WAKING, pose);
        m.setSilent(false);
        float yaw = (float) (Mth.atan2(source.z - m.getZ(), source.x - m.getX()) * Mth.RAD_TO_DEG) - 90f;
        if (!pose.lying()) face(m, yaw);
        level.playSound(null, m.getX(), m.getY(), m.getZ(), net.minecraft.sounds.SoundEvents.ZOMBIE_AMBIENT,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.7f + m.getRandom().nextFloat() * 0.2f);
        s.waking.put(m.getId(), new Waking(m, level.getGameTime() + pose.wakeTicks, source, who));
        sync(m, SleepPayload.WAKING, pose);
        // the groan wakes the rest of the cluster a moment later (one hop only)
        if (!spread) return;
        long now = level.getGameTime();
        for (Mob o : s.asleep.values()) {
            if (o.distanceToSqr(m) <= CLUSTER * CLUSTER) schedule(s, o, now + 10 + o.getRandom().nextInt(20), source, who, true);
        }
    }

    /**
     * Sleepers of towns, cities and landmarks get this week's tier when they wake, not when the land is made, so an old
     * ruin is as hard as a new one. At military places (loot danger 3) it is one tier ahead, like the loot. Den towers
     * have fixed tiers by floor.
     */
    private static void toughen(ServerLevel level, Mob m) {
        if (!(m instanceof BlightedZombie z) || z.worldTier() > 0 || !m.getTags().contains(DenCombat.RUIN)) return;
        int tier = Math.min(5, WorldWalkers.pickTier(level, m.getRandom()) + (LootDanger.at(level, m.blockPosition()) >= LootDanger.MAX ? 1 : 0));
        if (tier > 0) z.setWorldTier(tier, Math.max(0, tier - MobInfo.of(z.kind()).tier()));
    }

    /** Up and about, but has not seen anyone: wanders its area, lurks at corners (DenRoamGoal). */
    private static void alert(ServerLevel level, Mob m, Vec3 source, UUID who) {
        SleepPose pose = poseOf(m);
        write(m, ROAMING, pose);
        m.setNoAi(false);
        m.setSilent(false);
        m.setTarget(null);
        m.removeTag(TAG_ASLEEP);
        m.addTag(TAG_ROAMING);
        DenRoamGoal.attach(m);
        // in a town or ruin it goes and looks at what woke it; den mobs stay on their floor
        if (m.getTags().contains(DenCombat.RUIN)) DenRoamGoal.lookAt(m, BlockPos.containing(source));
        state(level).awake.put(m.getId(), m);
        sync(m, SleepPayload.AWAKE, pose);
    }

    /** It has seen the player: full speed, hunting from now on (the swarm AI takes over). */
    static void spot(ServerLevel level, Mob m, Player p) {
        int st = stateOf(m);
        if (st != ROAMING && st != SHUFFLING || Senses.down(p)) return;
        hunt(level, m, p.blockPosition());
        ((SwarmMob) m).ah$setSaw(level.getGameTime());
        m.setTarget(p);
        level.playSound(null, m.getX(), m.getY(), m.getZ(), net.minecraft.sounds.SoundEvents.ZOMBIE_AMBIENT,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.4f, 1.1f);
        // the ones that can see it see where it is going, and come along
        for (Mob o : state(level).awake.values()) {
            int other = stateOf(o);
            if (o != m && (other == ROAMING || other == SHUFFLING) && o.distanceToSqr(m) <= SHOUT * SHOUT && Senses.clear(o, m)) {
                hunt(level, o, p.blockPosition());
            }
        }
    }

    /** From roaming to hunting, with that as the last known place of the player. */
    private static void hunt(ServerLevel level, Mob m, BlockPos where) {
        write(m, HUNTING, poseOf(m));
        m.removeTag(TAG_ROAMING);
        m.addTag(TAG_ALERT);
        var follow = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null && !follow.hasModifier(ALERT_RANGE)) {
            follow.addPermanentModifier(new AttributeModifier(ALERT_RANGE, 16, AttributeModifier.Operation.ADD_VALUE));
        }
        ((SwarmMob) m).ah$setSeen(level.getGameTime(), where);
        m.getNavigation().stop();
    }

    /** Called by the swarm AI when a hunting den mob goes unseen long enough to give up: lurk around this floor. */
    public static void lostTrack(Mob m) {
        if (stateOf(m) != HUNTING || !m.getTags().contains(TAG_SLEEPER)) return;
        write(m, ROAMING, poseOf(m));
        m.removeTag(TAG_ALERT);
        m.addTag(TAG_ROAMING);
        // back to its own spot (pacing: the floor you fought on empties out and you can rest), not where it lost you
        if (!data(m).contains("hx")) setHome(m, m.blockPosition());
        m.setTarget(null);
        BlockPos h = home(m);
        m.getNavigation().moveTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5, 0.6);
        DenRoamGoal.attach(m);
    }

    // ---------------------------------------------------------------- triggers

    private static void onProjectile(ServerLevel level, Projectile p) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(p.getType());
        Entity owner = p.getOwner();
        double radius;
        if ("tacz".equals(id.getNamespace())) radius = GUN_RADIUS;
        else if (p instanceof AbstractArrow && owner instanceof Player) radius = ARROW_RADIUS;
        else return;
        LevelState s = STATES.get(level);
        if (s == null || s.asleep.isEmpty()) return;
        // one noise per shooter every 6 ticks is plenty (automatic fire, shotgun pellets)
        UUID key = owner != null ? owner.getUUID() : p.getUUID();
        long now = level.getGameTime();
        Long last = s.lastShot.get(key);
        if (last != null && now - last < 6) return;
        s.lastShot.put(key, now);
        if (radius == GUN_RADIUS && GunNoise.silenced(owner)) radius *= GunNoise.SILENCED;
        noise(level, owner != null ? owner.position() : p.position(), radius, owner);
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            noise(level, event.getExplosion().center(), EXPLOSION_RADIUS, event.getExplosion().getIndirectSourceEntity(), 0.5);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Mob m) || !(m.level() instanceof ServerLevel level)) return;
        if (Melee.silentKill(m)) return; // dead before it can make a sound
        int st = stateOf(m);
        Entity src = event.getSource().getEntity();
        if (st == DORMANT) {
            resume(m);
            st = stateOf(m);
        }
        if ((st == ROAMING || st == SHUFFLING) && src instanceof Player pl && !pl.isCreative() && !pl.isSpectator()) {
            spot(level, m, pl);
            return;
        }
        if (st != SleepPayload.ASLEEP) return;
        wake(level, m, src != null ? src.position() : m.position(), src instanceof Player pl ? pl.getUUID() : null);
    }

    // ---------------------------------------------------------------- tick

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        LevelState s = STATES.get(level);
        if (s == null) return;
        long now = level.getGameTime();

        if (!s.needsPose.isEmpty()) {
            List<Mob> list = new ArrayList<>(s.needsPose);
            s.needsPose.clear();
            for (Mob m : list) {
                if (!m.isAlive()) continue;
                if (ZoneSleepers.surplus(level, m)) m.discard();
                else sleep(level, m);
            }
        }
        if (!s.needsRider.isEmpty()) {
            List<Mob> list = new ArrayList<>(s.needsRider);
            s.needsRider.clear();
            for (Mob m : list) if (m.isAlive()) mountRider(level, m);
        }
        if (!s.pending.isEmpty()) {
            List<PendingWake> due = new ArrayList<>();
            for (Iterator<PendingWake> it = s.pending.iterator(); it.hasNext(); ) {
                PendingWake p = it.next();
                if (p.at <= now) { due.add(p); it.remove(); }
            }
            for (PendingWake p : due) if (p.mob.isAlive()) wake(level, p.mob, p.source, p.sourcePlayer, p.spread);
        }
        if (!s.waking.isEmpty()) {
            List<Waking> done = new ArrayList<>();
            for (Waking w : s.waking.values()) if (w.doneAt <= now) done.add(w);
            for (Waking w : done) {
                s.waking.remove(w.mob.getId());
                if (w.mob.isAlive()) alert(level, w.mob, w.source, w.sourcePlayer);
            }
        }
        if (now % 10 == 0 && !s.awake.isEmpty()) cull(level, s, now);
        if (s.asleep.isEmpty()) return;

        if (now % 5 == 0) {
            for (ServerPlayer p : Senses.players(level)) {
                if (p.isSpectator() || Senses.down(p)) continue;
                double scale = p.isShiftKeyDown() ? 0.5 : p.isSprinting() ? 1.4 : 1.0;
                for (Mob m : s.asleep.values()) {
                    double near = (poseOf(m).deep ? DEEP_NEAR : LIGHT_NEAR) * scale;
                    if (p.isShiftKeyDown() && behind(m, p)) near = Math.min(near, BEHIND_NEAR);
                    if (m.distanceToSqr(p) <= near * near) schedule(s, m, now + 10 + m.getRandom().nextInt(10), p.position(), p.getUUID(), false);
                }
            }
        }
        if (now % 20 == 0) {
            // woken by something else (rage scream, /data, datapack): treat as awake
            List<Mob> external = new ArrayList<>();
            for (Mob m : s.asleep.values()) if (!m.isAlive() || !m.isNoAi()) external.add(m);
            for (Mob m : external) {
                s.asleep.remove(m.getId());
                if (m.isAlive()) {
                    toughen(level, m);
                    write(m, SleepPayload.AWAKE, poseOf(m));
                    m.setSilent(false);
                    m.removeTag(TAG_ASLEEP);
                    s.awake.put(m.getId(), m);
                    sync(m, SleepPayload.AWAKE, poseOf(m));
                }
            }
        }
        if (now % 50 == 0) {
            // the odd groan in the dark: tells the player a room is not empty
            for (ServerPlayer p : level.players()) {
                Mob pick = null;
                int seen = 0;
                for (Mob m : s.asleep.values()) {
                    if (m.distanceToSqr(p) < 16 * 16 && level.random.nextInt(++seen) == 0) pick = m;
                }
                if (pick != null && level.random.nextInt(3) == 0) {
                    level.playSound(null, pick.getX(), pick.getY(), pick.getZ(), net.minecraft.sounds.SoundEvents.ZOMBIE_AMBIENT,
                            net.minecraft.sounds.SoundSource.HOSTILE, 0.35f, 0.5f);
                }
            }
        }
    }

    // ---------------------------------------------------------------- culling

    /** Half the awake mobs per pass (alternating by id), so each is checked every 20 ticks. */
    private static void cull(ServerLevel level, LevelState s, long now) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator()) players.add(p);
        // the Gravewarden's rage scream (and commands) tag den mobs den_alert: roamers become hunters
        for (Mob m : s.awake.values()) {
            int st = stateOf(m);
            if ((st == ROAMING || st == SHUFFLING) && m.getTags().contains(TAG_ALERT)) {
                write(m, HUNTING, poseOf(m));
                m.removeTag(TAG_ROAMING);
                ServerPlayer near = null;
                double best = Double.MAX_VALUE;
                for (ServerPlayer p : players) {
                    if (!p.isCreative() && !Senses.down(p)) {
                        double d = p.distanceToSqr(m);
                        if (d < best) { best = d; near = p; }
                    }
                }
                if (near != null) ((SwarmMob) m).ah$setSeen(now, near.blockPosition());
            }
        }
        List<Mob> gone = new ArrayList<>();
        int parity = (int) ((now / 10) & 1);
        for (Mob m : s.awake.values()) {
            if (!m.isAlive()) { gone.add(m); continue; }
            if ((m.getId() & 1) != parity) continue;
            boolean dormant = stateOf(m) == DORMANT;
            double best = Double.MAX_VALUE;
            ServerPlayer nearest = null;
            for (ServerPlayer p : players) {
                double d = p.distanceToSqr(m);
                if (d < best) { best = d; nearest = p; }
            }
            double dist = nearest == null ? Double.MAX_VALUE : Math.sqrt(best);
            Long hunt = s.huntUntil.get(m.getId());
            if (hunt != null && hunt > now) continue;
            if (hunt != null) s.huntUntil.remove(m.getId());
            if (dormant) {
                if (dist <= RESUME_DIST || dist <= FAR_DIST && walls(level, nearest.getEyePosition(), m.getEyePosition(), RESUME_WALLS) < RESUME_WALLS) {
                    resume(m);
                }
            } else if (dist > FAR_DIST || dist > CULL_DIST && !(stateOf(m) == HUNTING && Swarm.isHunting(m)) && walls(level, nearest.getEyePosition(), m.getEyePosition(), CULL_WALLS) >= CULL_WALLS) {
                dormant(m);
            }
        }
        for (Mob m : gone) s.awake.remove(m.getId());
        // hard cap: keep only the MAX_ACTIVE den mobs nearest a player running
        List<Mob> active = new ArrayList<>();
        for (Mob m : s.awake.values()) if (stateOf(m) != DORMANT) active.add(m);
        if (active.size() <= MAX_ACTIVE || players.isEmpty()) return;
        active.sort(java.util.Comparator.comparingDouble(m -> nearestSqr(players, m)));
        for (int i = MAX_ACTIVE; i < active.size(); i++) {
            Mob m = active.get(i);
            dormant(m);
            s.huntUntil.remove(m.getId());
        }
    }

    public static boolean behind(Mob m, Player p) {
        float yaw = m.yBodyRot * Mth.DEG_TO_RAD;
        return -Mth.sin(yaw) * (p.getX() - m.getX()) + Mth.cos(yaw) * (p.getZ() - m.getZ()) < 0;
    }

    private static double nearestSqr(List<ServerPlayer> players, Mob m) {
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : players) best = Math.min(best, p.distanceToSqr(m));
        return best;
    }

    private static void dormant(Mob m) {
        int st = stateOf(m);
        if (st == DORMANT) return;
        CompoundTag d = data(m).copy();
        d.putInt("prev", st);
        m.getPersistentData().put(KEY, d);
        write(m, DORMANT, poseOf(m));
        m.setNoAi(true);
        m.getNavigation().stop();
    }

    /** Back from dormant to what it was doing (roaming, shuffling or hunting). */
    private static void resume(Mob m) {
        CompoundTag d = data(m);
        int prev = d.contains("prev") ? d.getInt("prev") : HUNTING;
        write(m, prev == DORMANT ? HUNTING : prev, poseOf(m));
        m.setNoAi(false);
    }

    /** Solid stretches (walls, floors) crossed by the line between two points, counted up to {@code cap}. */
    static int walls(ServerLevel level, Vec3 from, Vec3 to, int cap) {
        int[] count = {0};
        boolean[] inWall = {false};
        net.minecraft.world.level.BlockGetter.traverseBlocks(from, to, level, (lvl, pos) -> {
            boolean solid = lvl.getBlockState(pos).canOcclude();
            if (solid && !inWall[0]) count[0]++;
            inWall[0] = solid;
            return count[0] >= cap ? Boolean.TRUE : null;
        }, lvl -> Boolean.FALSE);
        return count[0];
    }

    // ---------------------------------------------------------------- riders

    /** Templates cannot store passengers, so mounts carry a tag and get their rider here. */
    private static void mountRider(ServerLevel level, Mob mount) {
        boolean skeleton = mount.getTags().contains(TAG_RIDER_SKELETON);
        mount.removeTag(TAG_RIDER_ZOMBIE);
        mount.removeTag(TAG_RIDER_SKELETON);
        if (mount.isVehicle()) return;
        EntityType<? extends Mob> type = skeleton ? EntityType.SKELETON : EntityType.ZOMBIE;
        Mob rider = type.create(level);
        if (rider == null) return;
        rider.moveTo(mount.getX(), mount.getY(), mount.getZ(), mount.getYRot(), 0);
        rider.finalizeSpawn(level, level.getCurrentDifficultyAt(mount.blockPosition()), MobSpawnType.STRUCTURE, null);
        rider.setPersistenceRequired();
        String mat = mount.getTags().contains(TAG_ARMOR_DIAMOND) ? "diamond" : mount.getTags().contains(TAG_ARMOR_IRON) ? "iron" : null;
        if (mat != null) {
            boolean d = mat.equals("diamond");
            rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(d ? Items.DIAMOND_HELMET : Items.IRON_HELMET));
            rider.setItemSlot(EquipmentSlot.CHEST, new ItemStack(d ? Items.DIAMOND_CHESTPLATE : Items.IRON_CHESTPLATE));
            rider.setItemSlot(EquipmentSlot.LEGS, new ItemStack(d ? Items.DIAMOND_LEGGINGS : Items.IRON_LEGGINGS));
            rider.setItemSlot(EquipmentSlot.FEET, new ItemStack(d ? Items.DIAMOND_BOOTS : Items.IRON_BOOTS));
        } else if (rider.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET)); // no sunburn on open floors
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) rider.setDropChance(slot, 0f);
        for (String t : mount.getTags()) if (t.startsWith("den_") && !t.startsWith("den_armor")) rider.addTag(t);
        if (stateOf(mount) == SleepPayload.ASLEEP || mount.getTags().contains(TAG_ASLEEP)) {
            rider.addTag(TAG_ASLEEP);
            rider.setNoAi(true);
            rider.setSilent(true);
        }
        level.addFreshEntity(rider);
        rider.startRiding(mount, true);
    }

    // ---------------------------------------------------------------- commands + network

    /** All den sleepers in loaded chunks of this level go back to sleep (debug / rerun a test). */
    public static int sleepAll(ServerLevel level) {
        int n = 0;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Mob m && m.isAlive() && m.getTags().contains(TAG_SLEEPER)) {
                sleep(level, m);
                n++;
            }
        }
        return n;
    }

    public static int wakeAll(ServerLevel level, Vec3 at, double radius) {
        LevelState s = STATES.get(level);
        if (s == null) return 0;
        List<Mob> list = new ArrayList<>();
        for (Mob m : s.asleep.values()) if (m.position().distanceTo(at) <= radius) list.add(m);
        for (Mob m : list) wake(level, m, at, null);
        return list.size();
    }

    public static int countAsleep(ServerLevel level) {
        LevelState s = STATES.get(level);
        return s == null ? 0 : s.asleep.size();
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional().playToClient(SleepPayload.TYPE, SleepPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> ClientHook.handle(payload)));
        }
    }

    /** Indirection so the server never loads the client renderer class. */
    static final class ClientHook {
        static void handle(SleepPayload p) {
            dev.aleksey.hordes.client.SleepRender.update(p);
        }
    }
}
