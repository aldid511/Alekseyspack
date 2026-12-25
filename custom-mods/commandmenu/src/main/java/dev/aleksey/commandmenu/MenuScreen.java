package dev.aleksey.commandmenu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Tabs down the left (one per mod), each with its own search; one row per command with Run and Copy buttons. */
public final class MenuScreen extends Screen {
    private static final String ALL = "All", RECENT = "Recent";
    private static final int SIDE = 110, TOP = 34, RUN = 46, COPY = 36;
    private static String lastTab = ALL;
    private static final Map<String, String> searches = new HashMap<>();

    /** Where a command's row is on screen; header is the section title drawn above it, or null. */
    private record Row(Library.Entry entry, int y, int h, String header) {}

    private Library library;
    private EditBox search;
    private List<Library.Entry> shown = List.of();
    private int selected, scroll, tabScroll, contentHeight;
    private String copied = "";

    /** text: words to search every tab for, or "" to open on the tab you left. */
    public MenuScreen(String text) {
        super(Component.literal("Command Menu"));
        if (!text.isEmpty()) {
            lastTab = ALL;
            searches.put(ALL, text);
        }
    }

    /** Opens the given tab next time (and now, if the menu is opened after this). */
    public static void showTab(String tab, String text) {
        lastTab = tab;
        searches.put(tab, text);
    }

    @Override
    protected void init() {
        library = Library.load();
        if (!tabs().contains(lastTab)) lastTab = ALL;
        int w = Math.min(220, width / 2);
        search = new EditBox(font, width - w - 12, 11, w, 18, Component.literal("Search"));
        search.setValue(searches.getOrDefault(lastTab, ""));
        search.setHint(Component.literal("Search " + lastTab));
        search.setResponder(s -> {
            searches.put(lastTab, s);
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

    private List<Library.Entry> matches(List<Library.Entry> from, String text) {
        String[] words = text.split("\\s+");
        return from.stream().filter(e -> {
            String hay = (e.code() + " " + e.name() + " " + e.desc() + " " + e.tab() + " " + e.section() + " "
                    + String.join(" ", e.run())).toLowerCase(Locale.ROOT);
            for (String word : words) if (!hay.contains(word)) return false;
            return true;
        }).toList();
    }

    private String searchText() {
        return search.getValue().trim().toLowerCase(Locale.ROOT);
    }

    private void filter() {
        String text = searchText();
        List<Library.Entry> from;
        if (lastTab.equals(ALL)) from = library.entries();
        else if (lastTab.equals(RECENT)) from = Runner.recent().stream().map(library::find).filter(Objects::nonNull).toList();
        else from = library.tabs().get(lastTab);
        shown = matches(from, text);
        // an exact or leading codeword match goes first, so Enter runs what you typed
        if (!text.isEmpty())
            shown = shown.stream().sorted(Comparator.comparingInt((Library.Entry e) ->
                    e.code().equals(text) ? 0 : e.code().startsWith(text) ? 1 : 2)).toList();
        selected = Mth.clamp(selected, 0, Math.max(0, shown.size() - 1));
    }

    private int listWidth() {
        return width - SIDE - 16;
    }

    private List<FormattedCharSequence> descLines(Library.Entry e) {
        List<FormattedCharSequence> lines = font.split(Component.literal(e.desc()), listWidth() - RUN - COPY - 28);
        return lines.size() > 2 ? lines.subList(0, 2) : lines;
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        boolean sections = !lastTab.equals(ALL) && !lastTab.equals(RECENT) && searchText().isEmpty();
        String section = "";
        int y = TOP + 4 - scroll;
        for (Library.Entry e : shown) {
            String header = sections && !e.section().isEmpty() && !e.section().equals(section) ? e.section() : null;
            if (header != null) {
                section = header;
                y += 14;
            }
            int h = 27 + 10 * Math.max(1, descLines(e).size());
            rows.add(new Row(e, y, h, header));
            y += h;
        }
        contentHeight = y + scroll - TOP;
        return rows;
    }

    private boolean usable(Library.Entry e) {
        return minecraft.player != null ? Runner.available(e) : e.world() != null;
    }

    /** x, y of the Run button of a row; Copy sits left of it. */
    private int runX() {
        return SIDE + 8 + listWidth() - RUN - 4;
    }

    private static int buttonY(Row row) {
        return row.y() + row.h() - 19;
    }

    private void button(GuiGraphics g, int x, int y, int w, String label, boolean on, int mouseX, int mouseY) {
        boolean over = on && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 13;
        g.fill(x, y, x + w, y + 13, !on ? 0xFF30363D : over ? 0xFF3F9C84 : 0xFF2F6F5E);
        g.drawCenteredString(font, label, x + w / 2, y + 3, on ? 0xFFFFFFFF : 0xFF7D8590);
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
            boolean on = tab.equals(lastTab);
            boolean over = mouseX < SIDE && mouseY >= y && mouseY < y + 18 && mouseY >= TOP;
            if (on || over) g.fill(4, y, SIDE - 4, y + 18, on ? 0xFF2F6F5E : 0x40FFFFFF);
            g.drawString(font, font.plainSubstrByWidth(tab, SIDE - 16), 10, y + 5, on ? 0xFFFFFFFF : 0xFFC9D1D9);
            y += 20;
        }
        g.disableScissor();

        int x = SIDE + 8, w = listWidth();
        int bottom = height - 14;
        g.enableScissor(x, TOP + 2, x + w, bottom);
        List<Row> rows = rows();
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            Library.Entry e = row.entry();
            int top = row.y(), h = row.h();
            if (top + h <= TOP || top - 14 >= bottom) continue;
            if (row.header() != null) g.drawString(font, row.header(), x + 2, top - 10, 0xFFFFD166);
            boolean usable = usable(e);
            boolean over = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + h - 3 && mouseY < bottom && mouseY > TOP;
            g.fill(x, top, x + w, top + h - 3, over ? 0xE02A323D : 0xC01C222B);
            if (i == selected) g.fill(x, top, x + 2, top + h - 3, 0xFFFFD166);
            int codeWidth = font.width(e.code());
            g.fill(x + w - codeWidth - 12, top + 2, x + w - 4, top + 13, 0xFF3A3320);
            g.drawString(font, e.code(), x + w - codeWidth - 8, top + 4, 0xFFFFD166);
            g.drawString(font, font.plainSubstrByWidth(e.name() + (e.world() != null ? "  [world]" : ""), w - codeWidth - 26),
                    x + 8, top + 4, usable ? 0xFFFFFFFF : 0xFF7D8590);
            int line = top + 14;
            for (FormattedCharSequence s : descLines(e)) {
                g.drawString(font, s, x + 8, line, usable ? 0xFFADB5BD : 0xFF656C76);
                line += 10;
            }
            String usage = usable ? "Usage: " + e.usage()
                    : minecraft.player == null ? "Join a world first" : "Not available in this world: " + e.usage();
            g.drawString(font, font.plainSubstrByWidth(usage, w - RUN - COPY - 24), x + 8, top + h - 13, usable ? 0xFF5FB49C : 0xFFB0706A);
            button(g, runX(), buttonY(row), RUN, e.needsDetail() ? "Run..." : "Run", usable, mouseX, mouseY);
            button(g, runX() - COPY - 4, buttonY(row), COPY, copied.equals(e.code()) ? "Done" : "Copy", true, mouseX, mouseY);
        }
        g.disableScissor();

        if (shown.isEmpty()) {
            int elsewhere = searchText().isEmpty() || lastTab.equals(ALL) ? 0 : matches(library.entries(), searchText()).size();
            String empty = library.entries().isEmpty() ? "Nothing listed yet. Add .json files to config/commandmenu/"
                    : elsewhere > 0 ? "Nothing in this tab. " + elsewhere + " match in All."
                    : lastTab.equals(RECENT) ? "Nothing run yet." : "Nothing matches.";
            g.drawString(font, empty, x + 8, TOP + 10, 0xFFADB5BD);
        }
        String foot = library.problems().isEmpty()
                ? "Run: run it    Copy: copy its name    Click a row: details    Enter: run first    /menu <name>"
                : "Problem: " + library.problems().getFirst();
        g.drawString(font, font.plainSubstrByWidth(foot, w), x, height - 11, library.problems().isEmpty() ? 0xFF7D8590 : 0xFFFF7B72);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX < SIDE && mouseY > TOP) {
            int i = (int) ((mouseY - TOP - 4 + tabScroll) / 20);
            if (i >= 0 && i < tabs().size()) {
                lastTab = tabs().get(i);
                scroll = selected = 0;
                rebuildWidgets(); // the tab's own search comes back
            }
            return true;
        }
        if (mouseY > TOP && mouseY < height - 14) {
            List<Row> rows = rows();
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                if (mouseX < SIDE + 8 || mouseX >= SIDE + 8 + listWidth() || mouseY < row.y() || mouseY >= row.y() + row.h() - 3) continue;
                selected = i;
                boolean onButtons = mouseY >= buttonY(row) && mouseY < buttonY(row) + 13;
                if (onButtons && mouseX >= runX() - COPY - 4 && mouseX < runX() - 4) {
                    minecraft.keyboardHandler.setClipboard(row.entry().code());
                    copied = row.entry().code();
                } else if (onButtons && mouseX >= runX() && mouseX < runX() + RUN) {
                    if (usable(row.entry())) pick(row.entry(), hasShiftDown());
                } else {
                    minecraft.setScreen(new DetailScreen(row.entry(), this));
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void pick(Library.Entry e, boolean stay) {
        if (e.needsDetail()) {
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
            Row row = rows().get(selected);
            int below = row.y() + row.h() - (height - 16);
            int above = TOP + 18 - row.y();
            if (below > 0) scroll += below;
            else if (above > 0) scroll = Math.max(0, scroll - above);
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && !shown.isEmpty()) {
            if (usable(shown.get(selected))) pick(shown.get(selected), hasShiftDown());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** Opens chat with the command typed in, to change it before sending. */
    static void editInChat(String command) {
        Minecraft.getInstance().setScreen(new ChatScreen(command.startsWith("/") ? command : "/" + command));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
