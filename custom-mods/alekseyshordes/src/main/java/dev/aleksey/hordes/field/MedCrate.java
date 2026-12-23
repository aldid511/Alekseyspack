package dev.aleksey.hordes.field;

import dev.aleksey.hordes.ModRegistry;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Medicine crates, packed on a Create line and fed to a field hospital. A crate holds fewer doses than the medicines
 * that went in: that is the price of being treated automatically. Recipes: scripts/gen-med-recipes.py.
 */
public enum MedCrate {
    /** Bleeding and small wounds. */
    BANDAGE("bandage_crate", 16),
    /** Zombie infection, infected wounds, fever, poison. */
    ANTIBIOTIC("antibiotic_crate", 16),
    /** Broken bones, blacked-out limbs, deep wounds. */
    TRAUMA("trauma_crate", 16),
    /** Big instant heal for someone about to die. */
    STIM("stim_crate", 8),
    /** Everything at once; also stands in for a crate that has run out. */
    FULL_CURE("full_cure_crate", 4);

    public static final Map<MedCrate, DeferredItem<Item>> ITEMS = new EnumMap<>(MedCrate.class);

    static {
        for (MedCrate c : values()) {
            ITEMS.put(c, ModRegistry.ITEMS.register(c.id, () -> new CrateItem(c, new Item.Properties().stacksTo(8))));
        }
    }

    public final String id;
    public final int doses;

    MedCrate(String id, int doses) {
        this.id = id;
        this.doses = doses;
    }

    /** Called from ModRegistry before the registries are attached to the mod bus. */
    public static void init() {}

    private static final class CrateItem extends Item {
        private final MedCrate crate;

        CrateItem(MedCrate crate, Properties props) {
            super(props);
            this.crate = crate;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("tooltip.alekseyshordes." + crate.id).withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("tooltip.alekseyshordes.crate_doses", crate.doses).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** The crate this item is, or null. */
    static MedCrate of(ItemStack stack) { return stack.getItem() instanceof CrateItem i ? i.crate : null; }
}
