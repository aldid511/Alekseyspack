package dev.aleksey.hordes.kit;

import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.Down;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Panacea Injector: right-click heals every body part, cures everything and empties
 * both bars, then restores health and food. Works in creative.
 */
public class PanaceaItem extends Item {
    public PanaceaItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        Body body = Body.of(sp);
        if (body.down()) Down.standUp(sp, body, sp.getMaxHealth());
        body.reset();
        sp.setHealth(sp.getMaxHealth());
        sp.getFoodData().setFoodLevel(20);
        sp.getFoodData().setSaturation(20.0F);
        sp.clearFire();
        sp.removeAllEffects();
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        sp.displayClientMessage(Component.translatable("message.alekseyshordes.panacea"), true);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyshordes.panacea").withStyle(ChatFormatting.GRAY));
    }
}
