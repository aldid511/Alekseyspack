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
        var reg = level.registryAccess();
        List<String> armor = Kits.armor(tier);
        for (int i = 0; i < 4; i++) {
            ItemStack a = Kits.parse(reg, armor.get(i), 1);
            if (a.isEmpty()) continue;
            ItemStack old = sp.getItemBySlot(SLOTS[i]).copy();
            sp.setItemSlot(SLOTS[i], a);
            if (!old.isEmpty()) give(sp, old);
        }
        for (Object[] e : Kits.items(tier)) {
            int left = (Integer) e[1];
            ItemStack proto = Kits.parse(reg, (String) e[0], 1);
            if (proto.isEmpty()) continue;
            int max = proto.getMaxStackSize();
            while (left > 0) {
                int n = Math.min(left, max);
                give(sp, proto.copyWithCount(n));
                left -= n;
            }
        }
        self.shrink(1);
        sp.displayClientMessage(Component.translatable("message.alekseyshordes.kit_equipped", tier), true);
        return InteractionResultHolder.consume(self);
    }

    private static void give(ServerPlayer sp, ItemStack s) {
        if (!sp.getInventory().add(s)) sp.drop(s, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyshordes.kit", tier).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
