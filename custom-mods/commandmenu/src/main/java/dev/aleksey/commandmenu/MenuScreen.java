package dev.aleksey.commandmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Tabs down the left, search on top, one row per command. Click runs it, right click shows everything about it. */
public final class MenuScreen extends Screen {
    private static final String ALL = "All", RECENT = "Recent";
    private static final int SIDE = 96, TOP = 34;
    private static String lastTab = ALL;

    private final String initialSearch;
    private Library library;
    private EditBox search;
    private List<Library.Entry> shown = List.of();
    private int selected, scroll, tabScroll, contentHeight;

    public MenuScreen(String initialSearch) {
        super(Component.literal("Command Menu"));
        this.initialSearch = initialSearch;
    }

    @Override
    protected void init() {
        library = Library.load();
        String old = search == null ? initialSearch : search.getValue();
        int w = Math.min(220, width / 2);
        search = new EditBox(font, width - w - 12, 11, w, 18, Component.literal("Search"));
        search.setHint(Component.literal("Search name, codeword, description"));
        search.setValue(old);
        search.setResponder(s -> {
            scroll = 0;
            selected = 0;
            filter();
        });
        addRenderableWidget(search);
        setInitialFocus(search);
        filter();
    }

    private List<String> tabs() {
        List<String> names = new ArrayList<>(List.of(ALL, RECENT));
        names.addAll(library.tabs().keySet());
        return names;
    }

    private void filter() {
        String text = search.getValue().trim().toLowerCase(Locale.ROOT);
        List<Library.Entry> from;
        if (!text.isEmpty() || lastTab.equals(ALL) || !tabs().contains(lastTab)) from = library.entries();
        else if (lastTab.equals(RECENT)) from = Runner.recent().stream().map(library::find).filter(Objects::nonNull).toList();
        else from = library.tabs().get(lastTab);
        String[] words = text.split("\\s+");
        shown = from.stream().filter(e -> {
            String hay = (e.code() + " " + e.name() + " " + e.desc() + " " + e.tab() + " " + String.join(" ", e.run())).toLowerCase(Locale.ROOT);
            for (String word : words) if (!hay.contains(word)) return false;
            return true;
        }).toList();
        // an exact or leading codeword match goes first, so Enter runs what you typed
        if (!text.isEmpty())
            shown = shown.stream().sorted(java.util.Comparator.comparingInt((Library.Entry e) ->
                    e.code().equals(text) ? 0 : e.code().startsWith(text) ? 1 : 2)).toList();
        selected = Mth.clamp(selected, 0, Math.max(0, shown.size() - 1));
    }

    private int listWidth() {
        return width - SIDE - 16;
    }

    private List<FormattedCharSequence> descLines(Library.Entry e) {
        List<FormattedCharSequence> lines = font.split(Component.literal(e.desc()), listWidth() - 16);
        return lines.size() > 2 ? lines.subList(0, 2) : lines;
    }

    private int rowHeight(Library.Entry e) {
        return 26 + 10 * descLines(e).size();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        g.fill(0, 0, width, height, 0x90000000);
        g.fill(0, 0, width, TOP, 0xC0101418);
        g.fill(0, TOP, SIDE, height, 0xC0181C22);
        g.drawString(font, title, 12, 16, 0xFFFFD166);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);

        g.enableScissor(0, TOP, SIDE, height);
        int y = TOP + 4 - tabScroll;
        for (String tab : tabs()) {
            boolean on = search.getValue().isBlank() && tab.equals(lastTab);
            boolean over = mouseX < SIDE && mouseY >= y && mouseY < y + 18 && mouseY >= TOP;
            if (on || over) g.fill(4, y, SIDE - 4, y + 18, on ? 0xFF2F6F5E : 0x40FFFFFF);
            g.drawString(font, font.plainSubstrByWidth(tab, SIDE - 16), 10, y + 5, on ? 0xFFFFFFFF : 0xFFC9D1D9);
            y += 20;
        }
        g.disableScissor();

        int x = SIDE + 8, w = listWidth();
        int bottom = height - 14;
        g.enableScissor(x, TOP + 2, x + w, bottom);
        y = TOP + 4 - scroll;
        for (int i = 0; i < shown.size(); i++) {
            Library.Entry e = shown.get(i);
            int h = rowHeight(e);
            if (y + h > TOP && y < bottom) {
                boolean usable = minecraft.player != null ? Runner.available(e) : e.world() != null;
                boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h - 3 && mouseY < bottom && mouseY > TOP;
                g.fill(x, y, x + w, y + h - 3, over ? 0xE02A323D : 0xC01C222B);
                if (i == selected) g.fill(x, y, x + 2, y + h - 3, 0xFFFFD166);
                String code = e.code();
                int codeWidth = font.width(code);
                g.fill(x + w - codeWidth - 12, y + 3, x + w - 4, y + 14, 0xFF3A3320);
                g.drawString(font, code, x + w - codeWidth - 8, y + 5, 0xFFFFD166);
                String name = e.name() + (e.world() != null ? "  [world]" : e.blanks().isEmpty() ? "" : "  ...");
                g.drawString(font, font.plainSubstrByWidth(name, w - codeWidth - 26), x + 8, y + 4, usable ? 0xFFFFFFFF : 0xFF7D8590);
                int line = y + 14;
                for (FormattedCharSequence s : descLines(e)) {
                    g.drawString(font, s, x + 8, line, usable ? 0xFFADB5BD : 0xFF656C76);
                    line += 10;
                }
                String command = !usable ? (minecraft.player == null ? "Join a world first" : "Not available in this world")
                        : e.run().size() > 1 ? e.run().size() + " steps" : e.run().getFirst();
                g.drawString(font, font.plainSubstrByWidth(command, w - 16), x + 8, line, usable ? 0xFF5FB49C : 0xFFB0706A);
            }
            y += h;
        }
        contentHeight = y + scroll - TOP;
        g.disableScissor();

        if (shown.isEmpty()) {
            String empty = library.entries().isEmpty() ? "Nothing listed yet. Add .json files to config/commandmenu/" : "Nothing matches.";
            g.drawString(font, empty, x + 8, TOP + 10, 0xFFADB5BD);
        }
        String foot = library.problems().isEmpty()
                ? "Click: run    Shift+click: run, stay open    Right click: details    Enter: run first    /menu <codeword>"
                : "Problem: " + library.problems().getFirst();
        g.drawString(font, font.plainSubstrByWidth(foot, w), x, height - 11, library.problems().isEmpty() ? 0xFF7D8590 : 0xFFFF7B72);
    }

    private Library.Entry at(double mouseX, double mouseY) {
        if (mouseX < SIDE + 8 || mouseX >= SIDE + 8 + listWidth() || mouseY <= TOP || mouseY >= height - 14) return null;
        int y = TOP + 4 - scroll;
        for (Library.Entry e : shown) {
            int h = rowHeight(e);
            if (mouseY >= y && mouseY < y + h - 3) return e;
            y += h;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < SIDE && mouseY > TOP) {
            int i = (int) ((mouseY - TOP - 4 + tabScroll) / 20);
            if (i >= 0 && i < tabs().size()) {
                lastTab = tabs().get(i);
                search.setValue("");
                scroll = selected = 0;
                filter();
            }
            return true;
        }
        Library.Entry e = at(mouseX, mouseY);
        if (e != null) {
            selected = shown.indexOf(e);
            pick(e, button == GLFW.GLFW_MOUSE_BUTTON_RIGHT, hasShiftDown());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void pick(Library.Entry e, boolean details, boolean stay) {
        if (details || e.needsDetail()) {
            minecraft.setScreen(new DetailScreen(e, this));
        } else if (minecraft.player != null) {
            Runner.run(e, List.of());
            if (!stay) onClose();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if (mouseX < SIDE) tabScroll = Mth.clamp(tabScroll - (int) (dy * 20), 0, Math.max(0, tabs().size() * 20 + 8 - (height - TOP)));
        else scroll = Mth.clamp(scroll - (int) (dy * 24), 0, Math.max(0, contentHeight - (height - TOP - 18)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) && !shown.isEmpty()) {
            selected = Mth.clamp(selected + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), 0, shown.size() - 1);
            int above = 0;
            for (int i = 0; i < selected; i++) above += rowHeight(shown.get(i));
            int room = height - TOP - 20;
            scroll = Mth.clamp(scroll, Math.max(0, above + rowHeight(shown.get(selected)) - room), above);
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && !shown.isEmpty()) {
            pick(shown.get(selected), false, hasShiftDown());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** Opens chat with the command typed in, to change it before sending. */
    static void editInChat(String command) {
        net.minecraft.client.Minecraft.getInstance().setScreen(new ChatScreen(command.startsWith("/") ? command : "/" + command));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
