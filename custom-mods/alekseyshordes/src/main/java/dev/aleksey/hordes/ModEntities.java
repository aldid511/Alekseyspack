package dev.aleksey.hordes;

import dev.aleksey.hordes.mob.CementPalletEntity;
import dev.aleksey.hordes.mob.DustEffect;
import dev.aleksey.hordes.mob.GravewardenEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Custom horde mobs and their items. */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, AlekseysHordes.MODID);

    /** H3 den boss, about 4 blocks tall. */
    public static final DeferredHolder<EntityType<?>, EntityType<GravewardenEntity>> GRAVEWARDEN = ENTITY_TYPES.register("gravewarden",
            () -> EntityType.Builder.of(GravewardenEntity::new, MobCategory.MONSTER)
                    .sized(2.4f, 4.0f)
                    .eyeHeight(3.2f)
                    .clientTrackingRange(10)
                    .build("gravewarden"));

    /** The Gravewarden's thrown cement pallet. */
    public static final DeferredHolder<EntityType<?>, EntityType<CementPalletEntity>> CEMENT_PALLET = ENTITY_TYPES.register("cement_pallet",
            () -> EntityType.Builder.<CementPalletEntity>of(CementPalletEntity::new, MobCategory.MISC)
                    .sized(1.4f, 1.2f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("cement_pallet"));

    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, AlekseysHordes.MODID);

    /** Cement dust: grey fog while it lasts. */
    public static final DeferredHolder<MobEffect, DustEffect> DUST = MOB_EFFECTS.register("dust", DustEffect::new);

    public static final DeferredItem<DeferredSpawnEggItem> GRAVEWARDEN_SPAWN_EGG = ModRegistry.ITEMS.register("gravewarden_spawn_egg",
            () -> new DeferredSpawnEggItem(GRAVEWARDEN, 0x9c8c6a, 0xe8641e, new Item.Properties()));

    /** Trophy dropped by the Gravewarden. */
    public static final DeferredItem<Item> GRAVEWARDEN_HEART = ModRegistry.ITEMS.registerSimpleItem("gravewarden_heart",
            new Item.Properties().rarity(Rarity.EPIC).stacksTo(16).fireResistant());

    private ModEntities() {}

    static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        MOB_EFFECTS.register(modBus);
        modBus.addListener(ModEntities::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GRAVEWARDEN.get(), GravewardenEntity.createAttributes().build());
    }
}
