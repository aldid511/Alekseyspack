package dev.aleksey.survival.food;

import dev.aleksey.survival.AlekseysSurvival;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Canned food, and what a good meal does for your spirits: golden hearts that fade. They never mend a part of the body. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Foods {
    /** Never motivating, however filling (data/alekseyssurvival/tags/item/plain_food). */
    private static final TagKey<Item> PLAIN = TagKey.create(Registries.ITEM, AlekseysSurvival.id("plain_food"));
    private static final int MINUTE = 1200, GOOD = 8, GREAT = 14;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlekseysSurvival.MODID);
    public static final List<DeferredItem<CanItem>> CANS = List.of(can("canned_beans", 6, 0.5f), can("canned_soup", 6, 0.7f), can("canned_meat", 8, 0.7f), can("canned_peaches", 4, 0.4f));

    private Foods() {}

    private static DeferredItem<CanItem> can(String id, int nutrition, float saturation) {
        return ITEMS.register(id, () -> new CanItem(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build())));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) CANS.forEach(e::accept);
        });
    }

    /** Two golden hearts per level at first; one half heart goes every 30 seconds, and the rest when it ends. */
    public static final class Motivated extends MobEffect {
        public Motivated() {
            super(MobEffectCategory.BENEFICIAL, 0xE8B53A);
            addAttributeModifier(Attributes.MAX_ABSORPTION, AlekseysSurvival.id("motivated"), 4, AttributeModifier.Operation.ADD_VALUE);
        }

        @Override public boolean shouldApplyEffectTickThisTick(int left, int level) { return left % 600 == 0; }

        @Override
        public boolean applyEffectTick(LivingEntity who, int level) {
            who.setAbsorptionAmount(Math.max(0, who.getAbsorptionAmount() - 1));
            return true;
        }

        @Override
        public void onEffectStarted(LivingEntity who, int level) {
            super.onEffectStarted(who, level);
            who.setAbsorptionAmount(Math.max(who.getAbsorptionAmount(), 4 * (level + 1)));
        }
    }

    /** 0 = nothing special, 1 = a good meal, 2 = a feast. */
    public static int quality(ItemStack food) {
        FoodProperties f = food.get(net.minecraft.core.component.DataComponents.FOOD);
        return f == null || food.getItem() instanceof CanItem || food.is(PLAIN) || f.nutrition() < GOOD ? 0 : f.nutrition() < GREAT ? 1 : 2;
    }

    @SubscribeEvent
    public static void eaten(LivingEntityUseItemEvent.Finish event) {
        int quality = quality(event.getItem());
        if (quality > 0 && event.getEntity() instanceof ServerPlayer p) p.addEffect(new MobEffectInstance(AlekseysSurvival.MOTIVATED, (quality == 1 ? 4 : 6) * MINUTE + 1, quality - 1, false, false, true));
    }
}
