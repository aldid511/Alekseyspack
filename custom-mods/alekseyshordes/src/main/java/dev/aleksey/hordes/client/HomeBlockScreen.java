package dev.aleksey.hordes.client;

import dev.aleksey.hordes.defense.HomeScreen;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** The Home Block's screen: its health, the refractories, and the pick-up button with its warning. */
public final class HomeBlockScreen extends Screen {
    private static final int WIDTH = 280, LINE = 11, ROW = 13;
    private static final String KEY = "screen.alekseyshordes.home.";
    private final HomeScreen.Open data;
    private boolean warning;
    private Checkbox showAgain;
    private List<FormattedCharSequence> text = List.of();
    private int top, tall;

    private HomeBlockScreen(HomeScreen.Open data) {
        super(Component.translatable("block.alekseyshordes.home_block"));
        this.data = data;
        warning = data.confirm();
    }

    public static void show(HomeScreen.Open data) {
        Minecraft.getInstance().setScreen(new HomeBlockScreen(data));
    }

    @Override
    protected void init() {
        int left = width / 2 - WIDTH / 2 + 12, w = (WIDTH - 32) / 2;
        showAgain = null;
        if (warning) {
            String body = data.hardcore() ? "prompt.alekseyshordes.pick_up.text" : KEY + "warning";
            text = font.split(Component.translatable(body), WIDTH - 24);
            boolean box = !data.hardcore();
            tall = 34 + text.size() * LINE + (box ? 24 : 0) + 38;
            top = (height - tall) / 2;
            if (box) {
                showAgain = addRenderableWidget(Checkbox.builder(Component.translatable(KEY + "show_again"), font)
                        .pos(left, top + tall - 54).selected(true).build());
            }
        } else {
            text = List.of();
            tall = 74 + Math.max(1, data.refractories().size()) * ROW + (data.night() ? LINE : 0) + 38;
            top = (height - tall) / 2;
        }
        int y = top + tall - 30;
        // The careful answer stands first and has the focus, so a stray Enter costs nothing.
        Button back = addRenderableWidget(Button.builder(Component.translatable(warning ? "prompt.alekseyshordes.pick_up.no" : KEY + "close"),
                b -> back()).bounds(left, y, w, 20).build());
        Button pick = addRenderableWidget(Button.builder(Component.translatable(warning ? "prompt.alekseyshordes.pick_up.yes" : KEY + "pick_up"),
                b -> pickUp()).bounds(left + w + 8, y, w, 20).build());
        pick.active = !data.night();
        setInitialFocus(back);
    }

    private void back() {
        if (!warning) {
            onClose();
            return;
        }
        warning = false;
        rebuildWidgets();
    }

    private void pickUp() {
        if (!warning && data.warn()) {
            warning = true;
            rebuildWidgets();
            return;
        }
        PacketDistributor.sendToServer(new HomeScreen.PickUp(data.pos(), showAgain == null || showAgain.selected()));
        minecraft.setScreen(null);
    }

    /** The game never stops for the story. */
    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        int left = width / 2 - WIDTH / 2;
        g.fill(left - 1, top - 1, left + WIDTH + 1, top + tall + 1, 0xFF8A1A10);
        g.fill(left, top, left + WIDTH, top + tall, 0xF0100C0A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int left = width / 2 - WIDTH / 2 + 12, right = width / 2 + WIDTH / 2 - 12;
        g.drawCenteredString(font, warning ? Component.translatable("prompt.alekseyshordes.pick_up.title") : title,
                width / 2, top + 12, 0xFFFF5548);
        if (warning) {
            int y = top + 30;
            for (FormattedCharSequence line : text) {
                g.drawString(font, line, left, y, 0xFFE6E0D0, false);
                y += LINE;
            }
            return;
        }
        g.drawString(font, Component.translatable(KEY + "health", data.health(), data.maxHealth()), left, top + 28, 0xFFE6E0D0, false);
        bar(g, left, top + 40, right - left, data.health(), data.maxHealth());
        g.drawString(font, data.range() > 0 ? Component.translatable(KEY + "refractories_range", data.range())
                : Component.translatable(KEY + "refractories"), left, top + 54, 0xFFFFC060, false);
        int y = top + 68;
        if (data.refractories().isEmpty()) {
            g.drawString(font, Component.translatable(KEY + "none"), left, y, 0xFF908A80, false);
            y += ROW;
        }
        for (HomeScreen.Row r : data.refractories()) {
            int color = r.lit() ? 0xFFE6E0D0 : 0xFF908A80;
            g.drawString(font, Component.translatable("block.alekseyshordes.refractory_" + r.kind()), left, y, color, false);
            bar(g, left + 80, y + 2, 50, r.health(), r.maxHealth());
            Component where = r.distance() < 0 ? Component.translatable(KEY + "elsewhere")
                    : Component.translatable(KEY + "where", r.distance(), r.direction());
            g.drawString(font, where, left + 138, y, color, false);
            Component state = Component.translatable(KEY + (r.lit() ? "lit" : "dark"));
            g.drawString(font, state, right - font.width(state), y, r.lit() ? 0xFF7FD070 : 0xFFFF5548, false);
            y += ROW;
        }
        if (data.night()) g.drawString(font, Component.translatable("message.alekseyshordes.no_move_night"), left, y + 2, 0xFFFF5548, false);
    }

    private static void bar(GuiGraphics g, int x, int y, int w, int value, int max) {
        int filled = max <= 0 ? 0 : (int) ((long) w * value / max);
        g.fill(x, y, x + w, y + 6, 0xFF3A2A26);
        g.fill(x, y, x + filled, y + 6, value * 4 < max ? 0xFFD03028 : 0xFF6FB050);
    }
}
