package dev.aleksey.prestige;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Aleksey's Prestige: the prestige loop of the tech pack.
 * Phase 1: per-player prestige XP, rank and points (saved on the server, synced to the client),
 * the HUD bar, and the prestige window. Everything is stored on the server by player UUID, and the
 * client only displays it, so singleplayer and dedicated servers run the same code.
 */
@Mod(AlekseysPrestige.MODID)
public class AlekseysPrestige {
    public static final String MODID = "alekseysprestige";

    public AlekseysPrestige(IEventBus modBus) {
        // Everything else registers itself through @EventBusSubscriber classes.
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
