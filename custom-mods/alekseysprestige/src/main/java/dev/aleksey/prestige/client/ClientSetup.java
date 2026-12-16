package dev.aleksey.prestige.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.aleksey.prestige.AlekseysPrestige;
import dev.aleksey.prestige.net.PrestigeSyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Client wiring: the HUD bar, a key to open the window (P), and a clickable red button on the
 * inventory screen. In-game there is no mouse, so the HUD button is only a picture; the inventory
 * screen shows the real one in the same spot, and hovering the bar there shows the XP.
 */
public final class ClientSetup {
    private ClientSetup() {}

    public static final KeyMapping OPEN_KEY = new KeyMapping("key.alekseysprestige.open",
            InputConstants.KEY_P, "key.categories.alekseysprestige");

    private static final PrestigeUi.Bar HUD_BAR = new PrestigeUi.Bar();

    @EventBusSubscriber(modid = AlekseysPrestige.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(OPEN_KEY);
        }

        @SubscribeEvent
        public static void registerLayers(RegisterGuiLayersEvent event) {
            event.registerAboveAll(AlekseysPrestige.id("prestige_bar"), ClientSetup::renderHud);
        }
    }

    @EventBusSubscriber(modid = AlekseysPrestige.MODID, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN_KEY.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new PrestigeScreen());
            }
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            PrestigeState.clear();
        }

        @SubscribeEvent
        public static void onInventoryInit(ScreenEvent.Init.Post event) {
            if (!(event.getScreen() instanceof InventoryScreen)) return;
            Minecraft mc = Minecraft.getInstance();
            String rank = rankText();
            int[] r = PrestigeUi.hudButtonRect(mc.font, event.getScreen().width, rank);
            event.addListener(new PrestigeUi.RedButton(r[0], r[1], r[2], r[3],
                    Component.translatable("gui.alekseysprestige.button"), mc.font, 0.8f,
                    b -> mc.setScreen(new PrestigeScreen())));
        }

        @SubscribeEvent
        public static void onScreenRender(ScreenEvent.Render.Post event) {
            if (!(event.getScreen() instanceof InventoryScreen)) return;
            Minecraft mc = Minecraft.getInstance();
            int sw = event.getScreen().width;
            int x = PrestigeUi.hudBarX(sw);
            int w = PrestigeUi.hudBarWidth(sw);
            int y = PrestigeUi.HUD_BAR_TOP;
            int h = PrestigeUi.HUD_BAR_HEIGHT;
            int mx = event.getMouseX();
            int my = event.getMouseY();
            if (mx >= x && mx < x + w && my >= y && my < y + h) {
                PrestigeSyncPayload s = PrestigeState.get();
                event.getGuiGraphics().renderTooltip(mc.font,
                        Component.translatable("gui.alekseysprestige.hover_xp", s.xp(), s.xpNeeded()), mx, my);
            }
        }
    }

    private static String rankText() {
        return Component.translatable("gui.alekseysprestige.rank", PrestigeState.get().rank()).getString();
    }

    private static void renderHud(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.player == null) return;
        int sw = g.guiWidth();
        int x = PrestigeUi.hudBarX(sw);
        int w = PrestigeUi.hudBarWidth(sw);
        HUD_BAR.draw(g, x, PrestigeUi.HUD_BAR_TOP, w, PrestigeUi.HUD_BAR_HEIGHT, PrestigeState.fraction());

        String rank = rankText();
        int textY = PrestigeUi.HUD_BAR_TOP + PrestigeUi.HUD_BAR_HEIGHT + 6;
        g.pose().pushPose();
        g.pose().translate(x, textY, 0);
        g.pose().scale(0.8f, 0.8f, 1f);
        g.drawString(mc.font, rank, 0, 0, 0xFFFFFFFF, true);
        g.pose().popPose();

        int[] r = PrestigeUi.hudButtonRect(mc.font, sw, rank);
        PrestigeUi.drawRedButton(g, r[0], r[1], r[2], r[3], false, true,
                Component.translatable("gui.alekseysprestige.button"), mc.font, 0.8f);
    }
}
