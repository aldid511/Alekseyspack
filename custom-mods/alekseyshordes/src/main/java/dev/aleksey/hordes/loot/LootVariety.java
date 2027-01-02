package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Buildings are drawn with plain supply crates. When new land generates, most of them become a themed container that suits
 * their kind and the danger of the place, if there is room for it. Crates in land that already exists stay as they are.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class LootVariety {
    private static final int PER_TICK = 32;

    /** What a crate can turn into, with weights; null keeps the supply crate. */
    private record Option(@Nullable ContainerType type, int weight) {}

    private static final ArrayDeque<GlobalPos> WAITING = new ArrayDeque<>();

    private LootVariety() {}

    private static List<Option> options(CrateKind kind, int danger) {
        return switch (kind) {
            case FOOD -> danger >= 2
                    ? List.of(o(ContainerType.RATION_CRATE, 50), o(ContainerType.COOLER, 20), o(null, 30))
                    : List.of(o(ContainerType.KITCHEN_CABINET, 38), o(ContainerType.FRIDGE, 22), o(ContainerType.COOLER, 18), o(ContainerType.RATION_CRATE, 4), o(null, 18));
            case MEDICAL -> danger >= 2
                    ? List.of(o(ContainerType.MEDICAL_CHEST, 60), o(ContainerType.MEDICINE_CABINET, 15), o(null, 25))
                    : List.of(o(ContainerType.MEDICINE_CABINET, 45), o(ContainerType.DRESSER, 20), o(ContainerType.TRASH_PILE, 20), o(ContainerType.MEDICAL_CHEST, 7), o(null, 8));
            case UTILITY -> danger >= 2
                    ? List.of(o(ContainerType.PARTS_CRATE, 40), o(ContainerType.TOOL_CHEST, 25), o(ContainerType.FILING_CABINET, 15), o(ContainerType.DUFFEL_BAG, 10), o(null, 10))
                    : List.of(o(ContainerType.DRESSER, 35), o(ContainerType.FILING_CABINET, 20), o(ContainerType.TRASH_PILE, 20), o(ContainerType.TOOL_CHEST, 12), o(ContainerType.DUFFEL_BAG, 7), o(ContainerType.PARTS_CRATE, 2), o(null, 4));
            case WEAPONS -> danger >= 3
                    ? List.of(o(ContainerType.MILITARY_CRATE, 45), o(ContainerType.AMMO_BOX, 27), o(ContainerType.ORDNANCE_CRATE, 10), o(ContainerType.RIFLE_CASE, 8), o(null, 10))
                    : danger == 2
                    ? List.of(o(ContainerType.MILITARY_CRATE, 25), o(ContainerType.AMMO_BOX, 35), o(ContainerType.GUN_SAFE, 15), o(ContainerType.RIFLE_CASE, 8), o(null, 17))
                    : List.of(o(ContainerType.DRESSER, 27), o(ContainerType.DUFFEL_BAG, 25), o(ContainerType.TRASH_PILE, 18), o(ContainerType.FILING_CABINET, 14), o(ContainerType.AMMO_BOX, 5), o(ContainerType.GUN_SAFE, 5), o(ContainerType.RIFLE_CASE, 2), o(null, 4));
        };
    }

    private static Option o(@Nullable ContainerType type, int weight) { return new Option(type, weight); }

    /** Only notes the places: the land around a chunk that is just loading must not be touched yet. */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (BlockPos p : chunk.getBlockEntitiesPos()) {
            if (chunk.getBlockState(p).getBlock() instanceof SupplyCrateBlock) {
                synchronized (WAITING) { WAITING.add(GlobalPos.of(level.dimension(), p.immutable())); }
            }
        }
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || WAITING.isEmpty()) return;
        for (int i = 0; i < PER_TICK; i++) {
            GlobalPos next;
            synchronized (WAITING) {
                next = WAITING.peek();
                if (next == null || next.dimension() != level.dimension()) return; // its own level's tick takes it
                WAITING.remove();
            }
            settle(level, next.pos(), LootDanger.at(level, next.pos()));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        synchronized (WAITING) { WAITING.clear(); }
    }

    /** Maybe turns the untouched supply crate there into a themed container. For templates placed by code, call it yourself. */
    public static void settle(ServerLevel level, BlockPos pos, int danger) { settle(level, pos, danger, t -> true); }

    /** The same, with only the containers that suit the spot. */
    static void settle(ServerLevel level, BlockPos pos, int danger, Predicate<ContainerType> suits) {
        if (!loaded(level, pos)) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SupplyCrateBlock) || state.getValue(LootBlock.LOOTED)
                || !(level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) || !be.isUntouched()) return;
        if (!level.getBlockState(pos.above()).isAir() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return;
        RandomSource rnd = level.getRandom();
        List<Option> options = options(state.getValue(SupplyCrateBlock.KIND), danger).stream().filter(o -> o.type() == null || suits.test(o.type())).toList();
        int roll = rnd.nextInt(options.stream().mapToInt(Option::weight).sum());
        ContainerType type = null;
        for (Option o : options) {
            roll -= o.weight();
            if (roll < 0) { type = o.type(); break; }
        }
        if (type != null) place(level, pos, type);
    }

    /** Stands a container there, looking into the room; where people changed for work some are lockers instead. False when it does not fit. */
    static boolean place(ServerLevel level, BlockPos pos, ContainerType drawn) {
        ContainerType type = ContainerType.valueOf(Scavenge.roller().standsThere(LootPlace.at(level, pos), drawn.id(), level.getRandom().nextDouble()).toUpperCase(java.util.Locale.ROOT));
        Direction facing = facing(level, pos, type, level.getRandom());
        if (facing == null) return false;
        if (type.isLong && byDoor(level, pos.relative(LongContainerBlock.toRight(facing)))) return false;
        BlockState turned = LootRegistry.BLOCKS.get(type).get().defaultBlockState().setValue(ContainerBlock.FACING, facing);
        level.setBlock(pos, turned, Block.UPDATE_CLIENTS);
        if (type.isLong) level.setBlock(pos.relative(LongContainerBlock.toRight(facing)), turned.setValue(LongContainerBlock.PART, LongContainerBlock.Part.RIGHT), Block.UPDATE_CLIENTS);
        return true;
    }

    /** A side with free space in front, best with a wall behind; null when the container does not fit here. */
    @Nullable
    private static Direction facing(ServerLevel level, BlockPos pos, ContainerType type, RandomSource rnd) {
        List<Direction> walled = new ArrayList<>(), open = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos front = pos.relative(d), behind = pos.relative(d.getOpposite());
            if (!loaded(level, front) || !loaded(level, behind) || !level.getBlockState(front).isAir()) continue;
            if (type.isLong) {
                BlockPos right = pos.relative(LongContainerBlock.toRight(d));
                if (!loaded(level, right) || !level.getBlockState(right).isAir() || !level.getBlockState(right.below()).isFaceSturdy(level, right.below(), Direction.UP)) continue;
            }
            (level.getBlockState(behind).isFaceSturdy(level, behind, d) ? walled : open).add(d);
        }
        if (!walled.isEmpty()) return walled.get(rnd.nextInt(walled.size()));
        return open.isEmpty() || type == ContainerType.MEDICINE_CABINET ? null : open.get(rnd.nextInt(open.size()));
    }

    /** Right in front of or behind a door, where a box would block it. */
    static boolean byDoor(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!loaded(level, pos.relative(d))) continue;
            BlockState s = level.getBlockState(pos.relative(d));
            if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.FACING).getAxis() == d.getAxis()) return true;
        }
        return false;
    }

    static boolean loaded(ServerLevel level, BlockPos p) { return level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) != null; }
}
