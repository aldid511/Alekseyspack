package dev.aleksey.survival;

import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.gear.Gear;
import dev.aleksey.survival.med.MedItems;
import dev.aleksey.survival.rest.Seat;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Aleksey's Survival: the player's body, medicine, stress and infection. Knows nothing about the horde mod; what it
 * needs from there (light, hordes, armor tiers) comes through {@link SurvivalHooks}.
 */
@Mod(AlekseysSurvival.MODID)
public class AlekseysSurvival {
    public static final String MODID = "alekseyssurvival";

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    /** Everything about one player's body and bars. Saved with the player, fresh after a death. */
    public static final Supplier<AttachmentType<Body>> BODY = ATTACHMENTS.register("body", () -> AttachmentType.serializable(Body::new).build());

    /** From a cigarette, a drink or a hot meal: stress goes down while it lasts (bars.Stress). */
    public static final DeferredHolder<MobEffect, MobEffect> RELAXED = EFFECTS.register("relaxed",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8FBFA8) {});

    /** While your own light reaches you: stress falls and the immune system works harder (bars.Stress). Only a sign; it does nothing itself. */
    public static final DeferredHolder<MobEffect, MobEffect> SAFE_LIGHT = EFFECTS.register("safe_light",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xFFD27A) {});

    /** Too many cigarettes, too much vodka (bars.Habit). */
    public static final DeferredHolder<MobEffect, MobEffect> NICOTINE_SICK = EFFECTS.register("nicotine_sick",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x8A8A5C) {});
    public static final DeferredHolder<MobEffect, MobEffect> DRUNK = EFFECTS.register("drunk",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0xB48AC8) {});

    /** From a good meal: golden hearts that fade (food.Foods). */
    public static final DeferredHolder<MobEffect, MobEffect> MOTIVATED = EFFECTS.register("motivated", dev.aleksey.survival.food.Foods.Motivated::new);

    public static final DeferredHolder<EntityType<?>, EntityType<Seat>> SEAT = ENTITIES.register("seat",
            () -> EntityType.Builder.<Seat>of(Seat::new, MobCategory.MISC).sized(0.05f, 0.05f).noSave().noSummon().fireImmune()
                    .clientTrackingRange(6).build("seat"));

    public AlekseysSurvival(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SurvivalConfig.SPEC, "alekseyssurvival.toml");
        ATTACHMENTS.register(modBus);
        EFFECTS.register(modBus);
        ENTITIES.register(modBus);
        MedItems.register(modBus);
        Gear.register(modBus);
        dev.aleksey.survival.food.Foods.register(modBus);
        dev.aleksey.survival.world.Things.register(modBus);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MODID, path); }
}
