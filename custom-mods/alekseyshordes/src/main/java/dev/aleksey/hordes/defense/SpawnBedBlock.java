package dev.aleksey.hordes.defense;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.ModRegistry;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The spawn point of a placed Home Block. Its owner respawns standing on it. It must be placed near the Home Block,
 * is picked up by sneak-right-clicking with an empty hand, and goes away when the Home Block does.
 */
public class SpawnBedBlock extends Block {
    public static final MapCodec<SpawnBedBlock> CODEC = simpleCodec(SpawnBedBlock::new);
    /** How far from the Home Block the bed may stand. */
    public static final int RANGE = 64;
    /** Height of the mattress, in blocks. */
    public static final double HEIGHT = 6 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 6, 16);

    public SpawnBedBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    /** One per player, and only near their own placed Home Block. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (ctx.getPlayer() instanceof ServerPlayer sp && ctx.getLevel() instanceof ServerLevel level) {
            DefenseRegistry reg = DefenseRegistry.get(level.getServer());
            boolean nearHome = reg.ownedBy(sp.getUUID()).stream().anyMatch(e -> e.kind().isHome()
                    && e.dimension().equals(level.dimension()) && e.pos().closerThan(ctx.getClickedPos(), RANGE));
            if (!nearHome) {
                sp.displayClientMessage(Component.translatable("message.alekseyshordes.bed_needs_home", RANGE).withStyle(ChatFormatting.RED), true);
                return null;
            }
        }
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel && placer instanceof ServerPlayer player) {
            DefenseRegistry reg = DefenseRegistry.get(serverLevel.getServer());
            reg.removeBed(serverLevel.getServer(), player.getUUID()); // one bed each
            reg.setBed(player.getUUID(), GlobalPos.of(level.dimension(), pos.immutable()));
            player.displayClientMessage(Component.translatable("message.alekseyshordes.bed_set").withStyle(ChatFormatting.GREEN), true);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        DefenseRegistry reg = DefenseRegistry.get(sp.server);
        GlobalPos mine = reg.bed(sp.getUUID());
        if (mine == null || !mine.equals(GlobalPos.of(level.dimension(), pos))) return InteractionResult.PASS;
        reg.forgetBed(sp.getUUID());
        level.removeBlock(pos, false);
        HomeRules.give(sp, new ItemStack(ModRegistry.SPAWN_BED_ITEM.get()));
        return InteractionResult.CONSUME;
    }
}
