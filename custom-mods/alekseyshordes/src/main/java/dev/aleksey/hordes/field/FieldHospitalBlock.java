package dev.aleksey.hordes.field;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Field hospital: feed it medicine crates and it treats hurt players within 8 blocks. */
public class FieldHospitalBlock extends BaseEntityBlock {
    public static final MapCodec<FieldHospitalBlock> CODEC = simpleCodec(FieldHospitalBlock::new);

    public FieldHospitalBlock(Properties props) { super(props); }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FieldHospitalEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModRegistry.FIELD_HOSPITAL_BE.get()) return null;
        return (lvl, pos, st, be) -> ((FieldHospitalEntity) be).serverTick(lvl);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof FieldHospitalEntity be)) return ItemInteractionResult.SUCCESS;
        if (stack.is(ModRegistry.MEDICINE_CRATE.get())) {
            int doses = FieldHospitalEntity.dosesOf(stack);
            if (doses > 0) {
                be.addDoses(doses);
                if (!player.isCreative()) stack.shrink(1);
                player.displayClientMessage(Component.literal("Field hospital stocked: " + be.doses() + " doses."), true);
                return ItemInteractionResult.CONSUME;
            }
        }
        player.displayClientMessage(Component.literal("Field hospital: " + be.doses() + " doses left. Right-click with a medicine crate."), true);
        return ItemInteractionResult.CONSUME;
    }
}
