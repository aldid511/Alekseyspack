package dev.aleksey.survival.med;

import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.bars.Habit;
import dev.aleksey.survival.bars.Stress;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Cigarettes and vodka: stress drops fast for a moment (Relaxed). Too many make you ill ({@link Habit}). */
public class RelaxItem extends Item {
    private final int seconds, useTicks;
    private final UseAnim anim;
    private final Habit habit;

    public RelaxItem(Properties props, int seconds, int useTicks, UseAnim anim, Habit habit) {
        super(props);
        this.seconds = seconds;
        this.useTicks = useTicks;
        this.anim = anim;
        this.habit = habit;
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
            Stress.relax(p, seconds * 20);
            habit.take(p);
            if (!p.isCreative()) stack.shrink(1);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyssurvival.relaxes", Math.round(SurvivalConfig.CALM_ITEM.get() * seconds / 60), seconds).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.alekseyssurvival.too_much." + habit.id, habit.limit()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
