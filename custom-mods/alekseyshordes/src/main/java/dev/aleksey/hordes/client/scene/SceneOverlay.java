package dev.aleksey.hordes.client.scene;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.client.hotzone.HotZoneFx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * The boss dialogue box. It is only a HUD layer: no screen is opened, so you keep moving, shooting and building.
 * Laid out on a 1920 x 1080 sheet like the approved mock-ups, with the box's top left corner as the origin.
 * The art comes from tools/scene-art/gen.js.
 */
public final class SceneOverlay {
    private static final int GREEN = 0x59E02B, RED = 0xFF2A17, TEXT = 0xEFE8D2, HINT = 0xB9B39D, DARK = 0x0A0F08;
    private static final float INTRO = 1.6f, OUTRO = 1.0f, LETTERS_PER_SECOND = 30, SKIP_HOLD = 0.8f;
    /** How long the box stays in the corner after you were last hit. */
    private static final float CORNER_SECONDS = 6;
    private static final Style NAME_FONT = Style.EMPTY.withFont(AlekseysHordes.id("scene_name"));
    private static final Style TEXT_FONT = Style.EMPTY.withFont(AlekseysHordes.id("scene_text"));
    /** Both fonts are 11 units high; these turn a unit into sheet pixels. */
    private static final float NAME_SCALE = 64 / 11f, TEXT_SCALE = 43 / 11f, HINT_SCALE = 23 / 11f;

    private static final KeyMapping SKIP = new KeyMapping("key.alekseyshordes.skip_scene", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_ENTER, "key.categories.alekseyshordes");

    private static Scene scene;
    private static List<List<String>> wrapped;
    /** Seconds since the scene began, since the current line began, and how long the skip key has been held. */
    private static float time, lineTime, held, leaving, corner, cornerUntil;
    private static int line;
    private static long lastFrame;
    /** Where he is on the screen this frame: left, top, right, bottom in GUI units. */
    private static final float[] faceAt = new float[4];

    private SceneOverlay() {}

    static void play(Scene next) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        scene = next;
        wrapped = new ArrayList<>();
        for (String s : next.lines) {
            wrapped.add(mc.font.getSplitter().splitLines(s, (int) (755 / TEXT_SCALE), TEXT_FONT).stream()
                    .map(t -> t.getString()).toList());
        }
        time = lineTime = held = 0;
        leaving = -1;
        line = 0;
        cornerUntil = next == Scene.ATTACKED ? Float.MAX_VALUE : 0;
        corner = next == Scene.ATTACKED ? 1 : 0;
        lastFrame = System.nanoTime();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(next.sound(), next == Scene.PARTING ? 0.45f : 0.55f, 1.0f));
        Vec3 flat = mc.player.getLookAngle().multiply(1, 0, 1).normalize();
        HotZoneFx.ripple(next.ripple(), mc.player.position().add(flat.scale(14)).add(0, 1, 0));
    }

    static void stop() { scene = null; }

    /**
     * Should another HUD panel in this rectangle (GUI units) stand aside? Always while he fills the middle of the
     * screen; with the box small in the corner only if the panel would lie over his face.
     */
    public static boolean coversFace(int left, int top, int right, int bottom) {
        if (scene == null) return false;
        return corner < 1 || left < faceAt[2] && right > faceAt[0] && top < faceAt[3] && bottom > faceAt[1];
    }

    /** Moves the scene on. Stands still while the game is paused. */
    private static void step(Minecraft mc) {
        long now = System.nanoTime();
        float dt = mc.isPaused() ? 0 : Math.min((now - lastFrame) / 1e9f, 0.1f);
        lastFrame = now;
        time += dt;
        if (mc.player.hurtTime > 0 && cornerUntil != Float.MAX_VALUE) cornerUntil = time + CORNER_SECONDS;
        corner = Mth.approach(corner, time < cornerUntil ? 1 : 0, dt * 3);
        if (leaving >= 0) {
            leaving += dt;
            if (leaving > OUTRO) scene = null;
            return;
        }
        held = SKIP.isDown() ? held + dt : 0;
        if (held >= SKIP_HOLD) leaving = 0;
        if (time < INTRO) return;
        lineTime += dt;
        int length = scene.lines.get(line).length();
        if (lineTime > length / LETTERS_PER_SECOND + 1.8f + length / 40f) {
            if (line + 1 < scene.lines.size()) {
                line++;
                lineTime = 0;
                if (scene.isCall()) StoryClient.groanBetweenLines(scene);
            } else {
                leaving = 0;
            }
        }
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (scene == null || mc.player == null) return;
        step(mc);
        if (scene == null) return;

        float out = leaving < 0 ? 1 : 1 - leaving / OUTRO;
        float strength = Mth.clamp(HotZoneFx.strength() / 0.8f, 0, 1.25f);
        int width = g.guiWidth(), height = g.guiHeight();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // the mood over the world, lighter once the box is out of the way
        float mood = Mth.clamp(time / 1.2f, 0, 1) * out * (1 - 0.7f * corner) * strength;
        g.fill(0, 0, width, height, argb(scene.red ? 0x600400 : 0x0A3000, 0.22f * mood));
        tint(g, scene.red ? 0x3A0200 : 0x041A00, 0.8f * mood);
        g.blit(texture("vignette"), 0, 0, width, height, 0, 0, 480, 270, 480, 270);
        reset(g);

        float s = Math.min(width / 1920f, height / 1080f);
        float bottom = height - Math.max(158 * s, 62); // stay above hearts and armour
        float c = corner * corner * (3 - 2 * corner);
        float scale = s * Mth.lerp(c, 1, 0.6f);
        float x = Mth.lerp(c, width / 2f - 560 * s, 500 * s); // in the corner, right of the minimap
        float y = Mth.lerp(c, bottom - 232 * s, 215 * s);

        // the figure inside the 510 x 558 portrait, which stands on the box's bottom edge
        faceAt[0] = x - 147 * scale;
        faceAt[1] = y - 333 * scale;
        faceAt[2] = x + 277 * scale;
        faceAt[3] = y + 232 * scale;

        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        box(g, mc, out);
        g.pose().popPose();
        RenderSystem.disableBlend();
    }

    private static void box(GuiGraphics g, Minecraft mc, float out) {
        int main = scene.red ? RED : GREEN, alt = scene.red ? GREEN : RED;
        float fog = Mth.clamp(time / 1.2f, 0, 1) * out;
        float form = Mth.clamp((time - 0.6f) / 0.6f, 0, 1);
        float solid = form * out * (scene.fading ? 0.74f : 1);
        float breathe = Mth.sin(time * 1.3f) * 4;
        String side = scene.red ? "red" : "green";

        // fog behind the head
        smoke(g, 0, -420, -476, 970, 818, main, 0.75f * fog, 0.0f);
        smoke(g, 3, -340, -516, 890, 818, alt, 0.55f * fog, 2.1f);
        smoke(g, 2, -390, -386, 910, 718, DARK, 0.95f * fog, 4.0f);
        smoke(g, 1, 700, -130, 620, 462, main, 0.4f * fog, 1.0f);
        if (form <= 0) return;

        g.pose().pushPose();
        g.pose().translate(0, 116 * (1 - form), 0);
        g.pose().scale(1, form, 1);
        if (scene.fading) {
            tint(g, 0xFFFFFF, 0.25f * out);
            blit(g, "box_" + side, -34, -68, 1240, 352);
        }
        tint(g, 0xFFFFFF, solid);
        blit(g, "box_" + side, -60, -60, 1240, 352);
        reset(g);
        g.pose().popPose();

        // his voice is an energy transmission, so the box gives off the virus
        gas(g, main, fog * form * (scene.fading ? 0.6f : 1));

        boolean typing = leaving < 0 && time >= INTRO && lineTime * LETTERS_PER_SECOND < scene.lines.get(line).length();
        Scene.Face face = scene.face(line);
        // the mouth opens and shuts while the line types out; a laugh shakes him instead
        boolean mouth = typing && Mth.sin(time * 14) + Mth.sin(time * 9) * 0.5f > 0;
        float shake = typing && face == Scene.Face.LAUGHING ? Math.abs(Mth.sin(time * 16)) * 7 : 0;
        int top = (int) (232 - 558 + breathe - shake);
        String picture = mouth ? face.open : face.shut;
        if (scene.fading) {
            float drift = 34 + time * 6;
            tint(g, 0x80FF80, 0.4f * out * form);
            blit(g, picture, (int) (-190 - drift), top, 510, 558);
            tint(g, 0xFFFFFF, 0.35f * out * form);
            blit(g, picture, (int) (-190 + drift), top - 6, 510, 558);
        }
        tint(g, 0xFFFFFF, solid);
        blit(g, picture, -190, top, 510, 558);
        reset(g);

        // fog in front of the chest
        smoke(g, 2, -310, 32, 770, 270, main, 0.75f * fog, 3.0f);
        smoke(g, 0, -250, 82, 570, 210, alt, 0.5f * fog, 5.0f);

        if (form < 1) return;
        float alpha = out * (scene.fading ? 0.8f : 1);
        outlined(g, mc, scene.named ? "The Gatekeeper" : "???", NAME_FONT, NAME_SCALE, 335, -55, TEXT, alpha);
        if (time >= INTRO) {
            int letters = (int) (lineTime * LETTERS_PER_SECOND);
            int row = 0;
            for (String text : wrapped.get(line)) {
                String shown = text.substring(0, Mth.clamp(letters, 0, text.length()));
                letters -= text.length() + 1;
                text(g, mc, shown, TEXT_FONT, TEXT_SCALE, 335, 47 + 55 * row++, TEXT, alpha);
            }
        }
        if (corner < 0.5f && !scene.fading) {
            String hint = "Hold " + SKIP.getTranslatedKeyMessage().getString() + " to skip";
            text(g, mc, hint, TEXT_FONT, HINT_SCALE, 335, 185, HINT, alpha);
            if (held > 0) g.fill(335, 214, 335 + (int) (260 * Math.min(held / SKIP_HOLD, 1)), 218, argb(TEXT, alpha));
        }
        g.flush();
    }

    /** Wisps that keep leaving the box's edges, rising and thinning. They add light, so they glow. */
    private static void gas(GuiGraphics g, int color, float alpha) {
        for (int i = 0; i < 26; i++) {
            // the same wisp every frame: where it starts and how fast it goes come from its number
            float a = Mth.frac(i * 0.618034f), b = Mth.frac(i * 0.754877f);
            float age = Mth.frac(time * (0.22f + 0.18f * b) + a);
            boolean under = i % 5 == 4, side = i % 9 == 7;
            float x = side ? 1120 : 180 + 940 * Mth.frac(i * 0.381966f + 0.05f);
            float y = side ? 40 + 150 * b : under ? 232 : 4;
            float rise = age * (under ? 34 : 70 + 40 * a);
            float w = 56 + 60 * b + 50 * age, h = 70 + 70 * a + 60 * age;
            float sway = Mth.sin(time * (1.1f + a) + i) * 16 * age + (side ? age * 46 : 0);
            tint(g, color, alpha * Mth.sin(age * Mth.PI) * 0.6f);
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            blit(g, "smoke" + i % 4, (int) (x + sway - w / 2), (int) (y - rise - h * 0.75f), (int) w, (int) h);
        }
        RenderSystem.defaultBlendFunc();
        reset(g);
    }

    private static void smoke(GuiGraphics g, int which, int x, int y, int w, int h, int color, float alpha, float phase) {
        float grow = 1 + Mth.sin(time * 0.7f + phase) * 0.04f;
        int dw = (int) (w * grow), dh = (int) (h * grow);
        tint(g, color, alpha);
        blit(g, "smoke" + which, x - (dw - w) / 2 + (int) (Mth.sin(time * 0.9f + phase) * 14),
                y - (dh - h) - (int) (Mth.sin(time * 0.5f + phase * 2) * 8), dw, dh);
        reset(g);
    }

    private static ResourceLocation texture(String name) { return AlekseysHordes.id("textures/gui/scene/" + name + ".png"); }

    /** The whole picture, stretched to w x h. */
    private static void blit(GuiGraphics g, String name, int x, int y, int w, int h) {
        g.blit(texture(name), x, y, w, h, 0, 0, 1, 1, 1, 1);
    }

    private static void tint(GuiGraphics g, int rgb, float alpha) {
        g.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, Mth.clamp(alpha, 0, 1));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void reset(GuiGraphics g) { g.setColor(1, 1, 1, 1); }

    private static int argb(int rgb, float alpha) { return (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb; }

    private static void text(GuiGraphics g, Minecraft mc, String s, Style font, float scale, float x, float y, int rgb, float alpha) {
        if (alpha < 0.05f) return; // the font draws nearly clear text as solid
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(0, 0.6f, 0);
        g.drawString(mc.font, Component.literal(s).withStyle(font), 0, 0, argb(0, alpha), false);
        g.pose().translate(0, -0.6f, 0);
        g.drawString(mc.font, Component.literal(s).withStyle(font), 0, 0, argb(rgb, alpha), false);
        g.pose().popPose();
    }

    private static void outlined(GuiGraphics g, Minecraft mc, String s, Style font, float scale, float x, float y, int rgb, float alpha) {
        if (alpha < 0.05f) return;
        Component c = Component.literal(s).withStyle(font);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        for (int i = 0; i < 8; i++) {
            float dx = Mth.cos(i * Mth.PI / 4) * 0.8f, dy = Mth.sin(i * Mth.PI / 4) * 0.8f;
            g.pose().translate(dx, dy, 0);
            g.drawString(mc.font, c, 0, 0, argb(0x0C0D0B, alpha), false);
            g.pose().translate(-dx, -dy, 0);
        }
        g.pose().translate(0, 0, 1);
        g.drawString(mc.font, c, 0, 0, argb(rgb, alpha), false);
        g.pose().popPose();
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Mod {
        @SubscribeEvent
        public static void layers(RegisterGuiLayersEvent event) {
            // under the crosshair, hearts and hotbar, so those stay bright over the mood
            event.registerBelow(VanillaGuiLayers.CROSSHAIR, AlekseysHordes.id("scene"), SceneOverlay::render);
        }

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(SKIP);
        }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { stop(); }
    }
}
