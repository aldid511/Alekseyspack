package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.caves.CaveScaling;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.hotzone.HotZones;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Zombies above ground in the overworld, by day and by night: single walkers up to a cap that grows over the weeks,
 * and herds that pass by. Numbers are in {@link WorldPlan}. They appear out of sight on natural ground (tag
 * walker_ground, so never on a roof or floor somebody built) and never where block light is 5 or more. In villages,
 * towns and cities there are more of them the closer to downtown ({@link Districts}), and they also walk the streets. A player who
 * clears an area gets peace: each day and each night brings only a limited number of new walkers. Horde nights have
 * their own mobs, so nothing spawns here then.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class WorldSpawner {
    /** Old name kept, so walkers saved by earlier versions are still cleaned up. */
    public static final String TAG = "day_walker";
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, AlekseysHordes.id("walker_ground"));
    /** Paving of our own streets: counts only on a street piece of a town or city, with solid ground under it. */
    private static final TagKey<Block> STREET = TagKey.create(Registries.BLOCK, AlekseysHordes.id("street_ground"));
    private static final int PERIOD = 200, NEAR = 96, GONE = 112, MAX_AGE = 12000;
    /** A street pack in a town has PACK_MIN to PACK_MIN + PACK_SPREAD - 1 zombies. */
    private static final int PACK_MIN = 3, PACK_SPREAD = 4;

    /** Blighted kinds by the tier they come with, for worldBlighted in the config (none by default), and for the hot zones. */
    private static final List<List<Supplier<EntityType<BlightedZombie>>>> BLIGHTED = List.of(
            List.of(ModEntities.BLIGHTED_WALKER),
            List.of(ModEntities.BLIGHTED_WALKER, ModEntities.BLIGHTED_RUNNER),
            List.of(ModEntities.BLIGHTED_RUNNER, ModEntities.BLIGHTED_ARMORED, ModEntities.BLIGHTED_SPITTER),
            List.of(ModEntities.BLIGHTED_ARMORED, ModEntities.BLIGHTED_SPITTER, ModEntities.BLIGHTED_SCREAMER, ModEntities.BLIGHTED_BRUTE),
            List.of(ModEntities.BLIGHTED_ARMORED, ModEntities.BLIGHTED_SCREAMER, ModEntities.BLIGHTED_BRUTE, ModEntities.BLIGHTED_STEED),
            List.of(ModEntities.BLIGHTED_SCREAMER, ModEntities.BLIGHTED_BRUTE, ModEntities.BLIGHTED_STEED, ModEntities.BLIGHTED_CAPTAIN));

    /** New walkers a player has had in the current day or night. */
    private record Used(long phase, int count) {}
    private static final Map<UUID, Used> USED = new HashMap<>();

    private WorldSpawner() {}

    /** Today's numbers, for the spawner and /horde walkers. */
    public record Today(int week, double progress, boolean night, int cap, int herdMinutes, int herdSize) {}

    public static Today today(ServerLevel level) {
        HordeState st = HordeState.get(level.getServer());
        double progress = WorldPlan.progress(daysToNight(level, st));
        boolean night = !level.isDay();
        int cap = (int) Math.round(WorldPlan.cap(st.week, progress, night) * WorldConfig.WALKER_COUNT.get());
        return new Today(st.week, progress, night, cap, WorldPlan.herdMinutes(st.week, progress), WorldPlan.herdSize(st.week));
    }

    /** How many walkers may be around somebody there. */
    public static int capAt(ServerLevel level, Today now, Districts.Kind kind) {
        return WorldPlan.crowd(now.cap(), (int) Math.round(100 + (kind.percent - 100) * WorldConfig.TOWN_CROWD.get()));
    }

    /** Days until this week ends: with its horde night, or just with its seventh day in the quiet weeks before the first one. */
    public static long daysToNight(ServerLevel level, HordeState st) {
        long days = Math.max(0, st.nightDay - level.getDayTime() / 24000L);
        return NightPlan.isQuiet(st.week) ? days % HordeState.DAYS_PER_WEEK : days;
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getGameTime() % PERIOD != 0) return;
        cleanUp(level);
        if (!WorldConfig.REPLACE_NATURAL.get() || HordeState.get(level.getServer()).night) return;
        Today now = today(level);
        if (now.cap() <= 0) return;
        RandomSource rnd = level.getRandom();
        long phase = level.getDayTime() / 12000L;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || CaveScaling.blocksBelowSurface(level, p.blockPosition()) >= CaveScaling.MIN_BELOW) continue; // caves have their own spawner
            if (HotZones.ownsSpawns(level, p.blockPosition())) continue;
            Districts.Kind kind = Districts.around(level, p.blockPosition());
            boolean town = kind != Districts.Kind.WILD;
            int cap = capAt(level, now, kind);
            int near = level.getEntitiesOfClass(BlightedZombie.class, new AABB(p.blockPosition()).inflate(NEAR), z -> z.getTags().contains(TAG)).size();
            Used used = USED.get(p.getUUID());
            int had = used != null && used.phase() == phase ? used.count() : 0;
            int want = Math.min(Math.min(1 + cap / (town ? 6 : 12), cap - near), WorldPlan.budget(cap) - had);
            // in town they stand in the streets in packs: wait for room for one, then put them all down together
            int room = Math.min(cap - near, WorldPlan.budget(cap) - had);
            if (town) {
                BlockPos at = room >= PACK_MIN ? street(level, p) : null;
                if (at != null) had += herd(level, at, Math.min(room, PACK_MIN + rnd.nextInt(PACK_SPREAD)), null);
                if (at != null || room < PACK_MIN) want = 0; // no street found: single ones, as in the open
            }
            for (int i = 0; i < want; i++) {
                BlockPos at = null;
                if (at == null) at = ground(level, p, now.night() ? 32 : 44, 72);
                if (at != null && spawn(level, at, rnd) != null) had++;
            }
            USED.put(p.getUUID(), new Used(phase, had));
            if (now.herdMinutes() > 0 && near <= cap && rnd.nextInt(Math.max(1, now.herdMinutes() * 1200 / PERIOD)) == 0) passingHerd(level, p, now.herdSize());
        }
    }

    private static void cleanUp(ServerLevel level) {
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), e -> e.getTags().contains(TAG))) {
            if (z.getTarget() != null) continue;
            boolean near = level.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(z) < GONE * GONE);
            if (!near || z.tickCount > MAX_AGE && !dev.aleksey.hordes.swarm.Swarm.isHunting(z)) z.discard();
            else z.setNoActionTime(0); // vanilla would remove idle mobs more than 32 blocks away after half a minute
        }
    }

    /** A herd on its way past the player: it heads for a spot beyond them, 20 to 35 blocks to one side. */
    private static void passingHerd(ServerLevel level, ServerPlayer p, int size) {
        BlockPos from = ground(level, p, 60, 76);
        if (from == null) return;
        double dx = p.getX() - from.getX(), dz = p.getZ() - from.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        double side = (20 + level.getRandom().nextInt(16)) * (level.getRandom().nextBoolean() ? 1 : -1);
        int x = (int) (p.getX() + dx * 0.8 - dz / len * side), z = (int) (p.getZ() + dz * 0.8 + dx / len * side);
        herd(level, from, size, surface(level, x, z, p.getBlockY()));
    }

    /** Long shooting brings a herd straight to the noise. False if there is none (underground, horde night, no room). */
    static boolean gunfireHerd(ServerLevel level, ServerPlayer p) {
        if (level.dimension() != Level.OVERWORLD || !WorldConfig.REPLACE_NATURAL.get() || HordeState.get(level.getServer()).night
                || HotZones.ownsSpawns(level, p.blockPosition()) || CaveScaling.blocksBelowSurface(level, p.blockPosition()) >= CaveScaling.MIN_BELOW) return false;
        BlockPos from = ground(level, p, 56, 76);
        if (from == null || herd(level, from, today(level).herdSize(), p.blockPosition()) == 0) return false;
        p.displayClientMessage(Component.translatable("message.alekseyshordes.gunfire_herd"), true);
        return true;
    }

    /** Spawns up to size mobs around a spot and sends them on their way. Returns how many found room. */
    public static int herd(ServerLevel level, BlockPos from, int size, @Nullable BlockPos to) {
        RandomSource rnd = level.getRandom();
        int n = 0;
        for (int i = 0; i < size * 3 && n < size; i++) {
            BlockPos at = near(level, from, rnd);
            if (at == null) continue;
            BlightedZombie mob = spawn(level, at, rnd);
            if (mob == null) continue;
            if (to != null) Lure.send(level, mob, to.offset(rnd.nextInt(9) - 4, 0, rnd.nextInt(9) - 4), 3600);
            n++;
        }
        return n;
    }

    /** Room for one of a pack gathered around a spot, or null. */
    @Nullable
    public static BlockPos near(ServerLevel level, BlockPos from, RandomSource rnd) {
        BlockPos at = surface(level, from.getX() + rnd.nextInt(11) - 5, from.getZ() + rnd.nextInt(11) - 5, from.getY());
        return fits(level, at) ? at : null;
    }

    /** A dark spot on natural ground at that distance from the player, and not close to any other player. */
    @Nullable
    private static BlockPos ground(ServerLevel level, ServerPlayer p, int min, int max) {
        RandomSource rnd = level.getRandom();
        for (int i = 0; i < 8; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2, d = min + rnd.nextInt(max - min + 1);
            BlockPos at = surface(level, (int) (p.getX() + Math.cos(ang) * d), (int) (p.getZ() + Math.sin(ang) * d), Integer.MIN_VALUE);
            if (!fits(level, at)) continue;
            if (level.players().stream().anyMatch(o -> !o.isSpectator() && o.blockPosition().distSqr(at) < min * min)) continue;
            return at;
        }
        return null;
    }

    /** A dark spot in the streets and yards of the district, out of everybody's sight (around a corner, behind a house). */
    @Nullable
    private static BlockPos street(ServerLevel level, ServerPlayer p) {
        return hidden(level, p, (x, z) -> Districts.at(level, Mth.floor(x), Mth.floor(z)).kind() != Districts.Kind.WILD);
    }

    /** A piece of the land. */
    public interface Area { boolean has(double x, double z); }

    /** A dark spot on a street or natural ground in this area, 28 to 72 blocks from the player and out of everybody's sight. */
    @Nullable
    public static BlockPos hidden(ServerLevel level, ServerPlayer p, Area area) {
        RandomSource rnd = level.getRandom();
        for (int i = 0; i < 16; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2, d = 28 + rnd.nextInt(45);
            int x = Mth.floor(p.getX() + Math.cos(ang) * d), z = Mth.floor(p.getZ() + Math.sin(ang) * d);
            BlockPos at = surface(level, x, z, Integer.MIN_VALUE);
            if (!fits(level, at) || !area.has(x, z)) continue;
            if (level.players().stream().anyMatch(o -> !o.isSpectator() && (o.blockPosition().distSqr(at) < 28 * 28 || sees(level, o, at)))) continue;
            return at;
        }
        return null;
    }

    public static boolean sees(ServerLevel level, ServerPlayer p, BlockPos at) {
        if (p.blockPosition().distSqr(at) > 96 * 96) return false;
        Vec3 head = new Vec3(at.getX() + 0.5, at.getY() + 1.7, at.getZ() + 0.5);
        return level.clip(new ClipContext(p.getEyePosition(), head, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    /** Top of the ground there, or the fallback height where the chunk is not loaded. */
    private static BlockPos surface(ServerLevel level, int x, int z, int fallback) {
        boolean loaded = level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null;
        return new BlockPos(x, loaded ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : fallback, z);
    }

    private static boolean fits(ServerLevel level, BlockPos at) {
        return level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null
                && level.getBrightness(LightLayer.BLOCK, at) < WorldWalkers.LIT_BLOCK_LIGHT
                && (level.getBlockState(at.below()).is(GROUND) || onStreet(level, at));
    }

    /** Street paving with solid ground below it, so not the roof of a base somebody built over the road. */
    private static boolean onStreet(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at.below()).is(STREET)) return false;
        for (int i = 2; i <= 4; i++) if (!level.getBlockState(at.below(i)).isSolidRender(level, at.below(i))) return false;
        return Districts.at(level, at.getX(), at.getZ()).street();
    }

    @Nullable
    private static BlightedZombie spawn(ServerLevel level, BlockPos at, RandomSource rnd) {
        int tier = WorldWalkers.pickTier(level, rnd);
        return place(level, at, rnd.nextInt(100) < WorldConfig.WORLD_BLIGHTED.get() ? blighted(tier, rnd) : WorldWalkers.typeFor(level.getBiome(at), tier, rnd), tier, z -> z.addTag(TAG));
    }

    /** One of the blighted kinds that come with a tier. */
    public static EntityType<BlightedZombie> blighted(int tier, RandomSource rnd) {
        var kinds = BLIGHTED.get(tier);
        return kinds.get(rnd.nextInt(kinds.size())).get();
    }

    /** Puts one zombie there with the strength of its tier, or null if it has no room. Mark sets its tags before it joins: ZombieGear reads them. */
    @Nullable
    public static BlightedZombie place(ServerLevel level, BlockPos at, EntityType<BlightedZombie> type, int tier, Consumer<BlightedZombie> mark) {
        BlightedZombie mob = type.create(level);
        if (mob == null) return null;
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360f, 0f);
        if (!level.noCollision(mob)) return null;
        mark.accept(mob);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
        mob.setWorldTier(tier, RegularMix.steps(mob.kind(), tier));
        return level.addFreshEntity(mob) ? mob : null;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { USED.clear(); }
}
