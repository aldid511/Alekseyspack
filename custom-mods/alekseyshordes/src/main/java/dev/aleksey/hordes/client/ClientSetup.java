package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.loot.LootRegistry;
import dev.aleksey.hordes.loot.ScrapBlocks;
import java.util.List;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    /** The see-through parts of the rusted ruin blocks, as vanilla draws its own. */
    @SubscribeEvent
    @SuppressWarnings("deprecation")
    public static void layers(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var b : List.of(ScrapBlocks.IRON_BARS, ScrapBlocks.CHAIN, ScrapBlocks.HOPPER))
                ItemBlockRenderTypes.setRenderLayer(b.get(), RenderType.cutoutMipped());
            for (var b : List.of(ScrapBlocks.IRON_DOOR, ScrapBlocks.IRON_TRAPDOOR, ScrapBlocks.WIRE))
                ItemBlockRenderTypes.setRenderLayer(b.get(), RenderType.cutout());
        });
    }

    @SubscribeEvent
    public static void colours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null
                ? BiomeColors.getAverageWaterColor(level, pos) : 0x3F76E4, ScrapBlocks.CAULDRON.get());
        event.register((state, level, pos, tint) -> 0x4B0000, ScrapBlocks.WIRE.get()); // unpowered redstone
    }

    @SubscribeEvent
    public static void screens(RegisterMenuScreensEvent event) {
        LootRegistry.MENUS.forEach(type -> event.register(type.get(), LootScreen::new));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GRAVEWARDEN.get(), GravewardenRenderer::new);
        event.registerEntityRenderer(ModEntities.CEMENT_PALLET.get(), CementPalletRenderer::new);
        event.registerEntityRenderer(ModEntities.FRAG_GRENADE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.BLIGHTED_WALKER.get(), ctx -> new BlightedRenderer(ctx, "blighted_walker", 0.5f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_RUNNER.get(), ctx -> new BlightedRenderer(ctx, "blighted_runner", 0.45f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_BRUTE.get(), ctx -> new BlightedRenderer(ctx, "blighted_brute", 0.9f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_ARMORED.get(), ctx -> new BlightedRenderer(ctx, "blighted_armored", 0.52f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_MINER.get(), ctx -> new BlightedRenderer(ctx, "blighted_miner", 0.48f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_SPITTER.get(), ctx -> new BlightedRenderer(ctx, "blighted_spitter", 0.48f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_BLOATER.get(), ctx -> new BlightedRenderer(ctx, "blighted_bloater", 0.76f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_SCREAMER.get(), ctx -> new BlightedRenderer(ctx, "blighted_screamer", 0.40f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_CAPTAIN.get(), ctx -> new BlightedRenderer(ctx, "blighted_captain", 0.48f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_JUGGERNAUT.get(), ctx -> new BlightedRenderer(ctx, "blighted_juggernaut", 1.1f));
        event.registerEntityRenderer(ModEntities.BLIGHTED_STEED.get(), ctx -> new BlightedRenderer(ctx, "blighted_steed", 1.1f));
        event.registerEntityRenderer(ModEntities.OUTRIDER.get(), OutriderRenderer::new);
        event.registerEntityRenderer(ModEntities.PARCHED_WALKER.get(), ctx -> new BlightedRenderer(ctx, "parched_walker", 0.5f));
        event.registerEntityRenderer(ModEntities.TATTERED_WALKER.get(), ctx -> new BlightedRenderer(ctx, "tattered_walker", 0.5f));
        event.registerEntityRenderer(ModEntities.FROSTBITTEN_WALKER.get(), ctx -> new BlightedRenderer(ctx, "frostbitten_walker", 0.5f));
        event.registerEntityRenderer(ModEntities.SODDEN_WALKER.get(), ctx -> new BlightedRenderer(ctx, "sodden_walker", 0.5f));
        event.registerEntityRenderer(ModEntities.REGULAR_WALKER.get(), ctx -> new BlightedRenderer(ctx, "regular_walker", 0.5f));
        event.registerEntityRenderer(ModEntities.REGULAR_RUNNER.get(), ctx -> new BlightedRenderer(ctx, "regular_runner", 0.45f));
        event.registerEntityRenderer(ModEntities.REGULAR_BRUTE.get(), ctx -> new BlightedRenderer(ctx, "regular_brute", 0.9f));
        event.registerEntityRenderer(ModEntities.REGULAR_SCREAMER.get(), ctx -> new BlightedRenderer(ctx, "regular_screamer", 0.45f));
    }
}
