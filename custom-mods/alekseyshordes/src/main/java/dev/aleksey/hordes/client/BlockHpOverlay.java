package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.hud.HudState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Hit points of the block you look at, under the crosshair: "Block HP 340 / 400" with a bar that reddens as it breaks. */
public final class BlockHpOverlay {
    private BlockHpOverlay() {}

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Mod {
        @SubscribeEvent
        public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(AlekseysHordes.id("block_hp"), BlockHpOverlay::render);
        }
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        int max = HudState.blockMax();
        if (mc.options.hideGui || mc.player == null || max <= 0) return;
        int left = HudState.blockLeft();
        String text = "Block HP " + left + " / " + max;
        int cx = g.guiWidth() / 2, y = g.guiHeight() / 2 + 14;
        int w = 60;
        g.drawCenteredString(mc.font, text, cx, y, 0xFFE0E0E0);
        g.fill(cx - w / 2, y + 11, cx + w / 2, y + 15, 0xFF333333);
        float f = Math.max(0f, Math.min(1f, left / (float) max));
        int color = f > 0.6f ? 0xFF55FF55 : f > 0.3f ? 0xFFFFFF55 : 0xFFFF5555;
        g.fill(cx - w / 2, y + 11, cx - w / 2 + Math.round(w * f), y + 15, color);
    }
}
