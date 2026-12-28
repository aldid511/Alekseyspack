package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.mob.Lure;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Anything you can search for loot. Contents roll when a player first opens it and turn up one by one while the screen is
 * open. LOOTED shows the opened model and lets the block restock after a horde night ({@link SupplyCrateBlockEntity}).
 */
public abstract class LootBlock extends Block implements EntityBlock {
    public static final BooleanProperty LOOTED = BooleanProperty.create("looted");

    protected LootBlock(Properties props) { super(props); }

    /** Pool this block rolls. */
    public abstract String table(BlockState state);

    /** Menu rows. */
    public abstract int rows();

    public int lockTicks() { return 0; }

    public int minDanger() { return 0; }

    /** Where the block entity is (two-block containers keep it in one half). */
    protected BlockPos main(BlockState state, BlockPos pos) { return pos; }

    /** Shows the opened or closed model. */
    public void setLooted(Level level, BlockPos pos, BlockState state, boolean looted) {
        if (state.getValue(LOOTED) != looted) level.setBlock(pos, state.setValue(LOOTED, looted), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LOOTED); }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SupplyCrateBlockEntity(pos, state); }

    @Nullable
    protected SupplyCrateBlockEntity entity(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(main(state, pos)) instanceof SupplyCrateBlockEntity be ? be : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && !player.isSpectator()) {
            SupplyCrateBlockEntity be = entity(level, pos, state);
            if (be == null) return InteractionResult.PASS;
            if (be.isLocked()) be.forceLock(sp);
            else sp.openMenu(be);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (placer instanceof Player p && !p.isCreative() && entity(level, pos, state) instanceof SupplyCrateBlockEntity be) be.setPlaced();
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) be.step(level);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return state.getValue(LOOTED); }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) be.tryRestock(level);
    }

    /** Smashing a container that nobody searched gives its loot too; a safe makes noise. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && !player.isCreative() && entity(level, pos, state) instanceof SupplyCrateBlockEntity be) {
            be.roll(sl, player);
            if (lockTicks() > 0 && !dev.aleksey.hordes.swarm.Senses.down(player)) Lure.noise(sl, pos.getCenter(), LootConfig.SAFE_NOISE.get());
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) be.dropAll(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }
}
