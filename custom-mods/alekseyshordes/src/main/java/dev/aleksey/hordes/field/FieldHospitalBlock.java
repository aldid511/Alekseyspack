package dev.aleksey.hordes.field;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Field hospital: feed it medicine crates and it treats hurt players within 8 blocks. */
@EventBusSubscriber(modid = dev.aleksey.hordes.AlekseysHordes.MODID)
public class FieldHospitalBlock extends BaseEntityBlock {
    /** Advancement earned by killing a den boss: placing a field hospital needs it. */
    public static final ResourceLocation UNLOCK = dev.aleksey.hordes.AlekseysHordes.id("den_cleared");

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!event.getPlacedBlock().is(ModRegistry.FIELD_HOSPITAL.get())) return;
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        var adv = p.server.getAdvancements().get(UNLOCK);
        if (adv != null && !p.getAdvancements().getOrStartProgress(adv).isDone()) {
            event.setCanceled(true);
            p.displayClientMessage(Component.literal("Clear a den (kill its boss) to learn how to run a field hospital."), true);
        }
    }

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
        MedCrate crate = MedCrate.of(stack);
        int mixed = stack.is(ModRegistry.MEDICINE_CRATE.get()) ? FieldHospitalEntity.dosesOf(stack) : 0;
        if (crate != null || mixed > 0) {
            if (crate != null) be.addDoses(crate, crate.doses);
            else be.addMixed(mixed);
            if (!player.isCreative()) stack.shrink(1);
        }
        player.displayClientMessage(Component.translatable("message.alekseyshordes.hospital", be.doses(MedCrate.BANDAGE),
                be.doses(MedCrate.ANTIBIOTIC), be.doses(MedCrate.TRAUMA), be.doses(MedCrate.STIM), be.doses(MedCrate.FULL_CURE)), true);
        return ItemInteractionResult.CONSUME;
    }
}
