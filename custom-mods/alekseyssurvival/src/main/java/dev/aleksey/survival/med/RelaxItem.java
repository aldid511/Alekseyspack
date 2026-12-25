package dev.aleksey.survival.med;

import dev.aleksey.survival.bars.Stress;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Cigarettes and vodka: a few minutes of Relaxed, during which stress goes down. */
public class RelaxItem extends Item {
    private final int minutes, useTicks;
    private final UseAnim anim;
    @Nullable private final Supplier<MobEffectInstance> sideEffect;

    public RelaxItem(Properties props, int minutes, int useTicks, UseAnim anim, @Nullable Supplier<MobEffectInstance> sideEffect) {
        super(props);
        this.minutes = minutes;
        this.useTicks = useTicks;
        this.anim = anim;
        this.sideEffect = sideEffect;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return useTicks; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return anim; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer p) {
            Stress.relax(p, minutes * 1200);
            if (sideEffect != null) p.addEffect(sideEffect.get());
            if (!p.isCreative()) stack.shrink(1);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyssurvival.relaxes", minutes).withStyle(ChatFormatting.GRAY));
    }
}
