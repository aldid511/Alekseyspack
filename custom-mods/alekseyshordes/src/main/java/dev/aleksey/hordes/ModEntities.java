package dev.aleksey.hordes;

import dev.aleksey.hordes.mob.BlightedKind;
import dev.aleksey.hordes.mob.BlightedZombie;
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

    public static final DeferredHolder<EntityType<?>, EntityType<dev.aleksey.hordes.explosive.FragGrenade>> FRAG_GRENADE = ENTITY_TYPES.register("frag_grenade",
            () -> EntityType.Builder.<dev.aleksey.hordes.explosive.FragGrenade>of(dev.aleksey.hordes.explosive.FragGrenade::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .build("frag_grenade"));

    /** The Gravewarden's thrown cement pallet. */
    public static final DeferredHolder<EntityType<?>, EntityType<CementPalletEntity>> CEMENT_PALLET = ENTITY_TYPES.register("cement_pallet",
            () -> EntityType.Builder.<CementPalletEntity>of(CementPalletEntity::new, MobCategory.MISC)
                    .sized(1.4f, 1.2f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("cement_pallet"));

    /** Blighted horde zombies (GeckoLib models from tools/mob-models, stats in BlightedKind). */
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_WALKER = blighted(BlightedKind.WALKER, 0.6f, 1.95f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_RUNNER = blighted(BlightedKind.RUNNER, 0.6f, 1.95f, 1.6f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_BRUTE = blighted(BlightedKind.BRUTE, 1.4f, 2.2f, 1.85f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_ARMORED = blighted(BlightedKind.ARMORED, 0.7f, 1.95f, 1.8f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_MINER = blighted(BlightedKind.MINER, 0.6f, 1.95f, 1.8f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_SPITTER = blighted(BlightedKind.SPITTER, 0.6f, 1.9f, 1.45f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_BLOATER = blighted(BlightedKind.BLOATER, 0.7f, 1.8f, 1.6f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_SCREAMER = blighted(BlightedKind.SCREAMER, 0.6f, 2.45f, 2.2f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_CAPTAIN = blighted(BlightedKind.CAPTAIN, 0.6f, 1.95f, 1.85f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_JUGGERNAUT = blighted(BlightedKind.JUGGERNAUT, 1.6f, 2.2f, 1.95f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> BLIGHTED_STEED = blighted(BlightedKind.STEED, 1.6f, 2.75f, 2.65f);

    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> PARCHED_WALKER = blighted(BlightedKind.PARCHED, 0.6f, 1.95f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> TATTERED_WALKER = blighted(BlightedKind.TATTERED, 0.6f, 1.95f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> FROSTBITTEN_WALKER = blighted(BlightedKind.FROSTBITTEN, 0.6f, 1.95f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> SODDEN_WALKER = blighted(BlightedKind.SODDEN, 0.6f, 1.95f, 1.7f);

    /** The miniboss of a hot zone's arena. Never saved: its arena makes a new one. */
    public static final DeferredHolder<EntityType<?>, EntityType<dev.aleksey.hordes.hotzone.arena.OutriderEntity>> OUTRIDER = ENTITY_TYPES.register("outrider",
            () -> EntityType.Builder.<dev.aleksey.hordes.hotzone.arena.OutriderEntity>of(dev.aleksey.hordes.hotzone.arena.OutriderEntity::new, MobCategory.MONSTER)
                    .sized(1.9f, 3.3f)
                    .eyeHeight(3.1f)
                    .clientTrackingRange(8)
                    .noSave()
                    .build("outrider"));

    /** The regular infected: the normal zombies of the world and the bulk of a horde. */
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> REGULAR_WALKER = blighted(BlightedKind.REGULAR_WALKER, 0.6f, 1.95f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> REGULAR_RUNNER = blighted(BlightedKind.REGULAR_RUNNER, 0.6f, 1.95f, 1.6f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> REGULAR_BRUTE = blighted(BlightedKind.REGULAR_BRUTE, 1.4f, 2.2f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> REGULAR_SCREAMER = blighted(BlightedKind.REGULAR_SCREAMER, 0.6f, 1.95f, 1.7f);

    // Collision boxes (w, h, eye). Keep human-sized mobs at 1.95 or less and well under 1.0 wide (the bloater at 0.95
    // jammed at the mouth of gaps), or they stop fitting 2-high, 1-wide gaps. What can be shot is larger: see mob.HitShape. Eye height sets TaCZ's headshot band.
    private static DeferredHolder<EntityType<?>, EntityType<BlightedZombie>> blighted(BlightedKind kind, float w, float h, float eye) {
        return ENTITY_TYPES.register(kind.id, () -> EntityType.Builder.<BlightedZombie>of((type, level) -> new BlightedZombie(type, level, kind), MobCategory.MONSTER)
                .sized(w, h)
                .eyeHeight(eye)
                .clientTrackingRange(8)
                .build(kind.id));
    }

    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, AlekseysHordes.MODID);

    /** Cement dust: grey fog while it lasts. */
    public static final DeferredHolder<MobEffect, DustEffect> DUST = MOB_EFFECTS.register("dust", DustEffect::new);

    public static final DeferredItem<DeferredSpawnEggItem> GRAVEWARDEN_SPAWN_EGG = ModRegistry.ITEMS.register("gravewarden_spawn_egg",
            () -> new DeferredSpawnEggItem(GRAVEWARDEN, 0x9c8c6a, 0xe8641e, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_WALKER_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_walker_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_WALKER, 0x8b877b, 0xe8641e, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_RUNNER_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_runner_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_RUNNER, 0x2a2b2e, 0xffb020, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_BRUTE_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_brute_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_BRUTE, 0x45503a, 0xd8d0b0, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_ARMORED_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_armored_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_ARMORED, 0x6b6443, 0x9c7a26, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_MINER_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_miner_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_MINER, 0xa99c5e, 0xd8b628, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_SPITTER_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_spitter_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_SPITTER, 0x45503a, 0xb8ff3a, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_BLOATER_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_bloater_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_BLOATER, 0xb0a46a, 0xe8641e, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_SCREAMER_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_screamer_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_SCREAMER, 0xbab5a8, 0xb02010, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_CAPTAIN_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_captain_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_CAPTAIN, 0x3d4a2c, 0xb08a2e, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_JUGGERNAUT_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_juggernaut_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_JUGGERNAUT, 0x2c2f33, 0xff5a1e, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BLIGHTED_STEED_SPAWN_EGG = ModRegistry.ITEMS.register("blighted_steed_spawn_egg",
            () -> new DeferredSpawnEggItem(BLIGHTED_STEED, 0x5d5a50, 0xff3a12, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> PARCHED_WALKER_SPAWN_EGG = ModRegistry.ITEMS.register("parched_walker_spawn_egg",
            () -> new DeferredSpawnEggItem(PARCHED_WALKER, 0x8b7b5c, 0xffa21a, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> TATTERED_WALKER_SPAWN_EGG = ModRegistry.ITEMS.register("tattered_walker_spawn_egg",
            () -> new DeferredSpawnEggItem(TATTERED_WALKER, 0x76806a, 0xc8e6a0, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> FROSTBITTEN_WALKER_SPAWN_EGG = ModRegistry.ITEMS.register("frostbitten_walker_spawn_egg",
            () -> new DeferredSpawnEggItem(FROSTBITTEN_WALKER, 0x7d8c92, 0x9ee4ff, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SODDEN_WALKER_SPAWN_EGG = ModRegistry.ITEMS.register("sodden_walker_spawn_egg",
            () -> new DeferredSpawnEggItem(SODDEN_WALKER, 0x5c6e52, 0x5affc8, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> REGULAR_WALKER_SPAWN_EGG = ModRegistry.ITEMS.register("regular_walker_spawn_egg",
            () -> new DeferredSpawnEggItem(REGULAR_WALKER, 0x6f7a80, 0x4a2020, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> REGULAR_RUNNER_SPAWN_EGG = ModRegistry.ITEMS.register("regular_runner_spawn_egg",
            () -> new DeferredSpawnEggItem(REGULAR_RUNNER, 0x5a6066, 0x8c1f1f, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> REGULAR_BRUTE_SPAWN_EGG = ModRegistry.ITEMS.register("regular_brute_spawn_egg",
            () -> new DeferredSpawnEggItem(REGULAR_BRUTE, 0x596065, 0x3a2a1e, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> REGULAR_SCREAMER_SPAWN_EGG = ModRegistry.ITEMS.register("regular_screamer_spawn_egg",
            () -> new DeferredSpawnEggItem(REGULAR_SCREAMER, 0x1f2c52, 0xb9c0c4, new Item.Properties()));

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
        event.put(BLIGHTED_WALKER.get(), BlightedKind.WALKER.attributes().build());
        event.put(BLIGHTED_RUNNER.get(), BlightedKind.RUNNER.attributes().build());
        event.put(BLIGHTED_BRUTE.get(), BlightedKind.BRUTE.attributes().build());
        event.put(BLIGHTED_ARMORED.get(), BlightedKind.ARMORED.attributes().build());
        event.put(BLIGHTED_MINER.get(), BlightedKind.MINER.attributes().build());
        event.put(BLIGHTED_SPITTER.get(), BlightedKind.SPITTER.attributes().build());
        event.put(BLIGHTED_BLOATER.get(), BlightedKind.BLOATER.attributes().build());
        event.put(BLIGHTED_SCREAMER.get(), BlightedKind.SCREAMER.attributes().build());
        event.put(BLIGHTED_CAPTAIN.get(), BlightedKind.CAPTAIN.attributes().build());
        event.put(BLIGHTED_JUGGERNAUT.get(), BlightedKind.JUGGERNAUT.attributes().build());
        event.put(BLIGHTED_STEED.get(), BlightedKind.STEED.attributes().build());
        event.put(OUTRIDER.get(), dev.aleksey.hordes.hotzone.arena.OutriderEntity.createAttributes().build());
        event.put(PARCHED_WALKER.get(), BlightedKind.PARCHED.attributes().build());
        event.put(TATTERED_WALKER.get(), BlightedKind.TATTERED.attributes().build());
        event.put(FROSTBITTEN_WALKER.get(), BlightedKind.FROSTBITTEN.attributes().build());
        event.put(SODDEN_WALKER.get(), BlightedKind.SODDEN.attributes().build());
        event.put(REGULAR_WALKER.get(), BlightedKind.REGULAR_WALKER.attributes().build());
        event.put(REGULAR_RUNNER.get(), BlightedKind.REGULAR_RUNNER.attributes().build());
        event.put(REGULAR_BRUTE.get(), BlightedKind.REGULAR_BRUTE.attributes().build());
        event.put(REGULAR_SCREAMER.get(), BlightedKind.REGULAR_SCREAMER.attributes().build());
    }
}
