package dev.aleksey.commandmenu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** One entry in full: what it does, what to look for, its blanks to fill, and the ways to run it. */
public final class DetailScreen extends Screen {
    private final Library.Entry entry;
    private final Screen parent;
    private final List<String> values = new ArrayList<>();
    private int textTop, blanksTop;
    private final List<Button> runButtons = new ArrayList<>();

    public DetailScreen(Library.Entry entry, Screen parent) {
        super(Component.literal(entry.name()));
        this.entry = entry;
        this.parent = parent;
        for (Library.Blank blank : entry.blanks()) values.add(blank.first());
    }

    private int boxWidth() {
        return Math.min(380, width - 24);
    }

    private List<FormattedCharSequence> body() {
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.literal(entry.desc()), boxWidth()));
        if (!entry.check().isEmpty()) lines.addAll(font.split(Component.literal("\nWhat to look for: " + entry.check()), boxWidth()));
        lines.add(FormattedCharSequence.EMPTY);
        lines.addAll(font.split(Component.literal("Usage: " + entry.usage()), boxWidth()));
        lines.add(FormattedCharSequence.EMPTY);
        for (String step : entry.filled(values)) lines.addAll(font.split(Component.literal(step), boxWidth()));
        // long playtests: keep room for the buttons
        int room = Math.max(3, (height - 100 - 22 * entry.blanks().size()) / 10);
        if (lines.size() > room) {
            lines = new ArrayList<>(lines.subList(0, room - 1));
            lines.add(FormattedCharSequence.forward("...", net.minecraft.network.chat.Style.EMPTY));
        }
        return lines;
    }

    @Override
    protected void init() {
        int left = (width - boxWidth()) / 2;
        textTop = 36;
        blanksTop = textTop + body().size() * 10 + 8;
        int y = blanksTop;
        List<Library.Blank> blanks = entry.blanks();
        for (int i = 0; i < blanks.size(); i++) {
            Library.Blank blank = blanks.get(i);
            int index = i;
            if (blank.choices().size() > 1) {
                addRenderableWidget(CycleButton.<String>builder(Component::literal).withValues(blank.choices())
                        .withInitialValue(values.get(i))
                        .create(left, y, boxWidth(), 20, Component.literal(blank.name()), (b, v) -> values.set(index, v)));
            } else {
                EditBox box = new EditBox(font, left + 90, y, boxWidth() - 90, 18, Component.literal(blank.name()));
                box.setMaxLength(200);
                box.setValue(values.get(i));
                box.setResponder(v -> {
                    values.set(index, v);
                    checkFilled();
                });
                addRenderableWidget(box);
            }
            y += 22;
        }

        List<Button.Builder> buttons = new ArrayList<>();
        int runs = 0;
        if (entry.world() != null) {
            buttons.add(Button.builder(Component.literal("New world + run"), press -> Runner.runInNewWorld(entry, values)));
            runs++;
        }
        if (minecraft.player != null) {
            buttons.add(Button.builder(Component.literal(entry.world() == null ? "Run" : "Run here"), press -> {
                Runner.run(entry, values);
                minecraft.setScreen(null);
            }));
            runs++;
            if (entry.run().size() == 1)
                buttons.add(Button.builder(Component.literal("Edit in chat"), press -> MenuScreen.editInChat(entry.filled(values).getFirst())));
        }
        buttons.add(Button.builder(Component.literal("Copy name"), press -> {
            minecraft.keyboardHandler.setClipboard(entry.code());
            press.setMessage(Component.literal("Copied"));
        }));
        buttons.add(Button.builder(Component.literal("Back"), press -> onClose()));
        int w = (boxWidth() - 4 * (buttons.size() - 1)) / buttons.size();
        int by = Math.min(height - 26, y + 6);
        runButtons.clear();
        for (int i = 0; i < buttons.size(); i++) {
            Button button = addRenderableWidget(buttons.get(i).bounds(left + i * (w + 4), by, w, 20).build());
            if (i < runs) runButtons.add(button);
        }
        checkFilled();
    }

    /** Nothing runs while a field is empty. */
    private void checkFilled() {
        boolean filled = values.stream().noneMatch(String::isBlank);
        runButtons.forEach(button -> button.active = filled);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        g.fill(0, 0, width, height, 0xB0000000);
        int left = (width - boxWidth()) / 2;
        g.drawString(font, title, left, 14, 0xFFFFFFFF);
        g.drawString(font, entry.code(), left + boxWidth() - font.width(entry.code()), 14, 0xFFFFD166);
        g.fill(left, 27, left + boxWidth(), 28, 0xFF2F6F5E);
        int y = textTop;
        for (FormattedCharSequence line : body()) {
            g.drawString(font, line, left, y, 0xFFC9D1D9);
            y += 10;
        }
        List<Library.Blank> blanks = entry.blanks();
        for (int i = 0; i < blanks.size(); i++)
            if (blanks.get(i).choices().size() < 2) g.drawString(font, blanks.get(i).name(), left, blanksTop + 22 * i + 5, 0xFFADB5BD);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
