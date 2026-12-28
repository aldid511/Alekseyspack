package dev.aleksey.hordes.atlanta;

import com.google.gson.JsonArray;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.story.Hardcore;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Where players start on the Atlanta map. Until a Home Block shelters them they arrive at one of the map's starting
 * places for the week: far outskirts in week 1, then closer to a city's middle each week, the last list from week 4 on.
 * That is for the first join, and for a death without a working Spawn Bed (see {@code defense.Respawn}).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class AtlantaSpawn {
    /** Saved on the player: they have been sent to a start once. */
    private static final String STARTED = "alekseyshordes_atlanta_start";
    /** How far from the planned place open ground is looked for. */
    public static final int SEARCH = 96;
    private static final int STEP = 4;

    private AtlantaSpawn() {}

    public static boolean isAtlanta(ServerLevel level) { return level.getChunkSource().getGenerator() instanceof AtlantaGenerator; }

    /** The planned starting places of a week, as x and z. */
    public static List<int[]> starts(int week) {
        JsonArray list = AtlantaMap.get().data.getAsJsonObject("starts").getAsJsonArray(Integer.toString(Math.clamp(week, 1, 4)));
        List<int[]> out = new ArrayList<>();
        list.forEach(e -> out.add(new int[] {e.getAsJsonArray().get(0).getAsInt(), e.getAsJsonArray().get(1).getAsInt()}));
        return out;
    }

    /** Friends who join the same world in the same week arrive together. */
    private static int[] shared(ServerLevel level, int week) {
        List<int[]> starts = starts(week);
        return starts.get((int) Math.floorMod(level.getSeed(), (long) starts.size()));
    }

    @SubscribeEvent
    static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isAtlanta(level)) return;
        int[] at = shared(level, 1);
        event.getSettings().setSpawn(new BlockPos(at[0], AtlantaMap.get().free(at[0], at[1]), at[1]), 0);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.server.overworld();
        var persisted = player.getPersistentData().getCompound(ServerPlayer.PERSISTED_NBT_TAG);
        if (!isAtlanta(level) || persisted.getBoolean(STARTED)) return;
        persisted.putBoolean(STARTED, true);
        player.getPersistentData().put(ServerPlayer.PERSISTED_NBT_TAG, persisted);
        if (player.isCreative() || player.isSpectator() || DefenseRegistry.get(player.server).hasLost(player.getUUID()) || Hardcore.sheltered(player)) return;
        send(player, shared(level, HordeState.get(player.server).week));
    }

    /** A start of this week, not the one nearest to where the player died if there is another. */
    public static void respawn(ServerPlayer player, @Nullable BlockPos diedAt) {
        List<int[]> starts = starts(HordeState.get(player.server).week);
        if (diedAt != null && starts.size() > 1) {
            int[] near = starts.get(0);
            for (int[] s : starts) if (Math.hypot(s[0] - diedAt.getX(), s[1] - diedAt.getZ()) < Math.hypot(near[0] - diedAt.getX(), near[1] - diedAt.getZ())) near = s;
            starts.remove(near);
        }
        send(player, starts.get(player.getRandom().nextInt(starts.size())));
    }

    private static void send(ServerPlayer player, int[] at) {
        ServerLevel level = player.server.overworld();
        BlockPos spot = spot(level, at[0], at[1]);
        if (spot == null) spot = top(level, at[0], at[1]); // nowhere open: on top of whatever stands there
        player.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYRot(), 0f);
    }

    private static BlockPos top(ServerLevel level, int x, int z) {
        level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
    }

    /** How far a start stays from every building's lot, so nobody arrives inside a roofless ruin. */
    private static final int CLEAR = 3;

    /** Blocks from a point to the nearest building's lot, 0 inside one. */
    public static double toBuilding(int x, int z) {
        double best = Double.MAX_VALUE;
        for (int[] l : AtlantaPlaces.get().lots()) best = Math.min(best, Math.hypot(Math.max(0, Math.max(l[0] - x, x - l[2] + 1)), Math.max(0, Math.max(l[1] - z, z - l[3] + 1))));
        return best;
    }

    /** Open ground beside some building between min and max blocks from a point, or null. */
    @Nullable
    public static BlockPos besideBuilding(ServerLevel level, BlockPos from, int min, int max, RandomSource random) {
        List<int[]> in = new ArrayList<>();
        for (int[] l : AtlantaPlaces.get().lots()) {
            double d = Math.hypot((l[0] + l[2]) / 2 - from.getX(), (l[1] + l[3]) / 2 - from.getZ());
            if (d >= min && d <= max) in.add(l);
        }
        for (int i = 0; i < 6 && !in.isEmpty(); i++) {
            int[] l = in.remove(random.nextInt(in.size()));
            BlockPos p = spot(level, (l[0] + l[2]) / 2, (l[1] + l[3]) / 2);
            if (p != null) return p;
        }
        return null;
    }

    /** The nearest open ground to a planned place: under the sky, at the height of the land, outside every building. */
    @Nullable
    public static BlockPos spot(ServerLevel level, int x, int z) {
        for (int r = 0; r <= SEARCH; r += STEP) {
            for (int dx = -r; dx <= r; dx += STEP) {
                for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? STEP : Math.max(STEP, 2 * r)) {
                    if (toBuilding(x + dx, z + dz) < CLEAR) continue;
                    BlockPos p = top(level, x + dx, z + dz);
                    if (open(level, p)) return p;
                }
            }
        }
        return null;
    }

    public static boolean open(ServerLevel level, BlockPos feet) {
        if (Math.abs(feet.getY() - AtlantaMap.get().free(feet.getX(), feet.getZ())) > 1) return false;
        for (BlockPos p : new BlockPos[] {feet, feet.above()}) {
            var state = level.getBlockState(p);
            if (!state.getCollisionShape(level, p).isEmpty() || !state.getFluidState().isEmpty()) return false;
        }
        var below = level.getBlockState(feet.below());
        return below.getFluidState().isEmpty() && below.isFaceSturdy(level, feet.below(), Direction.UP);
    }
}
