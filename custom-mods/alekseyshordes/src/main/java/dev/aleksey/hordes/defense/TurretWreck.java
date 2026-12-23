package dev.aleksey.hordes.defense;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.breach.BlockHealth;
import dev.aleksey.hordes.repair.RepairTier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Turrets are disabled, not destroyed. When the horde breaks a turret block, this wreck takes its place and remembers
 * the turret with its ammo and settings. A repair kit of the right tier plus iron brings it back. Mobs walk over the
 * wreck, so it is no wall. Works for turrets of any mod: tag alekseyshordes:turret_blocks, or "turret" in the block id
 * (with a block entity). Stacked turret blocks of the same kind (tall turrets) are kept and restored together.
 */
public class TurretWreck extends BaseEntityBlock {
    public static final MapCodec<TurretWreck> CODEC = simpleCodec(TurretWreck::new);
    public static final TagKey<Block> TURRET_BLOCKS = TagKey.create(Registries.BLOCK, AlekseysHordes.id("turret_blocks"));
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 6, 15);
    /** Set and remove quietly: no neighbour updates and no drops while a multi-block turret is swapped. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int HP_PER_IRON = 200, MAX_IRON = 16;

    public TurretWreck(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Wreck(pos, state); }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rnd) {
        if (rnd.nextInt(3) == 0) level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0, 0.03, 0);
        if (rnd.nextInt(12) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + rnd.nextDouble(), pos.getY() + 0.4, pos.getZ() + rnd.nextDouble(), 0, 0.05, 0);
    }

    public static boolean isTurret(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof TurretWreck) return false;
        if (state.is(TURRET_BLOCKS)) return true;
        return state.hasBlockEntity() && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("turret");
    }

    /** Swaps a broken turret for its wreck. Returns false if the block is not a turret. */
    public static boolean disable(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isTurret(level, pos, state)) return false;
        BlockPos base = pos;
        while (level.getBlockState(base.below()).is(state.getBlock())) base = base.below();
        ListTag parts = new ListTag();
        BlockPos top = base;
        for (BlockPos p = base; level.getBlockState(p).is(state.getBlock()); p = p.above()) {
            CompoundTag part = new CompoundTag();
            part.put("State", NbtUtils.writeBlockState(level.getBlockState(p)));
            BlockEntity be = level.getBlockEntity(p);
            if (be != null) part.put("Data", be.saveWithFullMetadata(level.registryAccess()));
            parts.add(part);
            top = p;
        }
        int hp = Math.max(1, BlockHealth.INSTANCE.hp(state));
        // Block entities go first, so the turret has no contents left to spill when its blocks are removed.
        for (BlockPos p : BlockPos.betweenClosed(base, top)) level.removeBlockEntity(p);
        for (BlockPos p : BlockPos.betweenClosed(base, top)) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIET);
        level.setBlock(base, ModRegistry.TURRET_WRECK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(base) instanceof Wreck w) w.fill(parts, hp);
        level.playSound(null, base, SoundEvents.IRON_GOLEM_DEATH, SoundSource.BLOCKS, 1.0f, 0.7f);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, base.getX() + 0.5, base.getY() + 0.7, base.getZ() + 0.5, 15, 0.3, 0.3, 0.3, 0.02);
        return true;
    }

    /** Repair with a kit. Costs iron from the player's inventory (by the turret's hit points). */
    public static boolean repair(ServerLevel level, BlockPos pos, Player player, RepairTier kit) {
        if (!(level.getBlockEntity(pos) instanceof Wreck w)) return false;
        if (w.hp > kit.maxHp()) {
            hint(player, Component.translatable("message.alekseyshordes.repair.tier_too_low",
                    Component.translatable("item.alekseyshordes." + RepairTier.needed(w.hp).itemId())));
            return false;
        }
        int iron = Math.max(1, Math.min(MAX_IRON, (int) Math.ceil(w.hp / (double) HP_PER_IRON)));
        for (int i = 1; i < w.parts.size(); i++) {
            if (!level.getBlockState(pos.above(i)).canBeReplaced()) {
                hint(player, Component.translatable("message.alekseyshordes.wreck_blocked"));
                return false;
            }
        }
        if (!player.isCreative()) {
            if (player.getInventory().countItem(Items.IRON_INGOT) < iron) {
                hint(player, Component.translatable("message.alekseyshordes.wreck_cost", iron));
                return false;
            }
            player.getInventory().clearOrCountMatchingItems(s -> s.is(Items.IRON_INGOT), iron, player.inventoryMenu.getCraftSlots());
        }
        return restore(level, pos);
    }

    /** Puts the turret back with everything it held. */
    public static boolean restore(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Wreck w)) return false;
        ListTag parts = w.parts;
        for (int i = 0; i < parts.size(); i++) {
            BlockState state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), parts.getCompound(i).getCompound("State"));
            level.setBlock(pos.above(i), state, QUIET);
        }
        for (int i = 0; i < parts.size(); i++) {
            BlockPos p = pos.above(i);
            if (parts.getCompound(i).contains("Data")) {
                BlockEntity be = BlockEntity.loadStatic(p, level.getBlockState(p), parts.getCompound(i).getCompound("Data"), level.registryAccess());
                if (be != null) level.setBlockEntity(be);
            }
        }
        // Now tell cables, pipes and clients about the finished turret.
        for (int i = 0; i < parts.size(); i++) {
            BlockPos p = pos.above(i);
            BlockState state = level.getBlockState(p);
            level.sendBlockUpdated(p, state, state, Block.UPDATE_ALL);
            level.updateNeighborsAt(p, state.getBlock());
        }
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
        return true;
    }

    private static void hint(Player player, Component text) {
        player.displayClientMessage(text.copy().withStyle(ChatFormatting.GRAY), true);
    }

    /** Holds the turret's blocks from the bottom up: state, and block entity data with its contents. */
    public static class Wreck extends BlockEntity {
        private ListTag parts = new ListTag();
        private int hp = 1;

        public Wreck(BlockPos pos, BlockState state) { super(ModRegistry.TURRET_WRECK_BE.get(), pos, state); }

        void fill(ListTag parts, int hp) {
            this.parts = parts;
            this.hp = hp;
            setChanged();
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.put("Parts", parts);
            tag.putInt("Hp", hp);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            parts = tag.getList("Parts", Tag.TAG_COMPOUND);
            hp = Math.max(1, tag.getInt("Hp"));
        }
    }
}
