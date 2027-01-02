package dev.aleksey.survival.client;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.gear.Carry;
import dev.aleksey.survival.gear.PlateItem;
import dev.aleksey.survival.gear.WearItem;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Under every item: what the stack weighs, and the room it takes in a rig or backpack. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID, value = Dist.CLIENT)
public final class CarryTip {
    private static final String KEY = "tooltip.alekseyssurvival.carry.";

    private CarryTip() {}

    @SubscribeEvent
    public static void add(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (event.getEntity() == null || stack.isEmpty() || !SurvivalConfig.WEIGHT_SHOWN.get()) return;
        // clothes and plates have said their weight already
        if (!(stack.getItem() instanceof WearItem || stack.getItem() instanceof PlateItem)) line(event, "kg", number(Carry.kg(stack)));
        Carry c = Carry.of(stack);
        if (SurvivalHooks.get().longGun(stack)) line(event, "rifle");
        else if (c.width() * c.height() > 1) line(event, c.width() == c.height() ? "size" : "size_turns", c.width(), c.height());
        if (Carry.most(stack) < stack.getMaxStackSize()) line(event, "most", Carry.most(stack));
    }

    private static String number(float kg) { return String.format(Locale.ROOT, kg < 0.995f ? "%.2f" : "%.1f", Math.max(0.01f, kg)); }

    private static void line(ItemTooltipEvent event, String key, Object... args) {
        event.getToolTip().add(Component.translatable(KEY + key, args).withStyle(ChatFormatting.DARK_GRAY));
    }
}
