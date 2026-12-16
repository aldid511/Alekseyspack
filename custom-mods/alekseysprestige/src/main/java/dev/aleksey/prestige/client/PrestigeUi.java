package dev.aleksey.prestige.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Drawing helpers shared by the HUD and the prestige window. All plain fills, no textures yet. */
public final class PrestigeUi {
    private PrestigeUi() {}

    // ---- layout of the HUD bar: top centre, about a fifth of the screen wide ----
    public static final int HUD_BAR_HEIGHT = 9;
    public static final int HUD_BAR_TOP = 6;

    public static int hudBarWidth(int screenWidth) {
        return Mth.clamp(Math.round(screenWidth * 0.2f), 120, 240);
    }

    public static int hudBarX(int screenWidth) {
        return (screenWidth - hudBarWidth(screenWidth)) / 2;
    }

    /** The red button under the bar, to the right of the rank text: {x, y, w, h}. */
    public static int[] hudButtonRect(Font font, int screenWidth, String rankText) {
        int x = hudBarX(screenWidth) + Math.round(font.width(rankText) * 0.8f) + 6;
        int y = HUD_BAR_TOP + HUD_BAR_HEIGHT + 4;
        return new int[] {x, y, 46, 11};
    }

    // ---- the pulsing blue bar with sparks ----
    /** One bar. Keeps its own sparks, so the HUD bar and the window bar each have one. */
    public static final class Bar {
        private static final class Spark {
            float x, y, vx, vy, life, maxLife;
        }

        private final List<Spark> sparks = new ArrayList<>();
        private final Random rnd = new Random();
        private long lastNanos = System.nanoTime();
        private float spawnAcc;

        public void draw(GuiGraphics g, int x, int y, int w, int h, float frac) {
            long now = System.nanoTime();
            float dt = Mth.clamp((now - lastNanos) / 1_000_000_000f, 0f, 0.1f);
            lastNanos = now;
            float t = (System.currentTimeMillis() % 100000L) / 1000f;
            float pulse = 0.5f + 0.5f * Mth.sin(t * 4.5f);

            // frame: purple edge, dark inner edge, dark empty bar
            g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF5B2A7A);
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF0A0610);
            g.fill(x, y, x + w, y + h, 0xFF16101F);

            int fw = Math.round(w * frac);
            if (fw > 0) {
                int green = 150 + (int) (70 * pulse);
                g.fill(x, y, x + fw, y + h, 0xFF000000 | (0x28 << 16) | (green << 8) | 0xFF);
                g.fill(x, y, x + fw, y + Math.max(1, h / 3), 0xFF8CDCFF);
                int glowAlpha = (int) (70 + 90 * pulse);
                for (int i = 1; i <= 3; i++) {
                    int a = glowAlpha / i;
                    g.fill(x + fw - 1, y - i, x + fw + i, y + h + i, (a << 24) | 0x4090FF);
                }
            }
            // segment lines, like the reference bar
            for (int i = 1; i < 10; i++) {
                int sx = x + w * i / 10;
                g.fill(sx, y, sx + 1, y + h, 0x66000000);
            }

            // sparks flying off the end of the fill
            if (frac > 0f) {
                spawnAcc += dt * 45f;
                while (spawnAcc >= 1f) {
                    spawnAcc -= 1f;
                    Spark s = new Spark();
                    s.x = x + fw;
                    s.y = y + h / 2f + (rnd.nextFloat() - 0.5f) * h;
                    s.vx = -10f + rnd.nextFloat() * 50f;
                    s.vy = -45f + rnd.nextFloat() * 40f;
                    s.maxLife = 0.35f + rnd.nextFloat() * 0.45f;
                    s.life = s.maxLife;
                    sparks.add(s);
                }
            }
            for (int i = sparks.size() - 1; i >= 0; i--) {
                Spark s = sparks.get(i);
                s.life -= dt;
                if (s.life <= 0f) {
                    sparks.remove(i);
                    continue;
                }
                s.vy += 70f * dt;
                s.x += s.vx * dt;
                s.y += s.vy * dt;
                int a = (int) (255 * (s.life / s.maxLife));
                int sx = Math.round(s.x);
                int sy = Math.round(s.y);
                g.fill(sx, sy, sx + 1, sy + 1, (a << 24) | 0xCFEFFF);
            }
        }
    }

    // ---- red button, in the style of the AddOns button but brighter ----
    public static void drawRedButton(GuiGraphics g, int x, int y, int w, int h, boolean hovered, boolean active,
                                     Component label, Font font, float textScale) {
        int edge = active ? 0xFFE8B84A : 0xFF6B5A3A;
        int top = !active ? 0xFF6A3030 : hovered ? 0xFFFF5A4A : 0xFFFF3A2E;
        int bottom = !active ? 0xFF401818 : hovered ? 0xFFC81818 : 0xFFA80E0E;
        g.fill(x, y, x + w, y + h, 0xFF200000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, edge);
        g.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, top, bottom);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x55FFFFFF);
        g.pose().pushPose();
        float tw = font.width(label) * textScale;
        float tx = x + (w - tw) / 2f;
        float ty = y + (h - font.lineHeight * textScale) / 2f + 0.5f;
        g.pose().translate(tx, ty, 0);
        g.pose().scale(textScale, textScale, 1f);
        g.drawString(font, label, 0, 0, active ? 0xFFFFFFFF : 0xFFAAAAAA, true);
        g.pose().popPose();
    }

    /** A button widget that draws as the red button. */
    public static final class RedButton extends Button {
        private final Font font;
        private final float textScale;

        public RedButton(int x, int y, int w, int h, Component label, Font font, float textScale, OnPress onPress) {
            super(x, y, w, h, label, onPress, DEFAULT_NARRATION);
            this.font = font;
            this.textScale = textScale;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            drawRedButton(g, getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused() && active, active,
                    getMessage(), font, textScale);
        }
    }

    // ---- window fields ----
    /** A dark inset field with a label on the left and a value on the right. */
    public static void drawField(GuiGraphics g, Font font, int x, int y, int w, int h, Component label, String value) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF2C2640);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF3F3760);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF14101F);
        int ty = y + (h - font.lineHeight) / 2 + 1;
        g.drawString(font, label, x + 6, ty, 0xFFDDDDDD, true);
        g.drawString(font, value, x + w - 6 - font.width(value), ty, 0xFFFFFFFF, true);
    }

    /** The big embossed blue field for the prestige point balance. */
    public static void drawBigBlueField(GuiGraphics g, Font font, int x, int y, int w, int h, Component label, String value) {
        g.fill(x, y, x + w, y + h, 0xFF050A1C);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1B3F8F);
        // emboss: light top-left edge, dark bottom-right edge
        g.fill(x + 1, y + 1, x + w - 1, y + 3, 0xFF6C9CFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 1, 0xFF6C9CFF);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, 0xFF0B1E4A);
        g.fill(x + w - 3, y + 1, x + w - 1, y + h - 1, 0xFF0B1E4A);
        g.drawCenteredString(font, label, x + w / 2, y + 8, 0xFFCFE0FF);
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + 24, 0);
        g.pose().scale(2.2f, 2.2f, 1f);
        g.drawCenteredString(font, value, 0, 0, 0xFFFFFFFF);
        g.pose().popPose();
    }
}
