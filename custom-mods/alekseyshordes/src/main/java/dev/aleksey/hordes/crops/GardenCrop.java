package dev.aleksey.hordes.crops;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.loot.LootDanger;
import dev.aleksey.hordes.mob.Districts;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Farm beds in structures. Designs place {@code garden_crop} markers on farmland; the first time a bed is in a ticking
 * chunk it picks one medicine crop for all of it, by H tier: the higher of this week's tier and the place's own.
 * Bred strains come up as wild plants: one harvest of produce, no seeds, so farming them still takes cross-breeding.
 */
public final class GardenCrop {
    /** Lowest H tier each strain shows up at: the tier whose medicine needs it (balancing.md). Wild crops are H0. */
    private static final Map<String, Integer> STRAIN_TIER = Map.of(
            "long_staple_cotton", 2, "healing_yarrow", 2, "black_garlic", 2, "cured_tobacco", 3,
            "antiseptic_garlic", 4, "surgical_cotton", 4, "regenerative_aloe", 4, "opiate_poppy", 5);
    /** H tier of a place by loot danger 0..3 (homes, landmarks, police and hospitals, military and den towers). */
    private static final int[] DANGER_TIER = {0, 1, 3, 4};
    /** Markers or plants looked at per bed. */
    private static final int BED_LIMIT = 128;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static DeferredBlock<Marker> marker;
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<Pending>> markerType;
    private static final List<DeferredBlock<WildStrain>> WILD_STRAINS = new ArrayList<>();

    private GardenCrop() {}

    /** Called from {@link MedCrops#init()}. */
    static void init(List<String> strains) {
        marker = ModRegistry.BLOCKS.register("garden_crop", () -> new Marker(plant().noLootTable()));
        markerType = ModRegistry.BLOCK_ENTITIES.register("garden_crop",
                () -> BlockEntityType.Builder.of(Pending::new, marker.get()).build(null));
        for (int i = 0; i < strains.size(); i++) {
            int index = i;
            WILD_STRAINS.add(ModRegistry.BLOCKS.register(strains.get(i) + "_crop", () -> new WildStrain(plant(), index)));
        }
    }

    private static Block.Properties plant() {
        return Block.Properties.ofFullCopy(Blocks.DANDELION).sound(net.minecraft.world.level.block.SoundType.CROP)
                .offsetType(net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.NONE);
    }

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public static final class Marker extends Block implements EntityBlock {
        Marker(Properties props) { super(props); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Pending(pos, state); }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide || type != markerType.get()) return null;
            return (l, p, s, be) -> grow((ServerLevel) l, p);
        }
    }

    public static final class Pending extends BlockEntity {
        Pending(BlockPos pos, BlockState state) { super(markerType.get(), pos, state); }
    }

    /** A strain found growing in a bed: already ripe, gives its produce once. */
    public static final class WildStrain extends BushBlock {
        private final int index;

        WildStrain(Properties props, int index) {
            super(props);
            this.index = index;
        }

        @Override
        protected MapCodec<? extends BushBlock> codec() { return MapCodec.unit(this); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

        @Override
        protected boolean mayPlaceOn(BlockState s, BlockGetter level, BlockPos pos) {
            return s.getBlock() instanceof FarmBlock || s.is(BlockTags.DIRT);
        }

        @Override
        public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
            return new ItemStack(MedCrops.strains().get(index).get());
        }
    }

    /** The bed's H tier at this spot. */
    static int tierAt(ServerLevel level, BlockPos pos) {
        int week = NightPlan.tier(HordeState.get(level.getServer()).week);
        int place = DANGER_TIER[LootDanger.at(level, pos)];
        Districts.Kind district = Districts.at(level, pos.getX(), pos.getZ()).kind();
        if (district == Districts.Kind.MIDTOWN) place = Math.max(place, 2);
        if (district == Districts.Kind.DOWNTOWN) place = Math.max(place, 3);
        return Math.max(week, place);
    }

    /** Turns the whole bed around {@code start} into one crop. */
    private static void grow(ServerLevel level, BlockPos start) {
        // the bed: connected farmland, with a marker, a crop or nothing on it
        List<BlockPos> markers = new ArrayList<>();
        Block crop = null;
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(start));
        HashSet<BlockPos> seen = new HashSet<>(open);
        while (!open.isEmpty() && seen.size() <= BED_LIMIT) {
            BlockPos p = open.poll();
            Block here = level.getBlockState(p).getBlock();
            if (here == marker.get()) markers.add(p);
            else if (here instanceof MedCrops.MedCrop || here instanceof WildStrain) crop = here; // the rest of it is up already
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(d);
                if (seen.contains(n) || !level.hasChunkAt(n)) continue;
                if (level.getBlockState(n).is(marker.get()) || level.getBlockState(n.below()).getBlock() instanceof FarmBlock) {
                    seen.add(n);
                    open.add(n);
                }
            }
        }
        RandomSource random = level.getRandom();
        if (crop == null) crop = pick(tierAt(level, start), random);
        for (BlockPos p : markers) {
            BlockState soil = level.getBlockState(p.below());
            if (!(soil.getBlock() instanceof FarmBlock) && !soil.is(BlockTags.DIRT)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                continue;
            }
            level.setBlock(p.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), FLAGS);
            BlockState state = crop instanceof CropBlock c ? c.getStateForAge(5 + random.nextInt(3)) : crop.defaultBlockState();
            level.setBlock(p, state, FLAGS);
        }
    }

    private static Block pick(int tier, RandomSource random) {
        List<Block> can = new ArrayList<>(MedCrops.crops());
        for (int i = 0; i < WILD_STRAINS.size(); i++) {
            if (STRAIN_TIER.getOrDefault(MedCrops.STRAIN_IDS.get(i), 2) <= tier) can.add(WILD_STRAINS.get(i).get());
        }
        return can.get(random.nextInt(can.size()));
    }
}
