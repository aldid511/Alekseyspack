package dev.aleksey.hordes.den;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Dev item: right-click builds a Gravewarden den around you (same as /hordeden). Creative or op only. */
public class DenItem extends Item {
    public DenItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            if (!sp.getAbilities().instabuild && !sp.hasPermissions(2)) return InteractionResultHolder.fail(stack);
            int n = DenBuilder.build(sl, sp.blockPosition());
            sp.displayClientMessage(n < 0 ? Component.translatable("message.alekseyshordes.den_nofloor")
                    : Component.translatable("message.alekseyshordes.den_built", n), false);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyshordes.den").withStyle(ChatFormatting.GRAY));
    }
}
