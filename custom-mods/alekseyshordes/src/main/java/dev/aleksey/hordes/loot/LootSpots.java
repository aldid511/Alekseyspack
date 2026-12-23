package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.sleep.Sleepers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Random loot spots. A structure template marks many places where a container can stand and says how many containers it
 * has, by kind. Each marker carries the whole list, so every marker of a building works out the same answer by itself,
 * from the world seed and where the building stands; no chunk waits for another. Spots that get nothing become air.
 * The markers come from tools/minecraft-builder/packs/horde/spots.py.
 */
public final class LootSpots {
    /**
     * Kinds of spot, one letter each: r indoors, t truck bed, s on top of furniture, o outdoors, p high perch,
     * h high perch that always holds something, usually a gun. Upper case: the room is wrecked, so no weapons.
     */
    private static final Set<ContainerType>
            TRUCK = Set.of(ContainerType.RATION_CRATE, ContainerType.PARTS_CRATE, ContainerType.MEDICAL_CHEST, ContainerType.MILITARY_CRATE,
                    ContainerType.ORDNANCE_CRATE, ContainerType.AMMO_BOX, ContainerType.COOLER, ContainerType.TOOL_CHEST, ContainerType.RIFLE_CASE),
            SMALL = Set.of(ContainerType.AMMO_BOX, ContainerType.COOLER, ContainerType.MEDICAL_CHEST, ContainerType.RATION_CRATE, ContainerType.DUFFEL_BAG),
            OUTDOORS = Set.of(ContainerType.RATION_CRATE, ContainerType.PARTS_CRATE, ContainerType.MEDICAL_CHEST, ContainerType.MILITARY_CRATE,
                    ContainerType.ORDNANCE_CRATE, ContainerType.AMMO_BOX, ContainerType.COOLER, ContainerType.TOOL_CHEST, ContainerType.RIFLE_CASE,
                    ContainerType.DUFFEL_BAG, ContainerType.TRASH_PILE);
    /** Share of high perches that hold a gun or ammo container. */
    private static final float HIGH_ARMED = 0.65f;
    /** The chunks around a building and its sleepers load within this time. */
    private static final int SETTLE_TICKS = 20;
    /** A zombie that already guards a container. */
    private static final String TAG_GUARD = "ah_loot_guard";
    /** Steps from the container at which its guards sleep, as in guards.py: weapons, medicine, anything else. */
    private static final int[][] WEAPON_POSTS = {{1, 3}, {2, 6}}, MEDICAL_POSTS = {{2, 4}}, OTHER_POSTS = {{4, 6}};
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static DeferredBlock<Marker> marker;
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<Spot>> markerType;

    private LootSpots() {}

    static void register() {
        marker = ModRegistry.BLOCKS.register("loot_spot", () -> new Marker(Block.Properties.of().noCollission().noOcclusion().instabreak().noLootTable().replaceable()));
        markerType = ModRegistry.BLOCK_ENTITIES.register("loot_spot", () -> BlockEntityType.Builder.of(Spot::new, marker.get()).build(null));
    }

    public static Block block() { return marker.get(); }

    /** Invisible. It faces north in every template, so in the world its facing tells how the building was turned. */
    public static final class Marker extends Block implements EntityBlock {
        static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

        Marker(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

        @Override
        protected BlockState rotate(BlockState state, Rotation rot) { return state.setValue(FACING, rot.rotate(state.getValue(FACING))); }

        @Override
        protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) { return Shapes.empty(); }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Spot(pos, state); }

        @Nullable
        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide || type != markerType.get()) return null;
            return (l, p, s, be) -> {
                if (((Spot) be).age++ < SETTLE_TICKS) return;
                ServerLevel sl = (ServerLevel) l;
                resolve(sl, p, s, ((Spot) be).data, LootDanger.at(sl, p), 0);
            };
        }
    }

    public static final class Spot extends BlockEntity {
        private CompoundTag data = new CompoundTag();
        private int age;

        Spot(BlockPos pos, BlockState state) { super(markerType.get(), pos, state); }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            data = tag.getCompound("Spot").copy();
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.put("Spot", data.copy());
        }
    }

    // ---------------------------------------------------------------- which spots are filled

    private static boolean isWeapon(String fill) {
        return switch (fill) {
            case "weapons", "ammo_box", "rifle_case", "military_crate", "ordnance_crate", "gun_safe" -> true;
            default -> false;
        };
    }

    private static double weight(char spot, String fill) {
        boolean weapon = isWeapon(fill);
        if (Character.isUpperCase(spot) && weapon) return 0;
        return switch (Character.toLowerCase(spot)) {
            case 't' -> weapon || fill.equals("medical") ? 1 : 3;
            case 'p' -> weapon ? 4 : 0.5;
            default -> 1;
        };
    }

    /** What stands on each spot, null for nothing. {@code kinds} has one letter per spot, {@code fills} is the budget. */
    static String[] deal(String kinds, String[] fills, RandomSource rnd) {
        String[] out = new String[kinds.length()];
        for (int i = 0; i < out.length; i++) {
            if (kinds.charAt(i) == 'h') out[i] = rnd.nextFloat() >= HIGH_ARMED ? "duffel_bag" : rnd.nextInt(3) == 0 ? "rifle_case" : "ammo_box";
        }
        // weapons first, while the spots that suit them are free
        List<String> order = new ArrayList<>(Arrays.asList(fills));
        order.sort(Comparator.comparing((String f) -> !isWeapon(f)).thenComparing(Comparator.naturalOrder()));
        for (String want : order) {
            String fill = want;
            int at = draw(kinds, out, fill, rnd);
            if (at < 0 && isWeapon(fill)) at = draw(kinds, out, fill = "utility", rnd); // only wrecked rooms are left
            if (at < 0) break;
            out[at] = fill;
        }
        return out;
    }

    private static int draw(String kinds, String[] taken, String fill, RandomSource rnd) {
        double sum = 0;
        for (int i = 0; i < taken.length; i++) if (taken[i] == null) sum += weight(kinds.charAt(i), fill);
        if (sum <= 0) return -1;
        double roll = rnd.nextDouble() * sum;
        int last = -1;
        for (int i = 0; i < taken.length; i++) {
            double w = taken[i] == null ? weight(kinds.charAt(i), fill) : 0;
            if (w <= 0) continue;
            last = i;
            roll -= w;
            if (roll < 0) break;
        }
        return last;
    }

    /**
     * Puts a container or air on a marked spot. {@code data} is the marker's own data; another {@code salt} deals the
     * same building's loot out differently.
     */
    public static void resolve(ServerLevel level, BlockPos pos, BlockState state, CompoundTag data, int danger, long salt) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        String kinds = data.getString("kinds");
        int index = data.getInt("i");
        if (index >= kinds.length()) return;
        Rotation turned = Rotation.NONE;
        for (Rotation r : Rotation.values()) if (r.rotate(Direction.NORTH) == state.getValue(Marker.FACING)) turned = r;
        BlockPos origin = pos.subtract(vec(data, "at").rotate(turned));
        // no height: on sloping ground two parts of a piece can differ in it
        RandomSource rnd = RandomSource.create(level.getSeed() ^ BlockPos.asLong(origin.getX(), 0, origin.getZ()) * 0x9E3779B97F4A7C15L ^ salt);
        String budget = data.getString("fills");
        String fill = deal(kinds, budget.isEmpty() ? new String[0] : budget.split(","), rnd)[index];
        if (fill == null) return;
        put(level, pos, fill, kinds.charAt(index), danger);
        BlockPos far = origin.offset(vec(data, "size").offset(-1, -1, -1).rotate(turned));
        guard(level, pos, BoundingBox.fromCorners(origin, far));
    }

    private static BlockPos vec(CompoundTag data, String key) {
        int[] v = data.getIntArray(key);
        return v.length == 3 ? new BlockPos(v[0], v[1], v[2]) : BlockPos.ZERO;
    }

    private static void put(ServerLevel level, BlockPos pos, String fill, char spot, int danger) {
        for (CrateKind kind : CrateKind.values()) {
            if (!kind.getSerializedName().equals(fill)) continue;
            level.setBlock(pos, SupplyCrateBlock.withKind(kind), Block.UPDATE_CLIENTS);
            LootVariety.settle(level, pos, danger, switch (Character.toLowerCase(spot)) {
                case 't' -> TRUCK::contains;
                case 's' -> SMALL::contains;
                case 'o' -> OUTDOORS::contains;
                default -> t -> true;
            });
            return;
        }
        ContainerType type = ContainerType.valueOf(fill.toUpperCase(java.util.Locale.ROOT));
        if (LootVariety.place(level, pos, type)) return;
        if (type.isLong && isWeapon(fill) && LootVariety.place(level, pos, ContainerType.AMMO_BOX)) return;
        level.setBlock(pos, SupplyCrateBlock.withKind(isWeapon(fill) ? CrateKind.WEAPONS : CrateKind.UTILITY), Block.UPDATE_CLIENTS);
    }

    // ---------------------------------------------------------------- guards

    /**
     * The building's sleeping zombies move to the filled spots, so they neither leave loot free to take nor give an
     * empty spot away. Nobody is added: a building keeps the number its design has.
     */
    private static void guard(ServerLevel level, BlockPos pos, BoundingBox building) {
        String table = level.getBlockState(pos).getBlock() instanceof LootBlock b ? b.table(level.getBlockState(pos)) : "";
        String kind = table.replace("supply_crate_", "");
        int[][] posts = isWeapon(kind) ? WEAPON_POSTS : kind.startsWith("medic") ? MEDICAL_POSTS : OTHER_POSTS;
        List<Mob> sleepers = level.getEntitiesOfClass(Mob.class, AABB.of(building), m -> m.isAlive() && m.getTags().contains(Sleepers.TAG_ASLEEP));
        if (sleepers.isEmpty()) return;
        Map<BlockPos, Integer> room = room(level, pos);
        Set<Mob> here = new HashSet<>();
        for (int[] post : posts) {
            Mob own = null;
            for (Mob m : sleepers) if (!here.contains(m) && room.getOrDefault(m.blockPosition(), 99) <= post[1]) { own = m; break; }
            if (own == null) {
                own = sleepers.stream().filter(m -> !m.getTags().contains(TAG_GUARD) && !m.isPassenger() && !m.isVehicle())
                        .min(Comparator.comparingInt(m -> flat(m.blockPosition(), pos) + 4 * Math.abs(m.getBlockY() - pos.getY()))).orElse(null);
                List<BlockPos> free = room.entrySet().stream().filter(e -> e.getValue() >= post[0] && e.getValue() <= post[1]).map(Map.Entry::getKey)
                        .filter(p -> sleepers.stream().noneMatch(m -> flat(m.blockPosition(), p) < 2 && Math.abs(m.getBlockY() - p.getY()) < 2)).toList();
                if (own == null || free.isEmpty()) return;
                BlockPos to = free.get(level.getRandom().nextInt(free.size()));
                float yaw = (float) Math.toDegrees(Math.atan2(pos.getX() - to.getX(), to.getZ() - pos.getZ())); // its back to the loot
                Sleepers.move(own, to, Math.round(yaw / 45) * 45f);
            }
            own.addTag(TAG_GUARD);
            here.add(own);
        }
    }

    /** Posts the sleepers of a building anew, after its loot or its zombies changed. */
    public static void guardAll(ServerLevel level, BoundingBox building, List<BlockPos> containers) {
        for (Mob m : level.getEntitiesOfClass(Mob.class, AABB.of(building), m -> true)) m.removeTag(TAG_GUARD);
        for (BlockPos p : containers) guard(level, p, building);
    }

    private static int flat(BlockPos a, BlockPos b) { return Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ()); }

    /** The floor within six steps of a container. Walls and closed doors end it. */
    private static Map<BlockPos, Integer> room(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Integer> seen = new HashMap<>();
        List<BlockPos> todo = new ArrayList<>(List.of(pos));
        for (int i = 0; i < todo.size(); i++) {
            BlockPos p = todo.get(i);
            int step = p.equals(pos) ? 0 : seen.get(p);
            if (step >= 6) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy : new int[] {0, 1, -1}) {
                    BlockPos n = p.relative(d).above(dy);
                    if (n.equals(pos) || seen.containsKey(n) || !canStand(level, n)) continue;
                    seen.put(n, step + 1);
                    todo.add(n);
                }
            }
        }
        return seen;
    }

    private static boolean canStand(ServerLevel level, BlockPos p) {
        return LootVariety.loaded(level, p) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                && isFree(level, p) && isFree(level, p.above());
    }

    private static boolean isFree(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getFluidState().isEmpty() && s.getCollisionShape(level, p).isEmpty() && !s.is(Blocks.COBWEB) && !s.is(marker.get());
    }
}
