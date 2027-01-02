package dev.aleksey.survival.client;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.bars.Infection;
import dev.aleksey.survival.bars.Stress;
import dev.aleksey.survival.gear.Load;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * What you notice of your body: bottom left the two bars and, only when something is wrong, a small figure with the
 * injuries in words; hearts that infection or stress keep empty; the edges of the view; the black screen of passing out.
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BodyHud {
    /** A little stress is nothing to look at. */
    private static final int STRESS_SHOWN = 25;
    private static final int BAR_WIDTH = 90, BAR_HEIGHT = 7;
    private static final ResourceLocation EMPTY_HEART = ResourceLocation.withDefaultNamespace("hud/heart/container"),
            FULL_HEART = ResourceLocation.withDefaultNamespace("hud/heart/full");

    /** The figure, 16 x 28: x, y, width, height for each part, seen from behind so left is left. */
    static final int[][] FIGURE = {{5, 0, 6, 6}, {4, 7, 8, 6}, {4, 14, 8, 4}, {0, 7, 3, 10}, {13, 7, 3, 10}, {4, 19, 3, 9}, {9, 19, 3, 9}};

    private BodyHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerBelowAll(AlekseysSurvival.id("edges"), BodyHud::edges);
        event.registerBelow(AlekseysSurvival.id("edges"), AlekseysSurvival.id("daze"), Daze::blur);
        event.registerAbove(VanillaGuiLayers.PLAYER_HEALTH, AlekseysSurvival.id("hearts"), BodyHud::hearts);
        event.registerAboveAll(AlekseysSurvival.id("body"), BodyHud::body);
        event.registerAboveAll(AlekseysSurvival.id("black_screen"), BodyHud::blackScreen);
    }

    private static boolean hidden() {
        Minecraft mc = Minecraft.getInstance();
        return mc.options.hideGui || mc.player == null || mc.player.isCreative() || mc.player.isSpectator() || !ClientBody.on();
    }

    private static boolean blink() { return System.currentTimeMillis() / 400 % 2 == 0; }

    // ---- bottom left ----

    private static void body(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (hidden() || mc.getDebugOverlay().showDebugScreen()) return;
        int bottom = g.guiHeight() - 4, x = 4;
        List<Component> signs = signs();
        boolean hurt = !signs.isEmpty();
        for (BodyPart p : BodyPart.values()) hurt |= ClientBody.part(p)[0] < 90;
        if (hurt) {
            figure(g, x, bottom - 28, 1);
            x += 21;
        }
        int y = bottom - BAR_HEIGHT;
        int infection = ClientBody.get("infection"), stress = ClientBody.get("stress"), turning = ClientBody.get("turning");
        if (infection > 0) {
            Component name = turning > 0 ? Component.translatable("hud.alekseyssurvival.turning", clock(turning)) : Component.translatable("hud.alekseyssurvival.infection", infection);
            bar(g, x, y, infection / 100f, -1, turning > 0 && blink() ? 0xFFE0FF60 : 0xFF5E8C31, name,
                    turning > 0 || ClientBody.get("immune") >= 100 ? null : Component.translatable("hud.alekseyssurvival.immune", ClientBody.get("immune")), 0xFFFFC080);
            y -= BAR_HEIGHT + 2;
        }
        if (stress >= STRESS_SHOWN) {
            String calm = ClientBody.text("calm");
            int color = stress >= Stress.PUNISHED ? blink() || stress < Stress.MORTAL ? 0xFFD03030 : 0xFFFF9090 : stress >= Stress.TIRED ? 0xFFC87830 : stress >= Stress.WORN ? 0xFFB8A040 : 0xFF6F8F9F;
            bar(g, x, y, stress / (float) Stress.MAX, 100f / Stress.MAX, color, Component.translatable("hud.alekseyssurvival.stress", stress),
                    calm.isEmpty() ? null : Component.literal("▼ ").append(Component.translatable("hud.alekseyssurvival.calm." + calm)), 0xFF90F0A0);
            y -= BAR_HEIGHT + 2;
        }
        sprint(g, mc);
        List<Component> effects = effects();
        if (!effects.isEmpty()) {
            small(g, effects.get((int) (System.currentTimeMillis() / 2500 % effects.size())), x, y, 0.75f, 0xFFC8C8C8);
            y -= 8;
        }
        if (signs.isEmpty()) return;
        // two lines at a time, so a bad day doesn't cover the chat
        int pages = (signs.size() + 1) / 2, page = (int) (System.currentTimeMillis() / 2500 % pages);
        for (int i = Math.min(signs.size(), page * 2 + 2) - 1; i >= page * 2; i--, y -= 8) small(g, signs.get(i), x, y, 0.75f, 0xFFF0F0F0);
    }

    private static String clock(int seconds) { return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60; }

    private static void small(GuiGraphics g, Component text, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(Minecraft.getInstance().font, text, 0, 0, color, true);
        g.pose().popPose();
    }

    /** note: a few words at the right end, or null. */
    private static void bar(GuiGraphics g, int x, int y, float share, float mark, int color, Component name, @Nullable Component note, int noteColor) {
        g.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + BAR_HEIGHT + 1, 0xA0000000);
        g.fill(x, y, x + Math.round(BAR_WIDTH * Mth.clamp(share, 0, 1)), y + BAR_HEIGHT, color);
        if (mark > 0) g.fill(x + Math.round(BAR_WIDTH * mark), y + BAR_HEIGHT - 2, x + Math.round(BAR_WIDTH * mark) + 1, y + BAR_HEIGHT, 0xFFFFFFFF);
        small(g, name, x + 2, y + 1, 0.7f, 0xFFFFFFFF);
        if (note != null) small(g, note, x + BAR_WIDTH - 1 - Mth.ceil(Minecraft.getInstance().font.width(note) * 0.7f), y + 1, 0.7f, noteColor);
    }

    /** Why you can't sprint, above the hotbar: when your breath runs out, or while you hold the key for nothing. */
    private static void sprint(GuiGraphics g, Minecraft mc) {
        var p = mc.player;
        if (p.isSprinting() || p.isPassenger() || !p.input.hasForwardImpulse() || ClientBody.get("down") > 0) return;
        String why;
        if (ClientBody.is("breathless")) why = ClientBody.get("stress") >= Stress.PUNISHED ? "breath_stress" : "breath_smoke";
        else if (!mc.options.keySprint.isDown()) return;
        else if (ClientBody.is("noSprint")) why = "stress";
        else if (Load.level(p) == Load.Level.OVERLOADED) why = "weight";
        else if (p.getFoodData().getFoodLevel() <= 6) why = "hungry";
        else return;
        g.drawCenteredString(mc.font, Component.translatable("hud.alekseyssurvival.no_sprint." + why), g.guiWidth() / 2, g.guiHeight() - 84, 0xFFFFC080);
    }

    /** Parts from grey over orange to red, black when lost; a red corner bleeds, a green one is an acid burn, a white line is a break. */
    static void figure(GuiGraphics g, int x, int y, int scale) {
        for (BodyPart p : BodyPart.values()) {
            int[] r = FIGURE[p.ordinal()], v = ClientBody.part(p);
            int x0 = x + r[0] * scale, y0 = y + r[1] * scale, x1 = x0 + r[2] * scale, y1 = y0 + r[3] * scale;
            float h = v[0] / 100f;
            int color = v[0] == 0 ? 0xFF181818 : 0xFF000000 | Mth.lerpInt(h, 200, 150) << 16 | Mth.lerpInt(h, 40, 155) << 8 | Mth.lerpInt(h, 30, 150);
            g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, v[0] == 0 ? 0xFFB02020 : 0xC0000000);
            g.fill(x0, y0, x1, y1, color);
            if (v[2] == 1) {
                int middle = (y0 + y1) / 2;
                g.fill(x0, middle, x1, middle + scale, 0xFFFFFFFF);
            }
            if (v[3] > 0 && (v[3] == 1 || blink())) g.fill(x0, y0, x0 + 2 * scale, y0 + (v[3] + 1) * scale, 0xFF90E030);
            if (v[1] > 0 && (v[1] == 1 || blink())) g.fill(x1 - 2 * scale, y1 - (v[1] + 1) * scale, x1, y1, 0xFFFF2020);
        }
    }

    /** The injuries in words, worst first. */
    static List<Component> signs() {
        List<Component> out = new ArrayList<>();
        list(out, "bleed_heavy", 0xFF5050, v -> v[1] == Body.HEAVY);
        list(out, "bleed_light", 0xFFA050, v -> v[1] == Body.LIGHT);
        list(out, "lost", 0xFF5050, v -> v[0] == 0);
        list(out, "acid", 0xA0FF50, v -> v[3] == 2);
        list(out, "broken", 0xFFE080, v -> v[2] == 1);
        if (ClientBody.get("concussion") > 0) out.add(sign("concussion", 0xC0C0FF, ClientBody.get("concussion")));
        list(out, "burned", 0xC8E070, v -> v[3] == 1);
        list(out, "bad", 0xFFB070, v -> v[0] > 0 && v[0] < Body.BAD && v[2] == 0);
        if (ClientBody.get("pain") > 0) out.add(sign("pain", 0xFF9090, ClientBody.get("pain")));
        return out;
    }

    private static Component sign(String key, int color, int number) { return Component.translatable("hud.alekseyssurvival." + key, number).withStyle(s -> s.withColor(color)); }

    /** What the injuries do to you, in a few words each. */
    static List<Component> effects() {
        List<Component> out = new ArrayList<>();
        if (ClientBody.legs() > 0) out.add(effect("leg"));
        if (ClientBody.arms() > 0) out.add(effect("arm"));
        for (BodyPart p : BodyPart.values()) if (!p.limb() && ClientBody.trouble(p) > 0) out.add(effect(p.id));
        if (ClientBody.get("concussion") > 0) out.add(effect("concussion"));
        if (ClientBody.get("pain") > 0) out.add(effect("pain"));
        if (ClientBody.is("painkiller")) out.add(Component.translatable("hud.alekseyssurvival.numb", ClientBody.get("numb")));
        return out;
    }

    private static Component effect(String id) { return Component.translatable("hud.alekseyssurvival.effect." + id); }
    /** The part's other effects, if any, and what its burn does. */
    static Component burn(BodyPart p) {
        Component burn = effect("burn");
        return ClientBody.trouble(p) > 0 ? Component.empty().append(effect(p)).append(". ").append(burn) : burn;
    }
    static Component effect(BodyPart p) { return effect(p.leg() ? "leg" : p.arm() ? "arm" : p.id); }

    private static void list(List<Component> out, String key, int color, Predicate<int[]> which) {
        List<BodyPart> found = Arrays.stream(BodyPart.values()).filter(p -> which.test(ClientBody.part(p))).toList();
        if (found.isEmpty()) return;
        MutableComponent parts = Component.empty();
        if (found.size() > 2) parts.append(Component.translatable("hud.alekseyssurvival.parts", found.size())); // no room for more beside the hotbar
        else for (BodyPart p : found) parts.append(p == found.getFirst() ? "" : ", ").append(p.title());
        out.add(Component.translatable("hud.alekseyssurvival." + key, parts).withStyle(s -> s.withColor(color)));
    }

    // ---- hearts that stay empty ----

    /** Colors the last hearts of the first rows, where vanilla has already drawn them empty. */
    private static void hearts(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (hidden() || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        int green = ClientBody.get("greenHearts"), dark = ClientBody.get("darkHearts");
        if (green + dark == 0) return;
        int hearts = Mth.ceil(mc.player.getMaxHealth() / 2f);
        int rows = Mth.ceil((mc.player.getMaxHealth() + Mth.ceil(mc.player.getAbsorptionAmount())) / 20f);
        int rowHeight = Math.max(10 - (rows - 2), 3), left = g.guiWidth() / 2 - 91, top = g.guiHeight() - 39;
        for (int i = 0; i < green + dark && i < hearts - 1; i++) {
            int n = hearts - 1 - i, x = left + n % 10 * 8, y = top - n / 10 * rowHeight;
            g.blitSprite(EMPTY_HEART, x, y, 9, 9);
            if (i < green) g.setColor(0.25f, 0.85f, 0.25f, 0.8f);
            else g.setColor(0.25f, 0.1f, 0.15f, 1f);
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.blitSprite(FULL_HEART, x, y, 9, 9);
            g.setColor(1f, 1f, 1f, 1f);
        }
    }

    // ---- edges of the view ----

    private static void edges(GuiGraphics g, DeltaTracker delta) {
        if (hidden()) return;
        int infection = ClientBody.get("infection"), stress = ClientBody.get("stress");
        if (infection >= Infection.SICK) {
            float bad = Mth.clamp((infection - 15) / 85f, 0.1f, 1f);
            edge(g, 0x2F6B1E, 0.35f * bad, 0.10f + 0.10f * bad);
            veins(g, bad);
        }
        if (stress >= Stress.MORTAL) {
            float beat = 0.75f + 0.25f * Mth.sin(System.currentTimeMillis() % 100000 / 1000f * Mth.TWO_PI * 1.6f);
            edge(g, 0x120000, 0.95f * beat, 0.30f + 0.015f * (stress - Stress.MORTAL));
        } else if (stress >= Stress.PUNISHED) {
            edge(g, 0x300000, 0.5f, 0.18f);
        }
        float head = ClientBody.trouble(BodyPart.HEAD);
        if (!ClientBody.is("painkiller") && head > 0f) edge(g, 0x000000, 0.35f + 0.45f * head, 0.15f + 0.12f * head);
        float pain = ClientBody.get("pain") / 100f;
        if (pain > 0.05f) { // it throbs, faster the worse it is
            float beat = Math.max(0f, Mth.sin(System.currentTimeMillis() % 100000 / 1000f * (3f + 4f * pain)));
            edge(g, 0x1C0000, (0.35f + 0.5f * pain) * (0.6f + 0.4f * beat), 0.14f + 0.16f * pain);
        }
        if (ClientBody.get("down") > 0) edge(g, 0x400000, 0.8f, 0.30f);
    }

    /** A frame that fades toward the middle; size is a share of the screen's height. */
    private static void edge(GuiGraphics g, int rgb, float alpha, float size) {
        int w = g.guiWidth(), h = g.guiHeight(), depth = Math.round(h * size), step = 3;
        for (int d = 0; d < depth; d += step) {
            float f = 1f - d / (float) depth;
            int color = Math.round(255 * alpha * f * f) << 24 | rgb;
            g.fill(d, d, w - d, d + step, color);
            g.fill(d, h - d - step, w - d, h - d, color);
            g.fill(d, d + step, d + step, h - d - step, color);
            g.fill(w - d - step, d + step, w - d, h - d - step, color);
        }
    }

    /** Thin branches that grow in from the sides; always the same ones, longer the sicker you are. */
    private static void veins(GuiGraphics g, float bad) {
        Random rnd = new Random(7);
        int w = g.guiWidth(), h = g.guiHeight(), color = Math.round(150 * Math.min(1f, bad + 0.2f)) << 24 | 0x3E8A24;
        for (int i = 0; i < 14; i++) {
            boolean left = i % 2 == 0;
            float x = left ? 0 : w - 1, y = rnd.nextInt(h), slope = rnd.nextFloat() - 0.5f;
            int length = Math.round((20 + rnd.nextInt(50)) * bad);
            for (int s = 0; s < 70; s++) {
                slope = Mth.clamp(slope + (rnd.nextFloat() - 0.5f) * 0.8f, -1.2f, 1.2f); // drawn or not, so the shape never changes
                if (s >= length) continue;
                g.fill((int) x, (int) y, (int) x + 1, (int) y + (s < length / 3 ? 2 : 1), color);
                x += left ? 1 : -1;
                y += slope;
            }
        }
    }

    // ---- on the ground, and out cold ----

    private static void blackScreen(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientBody.on()) return;
        int out = ClientBody.get("passOut"), down = ClientBody.get("down"), revive = ClientBody.get("revive");
        if (out == 2) g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
        int middle = g.guiWidth() / 2, y = g.guiHeight() / 4; // above the chat
        if (out == 2) {
            g.drawCenteredString(mc.font, Component.translatable("hud.alekseyssurvival.passed_out"), middle, g.guiHeight() / 2 - 6, 0xFFB03030);
        } else if (down > 0) {
            g.drawCenteredString(mc.font, Component.translatable("hud.alekseyssurvival.down", down), middle, y, 0xFFFF6060);
            Component how = revive > 0 ? Component.translatable("hud.alekseyssurvival.being_helped", revive) : Component.translatable("hud.alekseyssurvival.down_how");
            g.drawCenteredString(mc.font, how, middle, y + 11, 0xFFD0D0D0);
        } else if (ClientBody.get("stress") >= Stress.MORTAL && !hidden()) {
            g.drawCenteredString(mc.font, Component.translatable("hud.alekseyssurvival.collapse"), middle, 34, blink() ? 0xFFFF4040 : 0xFFFFA0A0);
        }
    }
}
