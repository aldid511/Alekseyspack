package dev.aleksey.hordes;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Aleksey's Hordes: the custom systems of the horde pack.
 * Phase 1: Home Block, refractories R1-R7, repair, and the team lose condition.
 */
@Mod(AlekseysHordes.MODID)
public class AlekseysHordes {
    public static final String MODID = "alekseyshordes";

    public AlekseysHordes(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, WorldConfig.SPEC, "alekseyshordes-world-walkers.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, dev.aleksey.hordes.director.DirectorConfig.SPEC, "alekseyshordes-director.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, dev.aleksey.hordes.loot.LootConfig.SPEC, "alekseyshordes-loot.toml");
        dev.aleksey.survival.SurvivalHooks.set(new dev.aleksey.hordes.survival.BodyHooks());
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, dev.aleksey.hordes.explosive.ExplosivesConfig.SPEC, "alekseyshordes-explosives.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, dev.aleksey.hordes.melee.MeleeConfig.SPEC, "alekseyshordes-melee.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, dev.aleksey.hordes.hotzone.HotZoneConfig.SPEC, "alekseyshordes-hotzones.toml");
        ModRegistry.register(modBus);
        dev.aleksey.hordes.melee.Weapon.register(modBus);
        // The block HP line on The One Probe's popup. The class is only loaded when the mod is there.
        modBus.addListener((net.neoforged.fml.event.lifecycle.InterModEnqueueEvent e) -> {
            if (net.neoforged.fml.ModList.get().isLoaded("theoneprobe"))
                net.neoforged.fml.InterModComms.sendTo("theoneprobe", "getTheOneProbe", () -> new dev.aleksey.hordes.compat.top.BlockHpProbe());
        });
        ModEntities.register(modBus);
        dev.aleksey.hordes.den.DenSites.register(modBus);
        dev.aleksey.hordes.landmark.GroundedPoolElement.register(modBus);
        dev.aleksey.hordes.landmark.LandmarkStructure.register(modBus);
        dev.aleksey.hordes.landmark.CityStructure.register(modBus);
        dev.aleksey.hordes.landmark.CityPlacement.register(modBus);
        dev.aleksey.hordes.atlanta.AtlantaGenerator.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
