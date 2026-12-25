package dev.aleksey.survival.client;

import dev.aleksey.survival.body.BodyPart;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The body in full (K): every part's health, what is wrong and what treats it. The game goes on behind it. */
public final class BodyScreen extends Screen {
    private static final int WIDTH = 270, HEIGHT = 170;

    public BodyScreen() { super(Component.translatable("screen.alekseyssurvival.body")); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = (width - WIDTH) / 2, y = (height - HEIGHT) / 2;
        g.fill(x, y, x + WIDTH, y + HEIGHT, 0xD0101214);
        g.drawString(font, title, x + 8, y + 8, 0xFFFFFFFF);
        BodyHud.figure(g, x + 14, y + 28, 4);
        int row = y + 26, col = x + 92;
        for (BodyPart p : BodyPart.values()) {
            int health = ClientBody.part(p)[0];
            g.drawString(font, p.title(), col, row, 0xFFD0D0D0);
            Component state = health == 0 ? Component.translatable("screen.alekseyssurvival.lost") : Component.literal(health + "%");
            g.drawString(font, state, x + WIDTH - 8 - font.width(state), row, health == 0 ? 0xFFFF5050 : health < 40 ? 0xFFFFA050 : 0xFFA0C0A0);
            row += 10;
        }
        row += 4;
        List<Component> signs = BodyHud.signs();
        if (signs.isEmpty()) g.drawString(font, Component.translatable("screen.alekseyssurvival.fine"), col, row, 0xFF90B090);
        for (Component sign : signs) row = lines(g, sign, col, row);
        for (String cure : List.of("bleed_heavy", "bleed_light", "lost", "broken")) {
            if (has(cure)) row = lines(g, Component.translatable("screen.alekseyssurvival.cure." + cure), col, row);
        }
    }

    private static boolean has(String kind) {
        for (BodyPart p : BodyPart.values()) {
            int[] v = ClientBody.part(p);
            if (switch (kind) { case "bleed_heavy" -> v[1] == 2; case "bleed_light" -> v[1] == 1; case "lost" -> v[0] == 0; default -> v[2] == 1; }) return true;
        }
        return false;
    }

    private int lines(GuiGraphics g, Component text, int x, int y) {
        for (var line : font.split(text, WIDTH - 100)) {
            g.drawString(font, line, x, y, 0xFFB8B8B8);
            y += 9;
        }
        return y + 1;
    }
}
