package dev.aleksey.hordes.gear;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;

/** Military armor piece with an H tier (1-5). The tier shows in the tooltip. */
public class MilitaryArmorItem extends ArmorItem {
    private final int tier;

    public MilitaryArmorItem(Holder<ArmorMaterial> material, Type type, int tier, Properties props) {
        super(material, type, props);
        this.tier = tier;
    }

    public int tier() { return tier; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Tier H" + tier).withStyle(ChatFormatting.GOLD));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
