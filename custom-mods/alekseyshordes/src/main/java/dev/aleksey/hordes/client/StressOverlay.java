package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.hud.HudState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Stress bar (bottom left) and a small camera sway at high stress (WorldConfig, [stress_meter]). */
public final class StressOverlay {
    private StressOverlay() {}

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Mod {
        @SubscribeEvent
        public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(AlekseysHordes.id("stress"), StressOverlay::render);
        }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void sway(ViewportEvent.ComputeCameraAngles event) {
            int s = HudState.stress();
            int from = WorldConfig.STRESS_SWAY_FROM.get();
            if (s < from) return;
            double t = System.currentTimeMillis() / 700.0;
            float amp = (s - from + 5) / (105f - from) * WorldConfig.STRESS_SWAY.get().floatValue();
            event.setYaw(event.getYaw() + (float) Math.sin(t) * amp);
            event.setPitch(event.getPitch() + (float) Math.cos(t * 1.3) * amp * 0.6f);
        }
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isCreative() || mc.getDebugOverlay().showDebugScreen()) return;
        int s = HudState.stress();
        if (s <= 0) return; // stress is off (or fully calm): no bar
        int x = 4, y = g.guiHeight() - 30, w = 80;
        g.drawString(mc.font, "Stress", x, y - 10, 0xFFE0E0E0, true);
        g.fill(x, y, x + w, y + 5, 0xFF333333);
        int color = s < 40 ? 0xFF55FF55 : s < 70 ? 0xFFFFFF55 : 0xFFFF5555;
        g.fill(x, y, x + Math.round(w * s / 100f), y + 5, color);
    }
}
