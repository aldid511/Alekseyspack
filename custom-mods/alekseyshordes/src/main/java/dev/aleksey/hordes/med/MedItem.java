package dev.aleksey.hordes.med;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** One of the pack's own medicines ({@link HordeMed}): hold right-click, same animation and progress bar as Triage's. */
public class MedItem extends Item {
    public final HordeMed med;

    public MedItem(HordeMed med, Properties props) {
        super(props);
        this.med = med;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return med.useTicks; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && !med.canUse(sp)) {
            sp.displayClientMessage(Component.translatable("message.alekseyshordes.med." + med.refusal(sp)), true);
            sp.getCooldowns().addCooldown(this, 20);
            PacketDistributor.sendToPlayer(sp, StopTreatmentPayload.INSTANCE);
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if (!level.isClientSide) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 1.1F);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(user instanceof Player player)) return;
        if (med.rooted) TimedMedicine.root(player, true);
        if (player instanceof ServerPlayer sp && remaining % 5 == 0) {
            TimedMedicine.showProgress(sp, getDescription(), med.useTicks - remaining, med.useTicks);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!(user instanceof Player player)) return;
        TimedMedicine.root(player, false);
        if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.empty(), true);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof Player player) TimedMedicine.root(player, false);
        if (user instanceof ServerPlayer sp) {
            med.apply(sp);
            if (!sp.isCreative()) stack.shrink(1);
            sp.displayClientMessage(Component.empty(), true);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.6F, 1.3F);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyshordes.med." + med.id).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.alekseyshordes.med_tier", med.tier).withStyle(ChatFormatting.DARK_GRAY));
    }
}
