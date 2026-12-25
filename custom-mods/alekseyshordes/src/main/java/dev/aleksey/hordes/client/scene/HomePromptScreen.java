package dev.aleksey.hordes.client.scene;

import dev.aleksey.hordes.story.StoryPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** A question about the Home Block with two answers. Texts: prompt.alekseyshordes.KIND.* in the language file. */
final class HomePromptScreen extends Screen {
    private static final int WIDTH = 280, LINE = 11;
    private final String key;
    private boolean answered;
    private List<FormattedCharSequence> text = List.of();
    private int top;

    HomePromptScreen(String kind) {
        super(Component.translatable("prompt.alekseyshordes." + kind + ".title"));
        key = "prompt.alekseyshordes." + kind + ".";
    }

    @Override
    protected void init() {
        text = font.split(Component.translatable(key + "text"), WIDTH - 24);
        int tall = 34 + text.size() * LINE + 38;
        top = (height - tall) / 2;
        int y = top + tall - 30, left = width / 2 - WIDTH / 2 + 12, w = (WIDTH - 32) / 2;
        // The careful answer stands first and has the focus, so a stray Enter costs nothing.
        Button no = addRenderableWidget(Button.builder(Component.translatable(key + "no"), b -> onClose()).bounds(left, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(key + "yes"), b -> answer(true)).bounds(left + w + 8, y, w, 20).build());
        setInitialFocus(no);
    }

    private void answer(boolean yes) {
        if (!answered) PacketDistributor.sendToServer(new StoryPayload.Answer(yes));
        answered = true;
        minecraft.setScreen(null);
    }

    @Override
    public void onClose() { answer(false); }

    /** The game never stops for the story. */
    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        int left = width / 2 - WIDTH / 2, tall = 34 + text.size() * LINE + 38;
        g.fill(left - 1, top - 1, left + WIDTH + 1, top + tall + 1, 0xFF8A1A10);
        g.fill(left, top, left + WIDTH, top + tall, 0xF0100C0A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, title, width / 2, top + 12, 0xFFFF5548);
        int y = top + 30;
        for (FormattedCharSequence line : text) {
            g.drawString(font, line, width / 2 - WIDTH / 2 + 12, y, 0xFFE6E0D0, false);
            y += LINE;
        }
    }
}
