package dev.aleksey.hordes.med;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.stress.StressItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.UseAnim;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Registers the pack's own meds and the parts they are made from. Recipes: scripts/gen-med-recipes.py. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class MedItems {
    /**
     * Triage's medicines that treat something under this pack's Triage config. The rest answer ailments that are
     * switched off (organs, clots, psychosis, poisoning, ...), so they are left out of the tab and have no recipe.
     */
    public static final List<String> TRIAGE = List.of("bandage", "tourniquet", "splint", "antiseptic", "painkillers",
            "antibiotics", "morphine", "saline", "medkit", "surgical_kit");

    public static final Map<HordeMed, DeferredItem<MedItem>> MEDS = new EnumMap<>(HordeMed.class);
    /** Ingredients: used only in recipes. */
    public static final List<DeferredItem<Item>> PARTS = new ArrayList<>();
    /** Bred tobacco, machine rolled: twice the relief of a hand-rolled one and no sting. */
    public static final DeferredItem<StressItem> PACKAGED_CIGARETTE = ModRegistry.ITEMS.register("packaged_cigarette",
            () -> new StressItem(new Item.Properties().stacksTo(20), 20f, 40, UseAnim.EAT, null));

    static {
        for (HordeMed med : HordeMed.values()) {
            Rarity rarity = med.tier >= 5 ? Rarity.EPIC : med.tier == 4 ? Rarity.RARE : med.tier >= 2 ? Rarity.UNCOMMON : Rarity.COMMON;
            MEDS.put(med, ModRegistry.ITEMS.register(med.id, () -> new MedItem(med, new Item.Properties().stacksTo(16).rarity(rarity))));
        }
        for (String id : List.of("syringe", "medical_alcohol", "auto_injector", "antiviral_compound", "bone_compound")) {
            PARTS.add(ModRegistry.ITEMS.registerSimpleItem(id, new Item.Properties()));
        }
        // Create's half-finished item for every med assembly line; not in the tab
        ModRegistry.ITEMS.registerSimpleItem("unfinished_med", new Item.Properties().stacksTo(1));
    }

    private MedItems() {}

    /** Called from ModRegistry before the registries are attached to the mod bus. */
    public static void init() {}

    /** Says what each Triage medicine is for, in the same words as the pack's own. */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var key = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (!key.getNamespace().equals("triage") || !TRIAGE.contains(key.getPath())) return;
        event.getToolTip().add(Component.translatable("tooltip.alekseyshordes.med." + key.getPath()).withStyle(ChatFormatting.GRAY));
    }
}
