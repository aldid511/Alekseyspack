package dev.aleksey.survival.med;

import dev.aleksey.survival.AlekseysSurvival;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.UseAnim;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Medicines, things to calm down with, and the parts they are made of. Recipes and loot live in the horde mod (scripts/gen-med-recipes.py). */
public final class MedItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlekseysSurvival.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AlekseysSurvival.MODID);

    public static final Map<Med, DeferredItem<MedItem>> MEDS = new EnumMap<>(Med.class);
    /** Everything that is not a medicine, in tab order. */
    public static final List<DeferredItem<? extends Item>> OTHERS = new ArrayList<>();

    static {
        for (Med med : Med.values()) {
            Rarity rarity = med.tier >= 5 ? Rarity.EPIC : med.tier == 4 ? Rarity.RARE : med.tier >= 2 ? Rarity.UNCOMMON : Rarity.COMMON;
            MEDS.put(med, ITEMS.register(med.id, () -> new MedItem(med, new Item.Properties().stacksTo(16).rarity(rarity))));
            moved(med.id);
        }
        OTHERS.add(ITEMS.register("cigarette", () -> new RelaxItem(new Item.Properties().stacksTo(20), 3, 40, UseAnim.EAT, null)));
        OTHERS.add(ITEMS.register("packaged_cigarette", () -> new RelaxItem(new Item.Properties().stacksTo(20), 6, 40, UseAnim.EAT, null)));
        OTHERS.add(ITEMS.register("vodka", () -> new RelaxItem(new Item.Properties().stacksTo(8), 6, 32, UseAnim.DRINK,
                () -> new MobEffectInstance(MobEffects.CONFUSION, 200, 0))));
        for (String id : List.of("syringe", "medical_alcohol", "auto_injector", "antiviral_compound", "bone_compound")) {
            OTHERS.add(ITEMS.registerSimpleItem(id, new Item.Properties()));
        }
        for (DeferredItem<? extends Item> item : OTHERS) moved(item.getId().getPath());
        // Create's half-finished item for every medicine assembly line; not in the tab
        ITEMS.registerSimpleItem("unfinished_med", new Item.Properties().stacksTo(1));
        TABS.register("medicine", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.alekseyssurvival"))
                .icon(() -> MEDS.get(Med.MEDKIT).get().getDefaultInstance())
                .displayItems((params, out) -> {
                    MEDS.values().forEach(i -> out.accept(i.get()));
                    OTHERS.forEach(i -> out.accept(i.get()));
                }).build());
    }

    private MedItems() {}

    /** Items from worlds before this mod: these were Triage's, or the horde mod's. */
    private static void moved(String path) {
        for (String old : List.of("triage", "alekseyshordes")) {
            ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(old, path), AlekseysSurvival.id(path));
        }
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
