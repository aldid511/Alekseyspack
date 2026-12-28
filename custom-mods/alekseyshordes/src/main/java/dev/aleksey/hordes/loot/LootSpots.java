package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.sleep.Sleepers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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
    /** A skyscraper box turns into a gun or medical container this often at the bottom, and this much more at the top. */
    private static final float TOWER_TOP_LOW = 0.08f, TOWER_TOP_RISE = 0.45f;
    /** The chunks around a building and its sleepers load within this time. */
    private static final int SETTLE_TICKS = 20;
    /** A building whose highest spot is this far up is a skyscraper: its key boxes hold more. */
    private static final int TOWER_HEIGHT = 26;
    /** A zombie that already guards a container. */
    private static final String TAG_GUARD = "ah_loot_guard";
    /** Steps from the container at which its guards sleep, as in guards.py: weapons, medicine, anything else. */
    private static final int[][] WEAPON_POSTS = {{1, 3}, {2, 6}}, MEDICAL_POSTS = {{2, 4}}, OTHER_POSTS = {{4, 6}};
    /** Spots in rooms that are boarded up, or behind metal (access.py): never empty, and with an extra find in the box. */
    private static final char PUNCH = 'b', TOOL = 'k';
    /** The prepper in his own closed room: he guards no other box. */
    private static final String TAG_OWNER = "ah_owner";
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

    /** An ordinary container with little in it: "-dresser". */
    private static boolean isScraps(String fill) { return fill.startsWith("-"); }

    /** An ordinary box of a skyscraper: a whole container, better the higher it stands: "+dresser". */
    private static boolean isTowerBox(String fill) { return fill.startsWith("+"); }

    /** What a building deals out, remembered while its markers ask one after another. */
    private record Deal(String kinds, String fills, long seed) {}

    private static final Map<Deal, String[]> DEALS = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Deal, String[]> eldest) { return size() > 32; }
    };

    private static double weight(char spot, String fill) {
        boolean weapon = isWeapon(fill);
        if (isScraps(fill) || isTowerBox(fill)) return 1;
        if (Character.isUpperCase(spot) && weapon) return 0;
        return switch (Character.toLowerCase(spot)) {
            case 't' -> weapon || fill.equals("medical") ? 1 : 3;
            case 'p' -> weapon ? 4 : 0.5;
            default -> 1;
        };
    }

    /** What stands on each spot, null for nothing. {@code kinds} has one letter per spot, {@code fills} is the budget: "food*2,-dresser*9". */
    private static String[] deal(String kinds, String fills, RandomSource rnd) {
        String[] out = new String[kinds.length()];
        for (int i = 0; i < out.length; i++) {
            out[i] = switch (kinds.charAt(i)) {
                case 'h' -> pickOne(rnd, "military_crate", "military_crate", "rifle_case", "rifle_case", "gun_safe", "ammo_box");
                case PUNCH -> pickOne(rnd, "duffel_bag", "duffel_bag", "tool_chest", "ammo_box", "medical_chest");
                case TOOL -> pickOne(rnd, "gun_safe", "rifle_case", "military_crate", "ammo_box", "medical_chest");
                default -> null;
            };
        }
        // weapons first, then the other key boxes, while the spots that suit them are free
        List<String> order = new ArrayList<>();
        for (String part : fills.isEmpty() ? new String[0] : fills.split(",")) {
            int star = part.indexOf('*');
            order.addAll(Collections.nCopies(Integer.parseInt(part.substring(star + 1)), part.substring(0, star)));
        }
        order.sort(Comparator.comparingInt((String f) -> isWeapon(f) ? 0 : isScraps(f) || isTowerBox(f) ? 2 : 1));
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
     * Puts a container or air on a marked spot. {@code data} is the marker's own data. A {@code salt} other than 0 deals
     * the same building's loot out differently and is for showcases: the building is not remembered for the weekly loot.
     */
    public static void resolve(ServerLevel level, BlockPos pos, BlockState state, CompoundTag data, int danger, long salt) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        String kinds = data.getString("kinds"), fills = data.getString("fills");
        int index = data.getInt("i");
        if (index >= kinds.length()) return;
        BlockPos floor = ground(level, pos);
        Rotation turned = Rotation.NONE;
        for (Rotation r : Rotation.values()) if (r.rotate(Direction.NORTH) == state.getValue(Marker.FACING)) turned = r;
        BlockPos origin = pos.subtract(vec(data, "at").rotate(turned));
        BoundingBox box = BoundingBox.fromCorners(origin, origin.offset(vec(data, "size").offset(-1, -1, -1).rotate(turned)));
        if (floor == null) return;      // nothing to stand on, or in a doorway
        if (salt == 0) LootBuildings.get(level).note(level, origin, kinds, fills, box, index, floor);
        // no height: on sloping ground two parts of a piece can differ in it
        long seed = level.getSeed() ^ BlockPos.asLong(origin.getX(), 0, origin.getZ()) * 0x9E3779B97F4A7C15L ^ salt;
        String fill = DEALS.computeIfAbsent(new Deal(kinds, fills, seed), d -> deal(d.kinds(), d.fills(), RandomSource.create(d.seed())))[index];
        if (fill != null) fill(level, floor, fill, kinds.charAt(index), danger, box, origin.getY() + data.getInt("top"));
    }

    /** Where the box of a spot stands: on the spot, one lower in place of litter on the floor, or nowhere (null). */
    @Nullable
    private static BlockPos ground(ServerLevel level, BlockPos pos) {
        for (BlockPos p : new BlockPos[] {pos, pos.below()}) {
            BlockPos under = p.below();
            if (level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) {
                if (p != pos) {
                    BlockState litter = level.getBlockState(p);
                    if (!litter.getCollisionShape(level, p).isEmpty() && litter.getCollisionShape(level, p).max(Direction.Axis.Y) > 0.25) return null;
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                }
                return LootVariety.byDoor(level, p) ? null : p;
            }
        }
        return null;
    }

    private static void fill(ServerLevel level, BlockPos pos, String fill, char spot, int danger, BoundingBox building, int top) {
        if (isScraps(fill)) scraps(level, pos, fill.substring(1), spot);
        else {
            boolean tower = isTowerBox(fill);
            put(level, pos, tower ? towerBox(level.getRandom(), fill.substring(1), pos.getY() - building.minY(), top - building.minY()) : fill, spot, danger);
            // high up, at the end of a climb and in a skyscraper there is more in it
            if ((tower || spot == 'h' || top - building.minY() >= TOWER_HEIGHT) && level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) be.setBonus();
            if (spot != PUNCH && spot != TOOL) guard(level, pos, building);
        }
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) {
            be.setSpot();
            if (spot == PUNCH || spot == TOOL) be.setExtra(spot == TOOL ? "behind_metal" : "behind_boards");
        }
    }

    private static String pickOne(RandomSource rnd, String... of) { return of[rnd.nextInt(of.length)]; }

    private static String towerBox(RandomSource rnd, String own, int height, int top) {
        float up = top <= 0 ? 0 : Math.min(1f, Math.max(0f, (float) height / top));
        if (rnd.nextFloat() < TOWER_TOP_LOW + TOWER_TOP_RISE * up * up) return pickOne(rnd, "military_crate", "rifle_case", "gun_safe", "ammo_box", "ammo_box", "medical_chest");
        if (rnd.nextFloat() < 0.5f * up) return pickOne(rnd, "duffel_bag", "duffel_bag", "tool_chest", "parts_crate", "medical_chest");
        return own;
    }

    /**
     * A new week: takes last week's containers away and puts fewer of them on newly drawn spots. False, and nothing
     * changes, when nobody has touched the building's loot. A container that players placed or stored something in stays,
     * and so does everything they built: a spot counts only while it is empty and has its floor.
     */
    static boolean dealAgain(ServerLevel level, LootBuildings.Building b, int week) {
        RandomSource rnd = level.getRandom();
        List<BlockPos> old = new ArrayList<>();
        boolean searched = false;
        for (BlockPos p : b.spots) {
            if (p == null || !(level.getBlockEntity(p) instanceof SupplyCrateBlockEntity be) || !be.isSpot()) continue;
            searched |= be.wasSearched();
            if (!be.isKept()) old.add(p);
        }
        if (!searched) return false;
        old.forEach(p -> remove(level, p));
        String[] fills = deal(b.kinds, b.fills, rnd);
        int top = b.box.minY();
        for (BlockPos p : b.spots) if (p != null) top = Math.max(top, p.getY());
        for (int i = 0; i < fills.length; i++) {
            BlockPos p = b.spots[i];
            if (p == null || fills[i] == null || rnd.nextDouble() >= LootConfig.RESTOCK.get()) continue;
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            fill(level, p, fills[i], b.kinds.charAt(i), LootDanger.at(level, p), b.box, top);
        }
        return true;
    }

    /** Takes a container away, both halves, without dropping what is in it. */
    public static void remove(ServerLevel level, BlockPos pos) {
        BlockState old = level.getBlockState(pos);
        if (!(old.getBlock() instanceof LootBlock)) return;
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) be.empty();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        if (old.getBlock() instanceof LongContainerBlock) {
            BlockPos half = pos.relative(LongContainerBlock.toRight(old.getValue(ContainerBlock.FACING)));
            if (level.getBlockState(half).is(old.getBlock())) level.setBlock(half, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    private static BlockPos vec(CompoundTag data, String key) {
        ListTag v = data.getList(key, Tag.TAG_INT);
        return new BlockPos(v.getInt(0), v.getInt(1), v.getInt(2));
    }

    private static void scraps(ServerLevel level, BlockPos pos, String fill, char spot) {
        ContainerType type = ContainerType.valueOf(fill.toUpperCase(java.util.Locale.ROOT));
        char kind = Character.toLowerCase(spot);
        if (kind == 'o' && !OUTDOORS.contains(type)) type = ContainerType.TRASH_PILE;
        if (kind == 's' && !SMALL.contains(type)) type = ContainerType.COOLER;
        if (kind == 't' && !TRUCK.contains(type)) type = ContainerType.TOOL_CHEST;
        if (!LootVariety.place(level, pos, type) && !LootVariety.place(level, pos, ContainerType.TRASH_PILE)) return;
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) be.setScraps();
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
     * empty spot away. Scraps are not worth a guard. Nobody is added: a building keeps the number its design has.
     */
    private static void guard(ServerLevel level, BlockPos pos, BoundingBox building) {
        if (!(level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) || be.isScraps()) return;
        String table = be.table();
        String kind = table.replace("supply_crate_", "");
        int[][] posts = isWeapon(kind) ? WEAPON_POSTS : kind.startsWith("medic") ? MEDICAL_POSTS : OTHER_POSTS;
        List<Mob> sleepers = level.getEntitiesOfClass(Mob.class, AABB.of(building), m -> m.isAlive() && m.getTags().contains(Sleepers.TAG_ASLEEP));
        if (sleepers.isEmpty()) return;
        Map<BlockPos, Integer> room = room(level, pos, building);
        Set<Mob> here = new HashSet<>();
        for (int[] post : posts) {
            Mob own = null;
            for (Mob m : sleepers) if (!here.contains(m) && room.getOrDefault(m.blockPosition(), 99) <= post[1]) { own = m; break; }
            if (own == null) {
                own = sleepers.stream().filter(m -> !m.getTags().contains(TAG_GUARD) && !m.getTags().contains(TAG_OWNER) && !m.isPassenger() && !m.isVehicle())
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

    /** The building's floor within six steps of a container. Walls and closed doors end it. */
    private static Map<BlockPos, Integer> room(ServerLevel level, BlockPos pos, BoundingBox building) {
        Map<BlockPos, Integer> seen = new HashMap<>();
        List<BlockPos> todo = new ArrayList<>(List.of(pos));
        for (int i = 0; i < todo.size(); i++) {
            BlockPos p = todo.get(i);
            int step = p.equals(pos) ? 0 : seen.get(p);
            if (step >= 6) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy : new int[] {0, 1, -1}) {
                    BlockPos n = p.relative(d).above(dy);
                    if (n.equals(pos) || seen.containsKey(n) || !building.isInside(n) || !canStand(level, n)) continue;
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
