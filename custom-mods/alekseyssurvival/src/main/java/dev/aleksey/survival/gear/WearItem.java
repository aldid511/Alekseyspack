package dev.aleksey.survival.gear;

import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** One piece of clothing or armor or a backpack ({@link Wear}). Right-click puts it on, in exchange for what you wear there. */
public class WearItem extends Item implements Carrier {
    public final Wear wear;

    public WearItem(Wear wear, Properties props) {
        super(props);
        this.wear = wear;
    }

    @Override public int gridWidth() { return wear.gridWidth; }
    @Override public int gridHeight() { return wear.gridHeight; }
    @Override public int rifleSlots() { return wear.rifles; }

    @Override
    public @Nullable EquipmentSlot getEquipmentSlot(ItemStack stack) { return wear.place.vanilla; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide) {
            ItemStack old = Worn.swap(player, wear.place, held.copy());
            level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), player.getSoundSource(), 0.8f, 1f);
            return InteractionResultHolder.success(old);
        }
        return InteractionResultHolder.success(held);
    }

    /** Worn out, not gone: it keeps its slots and stops protecting. */
    public static boolean wornOut(ItemStack stack) { return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1; }

    /** The damage it can take without vanishing. */
    static int keepWhole(ItemStack stack, int amount) { return Math.max(0, Math.min(amount, stack.getMaxDamage() - 1 - stack.getDamageValue())); }

    @Override
    public <T extends net.minecraft.world.entity.LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, java.util.function.Consumer<Item> onBroken) {
        return keepWhole(stack, amount);
    }

    /** A plate in the hand goes into a carrier that is clicked with it, in exchange for the one in there. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack held, Slot slot, ClickAction click, Player player, SlotAccess hand) {
        if (!wear.holdsPlate || !(held.getItem() instanceof PlateItem) || !slot.allowModification(player)) return false;
        hand.set(PlateItem.swap(stack, held.copy()));
        slot.setChanged();
        return true;
    }

    /** A filled backpack doesn't go into shulker boxes and the like. */
    @Override public boolean canFitInsideContainerItems() { return wear.place != Place.BACK; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        line(tip, "worn", wear.place.title());
        if (wear.slots > 0) line(tip, "slots", wear.slots);
        if (wear.gridWidth > 0) line(tip, "grid", wear.gridWidth * wear.gridHeight, wear.gridWidth, wear.gridHeight);
        if (wear.rifles > 0) line(tip, "rifles", wear.rifles);
        if (wear.holdsPlate) {
            ItemStack plate = PlateItem.in(stack);
            line(tip, "plate", plate.isEmpty() ? Component.translatable("tooltip.alekseyssurvival.wear.no_plate") : plate.getHoverName());
        }
        int inside = GridContents.of(stack).items().size() + (int) Pockets.stream(stack).count();
        if (inside > 0) line(tip, "inside", inside);
        about(stack, wear, tip, "worn_out");
        if (wear.strips > 0) line(tip, "rips", Rip.strips(stack));
    }

    /** What plates have too. */
    static void about(ItemStack stack, Wear wear, List<Component> tip, String wornOut) {
        if (wear.melee > 0) line(tip, "stops", wear.melee, wear.wounds);
        if (wear.shot > 0) line(tip, "stops_shots", wear.shot);
        if (wear.search > 0) line(tip, "search", wear.search);
        if (wear.speed != 0) line(tip, wear.speed > 0 ? "faster" : "slower", Math.abs(wear.speed));
        if (wornOut(stack)) tip.add(Component.translatable("tooltip.alekseyssurvival.wear." + wornOut).withStyle(ChatFormatting.RED));
        line(tip, "kg", String.format(Locale.ROOT, "%.1f", Carry.kg(stack)));
        tip.add(Component.translatable("tooltip.alekseyssurvival.tier", wear.tier).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void line(List<Component> tip, String key, Object... args) {
        tip.add(Component.translatable("tooltip.alekseyssurvival.wear." + key, args).withStyle(ChatFormatting.GRAY));
    }
}
