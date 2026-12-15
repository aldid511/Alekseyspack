package dev.aleksey.hordes.kit;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Dev item: right-click to equip armor and fill the inventory with a tier N combat loadout. */
public class KitItem extends Item {
    private static final EquipmentSlot[] SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final int tier;

    public KitItem(int tier, Properties props) {
        super(props);
        this.tier = tier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack self = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(self);
        Kits.apply(sp, tier, true);
        self.shrink(1);
        sp.displayClientMessage(Component.translatable("message.alekseyshordes.kit_equipped", tier), true);
        return InteractionResultHolder.consume(self);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyshordes.kit", tier).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
