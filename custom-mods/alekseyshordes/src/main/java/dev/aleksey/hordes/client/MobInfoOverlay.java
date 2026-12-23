package dev.aleksey.hordes.client;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.MobInfo;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Info panel for the Blighted mob under the crosshair: type, tier, class, health, armor, attack and abilities.
 * Damage resistance is not shown yet (it is applied server side in the director and is not synced to the client).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MobInfoOverlay {
    private MobInfoOverlay() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(AlekseysHordes.id("mob_info"), MobInfoOverlay::render);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.getDebugOverlay().showDebugScreen()) return;
        Entity e = mc.crosshairPickEntity;
        if (!(e instanceof BlightedZombie z) || !z.isAlive()) return;
        MobInfo.Info info = MobInfo.of(z.kind());
        List<String> lines = new ArrayList<>();
        lines.add((z.hasCustomName() ? z.getCustomName().getString() : info.type()) + "  (H" + (z.kind().world() ? z.worldTier() : info.tier()) + ", " + cap(info.cls().name()) + ")");
        lines.add(String.format(Locale.ROOT, "HP %.0f / %.0f", z.getHealth(), z.getMaxHealth()));
        lines.add(String.format(Locale.ROOT, "Armor %.0f   Attack %.1f", z.getAttributeValue(Attributes.ARMOR), z.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        if (z.kind().world()) {
            long week = mc.level == null ? 0 : mc.level.getDayTime() / 24000L / 7L;
            lines.add(String.format(Locale.ROOT, "Week %d  (+%.0f%% HP, +%.0f%% dmg)", week + 1,
                    100 * week * dev.aleksey.hordes.WorldConfig.WEEK_HEALTH.get(),
                    100 * Math.min(dev.aleksey.hordes.WorldConfig.DAMAGE_CAP.get(), week * dev.aleksey.hordes.WorldConfig.WEEK_DAMAGE.get())));
        }
        lines.add("Abilities: " + String.join(", ", info.abilities()));
        String ai = z.aiInfo();
        if (!ai.isEmpty()) {
            String[] parts = ai.split("\\|", 2);
            lines.add("AI: " + parts[0]);
            if (parts.length > 1) lines.add("Target: " + parts[1]);
        }
        int w = 0;
        for (String s : lines) w = Math.max(w, mc.font.width(s));
        int x = g.guiWidth() / 2 + 14;
        int y = g.guiHeight() / 2 - 20;
        g.fill(x - 3, y - 3, x + w + 3, y + lines.size() * 10 + 1, 0x90000000);
        for (int i = 0; i < lines.size(); i++) g.drawString(mc.font, lines.get(i), x, y + i * 10, i == 0 ? 0xFFFFAA33 : 0xFFE0E0E0, true);
    }

    private static String cap(String s) { return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT); }
}
