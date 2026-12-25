package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.client.scene.SceneOverlay;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.hud.DefenseStatusPayload;
import dev.aleksey.hordes.hud.HudState;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Draws the defense HUD: a panel on the left with a health bar for the Home Block and each placed
 * refractory (unplaced ones are hidden), and a red "under attack" banner at the top of the screen.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DefenseHudOverlay {
    private static final int MIN_WIDTH = 110;
    private static final int GAP = 8;
    private static final int ROW_HEIGHT = 20;
    private static final int BAR_HEIGHT = 5;

    private DefenseHudOverlay() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(AlekseysHordes.id("defense_panel"), DefenseHudOverlay::renderPanel);
        event.registerAboveAll(AlekseysHordes.id("attack_alert"), DefenseHudOverlay::renderAlert);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> HudState.clear());
    }

    private static boolean hidden(Minecraft mc) {
        return mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.player == null;
    }

    private static Component name(String kindId) {
        DefenseKind kind = DefenseKind.byId(kindId);
        return kind == null ? Component.literal(kindId) : Component.translatable("block.alekseyshordes." + kind.blockId());
    }

    private static void renderPanel(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        List<DefenseStatusPayload.Line> lines = HudState.lines();
        if (hidden(mc)) return;
        if (HudState.hordeActive()) {
            int top = lines.isEmpty() ? g.guiHeight() / 2 : Math.max(4, (g.guiHeight() - (lines.size() * ROW_HEIGHT + 4)) / 2);
            int ty = Math.max(4, top - 44);
            int w = Math.max(112, mc.font.width(HudState.hordeNext()) + 4);
            if (!SceneOverlay.coversFace(2, ty - 2, 4 + w, ty + 40)) {
                g.fill(2, ty - 2, 4 + w, ty + 40, 0x80000000);
                g.drawString(mc.font, Component.literal("THE HORDE").withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD), 4, ty, 0xFFFF5555, true);
                g.drawString(mc.font, "Alive: " + HudState.hordeAlive(), 4, ty + 10, 0xFFE0E0E0, true);
                g.drawString(mc.font, "Still to spawn: " + HudState.hordeLeft(), 4, ty + 20, 0xFFAAAAAA, true);
                g.drawString(mc.font, HudState.hordeNext(), 4, ty + 30, 0xFFAAAAAA, true);
            }
        } else if (HudState.hordeDays() >= 0) {
            int days = HudState.hordeDays();
            String when = days == 0 ? "Horde tonight" : days == 1 ? "Horde tomorrow" : "Horde in " + days + " days";
            int top = lines.isEmpty() ? g.guiHeight() / 2 : Math.max(4, (g.guiHeight() - (lines.size() * ROW_HEIGHT + 4)) / 2);
            int ty = Math.max(4, top - 24);
            int right = 8 + Math.max(mc.font.width(when), mc.font.width(HudState.hordeNext()));
            if (!SceneOverlay.coversFace(2, ty - 2, right, ty + 20)) {
                g.fill(2, ty - 2, right, ty + 20, 0x80000000);
                g.drawString(mc.font, when, 4, ty, days <= 1 ? 0xFFFF5555 : 0xFFE0E0E0, true);
                g.drawString(mc.font, HudState.hordeNext(), 4, ty + 10, 0xFFAAAAAA, true);
            }
        }
        if (lines.isEmpty()) return;
        Font font = mc.font;
        // Wide enough that the longest name and its health numbers never overlap.
        int width = MIN_WIDTH;
        for (DefenseStatusPayload.Line line : lines) {
            String hp = line.health() + "/" + line.maxHealth();
            width = Math.max(width, font.width(name(line.kind())) + GAP + font.width(hp));
        }
        final int PANEL_WIDTH = width;
        int height = lines.size() * ROW_HEIGHT + 4;
        int x = 4;
        int y = Math.max(4, (g.guiHeight() - height) / 2);
        if (SceneOverlay.coversFace(x - 2, y - 2, x + PANEL_WIDTH + 2, y + height - 2)) return;
        g.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + height - 2, 0x80000000);
        boolean blink = (System.currentTimeMillis() / 300) % 2 == 0;
        for (DefenseStatusPayload.Line line : lines) {
            float frac = line.maxHealth() <= 0 ? 0 : Mth.clamp((float) line.health() / line.maxHealth(), 0, 1);
            int nameColor = line.underAttack() ? (blink ? 0xFFFF5555 : 0xFFFFFFFF) : 0xFFFFFFFF;
            g.drawString(font, name(line.kind()), x, y, nameColor, true);
            String hp = line.health() + "/" + line.maxHealth();
            g.drawString(font, hp, x + PANEL_WIDTH - font.width(hp), y, 0xFFAAAAAA, true);
            int barY = y + font.lineHeight + 1;
            g.fill(x, barY, x + PANEL_WIDTH, barY + BAR_HEIGHT, 0xFF333333);
            int barColor = frac > 0.5f ? 0xFF55FF55 : frac > 0.25f ? 0xFFFFFF55 : 0xFFFF5555;
            g.fill(x, barY, x + Math.round(PANEL_WIDTH * frac), barY + BAR_HEIGHT, barColor);
            y += ROW_HEIGHT;
        }
    }

    private static void renderAlert(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long left = HudState.alertUntil() - System.currentTimeMillis();
        if (hidden(mc) || left <= 0 || HudState.alertKind().isEmpty()) return;
        Component text = Component.translatable("hud.alekseyshordes.under_attack", name(HudState.alertKind()));
        int alpha = (int) (255 * Mth.clamp(left / 600f, 0, 1));
        if (alpha < 8) return;
        int width = mc.font.width(text);
        int x = (g.guiWidth() - width) / 2;
        int y = 22;
        g.fill(x - 6, y - 4, x + width + 6, y + mc.font.lineHeight + 3, (alpha / 2) << 24);
        g.drawString(mc.font, text, x, y, (alpha << 24) | 0xFF5555, true);
    }
}
