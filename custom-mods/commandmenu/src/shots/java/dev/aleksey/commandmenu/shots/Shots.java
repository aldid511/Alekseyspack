package dev.aleksey.commandmenu.shots;

import dev.aleksey.commandmenu.DetailScreen;
import dev.aleksey.commandmenu.Library;
import dev.aleksey.commandmenu.MenuScreen;
import dev.aleksey.commandmenu.Runner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.ClientCommandHandler;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opens the menu at the title screen, makes a playtest world from it, takes pictures and quits. */
@Mod("commandmenushots")
public final class Shots {
    /** Needs no other mod, so it can really run here. */
    private static final String WORLD_ENTRY = "pt-empty";
    private final Deque<Runnable> steps = new ArrayDeque<>();
    private final Minecraft mc = Minecraft.getInstance();
    private boolean started;
    private int wait = 60;
    private boolean loading;

    public Shots() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void plan() {
        shot("1-title");
        steps.add(() -> mc.setScreen(new MenuScreen("")));
        shot("2-menu-title-screen");
        steps.add(() -> Runner.runInNewWorld(Library.load().find(WORLD_ENTRY), List.of()));
        steps.add(() -> {
            loading = true;
            wait = 100;
        });
        steps.add(() -> {
            System.out.println("SHOTS in world: " + (mc.player != null) + ", gamemode " + mc.gameMode.getPlayerMode()
                    + ", day time " + mc.level.getDayTime() % 24000 + ", still running " + Runner.busy());
            if (mc.level.getDayTime() % 24000 != 6000) throw new IllegalStateException("the playtest steps did not run");
        });
        steps.add(this::checkAll);
        steps.add(() -> mc.player.connection.sendCommand("menu"));
        shot("3-menu");
        steps.add(this::listAll);
        steps.add(() -> {
            MenuScreen.showTab("Aleksey's Hordes", "");
            mc.setScreen(new MenuScreen(""));
        });
        shot("4-mod-tab");
        steps.add(() -> {
            MenuScreen.showTab("Aleksey's Hordes", "loot");
            mc.setScreen(new MenuScreen(""));
        });
        shot("4b-mod-search");
        steps.add(() -> {
            Library.Entry fields = Library.load().entries().stream().filter(e -> e.code().equals("horde-loot-list-container-tier")).findFirst().orElseThrow();
            mc.setScreen(new DetailScreen(fields, null));
        });
        shot("6-fields");
        steps.add(() -> mc.setScreen(new DetailScreen(Library.load().find("pt-hotzone"), null)));
        shot("5-playtest");
        steps.add(() -> mc.setScreen(null));
        steps.add(() -> mc.player.connection.sendCommand("menu time 13000"));
        steps.add(() -> wait = 40);
        steps.add(() -> {
            long time = mc.level.getDayTime() % 24000;
            System.out.println("SHOTS /menu time 13000 -> day time " + time);
            if (time != 13000) throw new IllegalStateException("/menu codeword value did not run");
        });
    }

    /** Every command the pack lists, with every choice, must exist in the game. Needs the pack's mods in run-shots/mods. */
    private void checkAll() {
        var server = mc.getSingleplayerServer();
        var source = server.createCommandSourceStack();
        int checked = 0;
        for (Library.Entry entry : Library.load().entries()) {
            List<String> first = entry.blanks().stream().map(Library.Blank::first).toList();
            List<List<String>> fills = new ArrayList<>(List.of(first));
            for (int i = 0; i < first.size(); i++)
                for (String choice : entry.blanks().get(i).choices()) {
                    List<String> other = new ArrayList<>(first);
                    other.set(i, choice);
                    fills.add(other);
                }
            if (entry.auto()) continue; // read from the game itself
            for (List<String> values : fills)
                for (String line : entry.filled(values)) {
                    String command = line.replaceFirst("^/", "");
                    if (command.startsWith("wait ")) continue;
                    checked++;
                    var parsed = server.getCommands().getDispatcher().parse(command, source);
                    boolean ok = !parsed.getReader().canRead() && parsed.getContext().getLastChild().getCommand() != null;
                    if (!ok) { // a client command
                        var client = ClientCommandHandler.getDispatcher().parse(command, ClientCommandHandler.getSource());
                        ok = !client.getReader().canRead() && client.getContext().getLastChild().getCommand() != null;
                    }
                    if (ok && command.startsWith("function "))
                        ok = server.getFunctions().get(ResourceLocation.parse(command.substring(9))).isPresent();
                    if (!ok) System.out.println("SHOTS bad command " + entry.code() + ": " + command);
                }
        }
        System.out.println("SHOTS checked " + checked + " commands");
    }

    private void listAll() {
        Library library = Library.load();
        library.tabs().forEach((tab, list) -> System.out.println("SHOTS tab " + tab + ": " + list.stream().filter(e -> !e.auto()).count()
                + " described, " + list.stream().filter(Library.Entry::auto).count() + " found in the game"));
        library.entries().stream().filter(Library.Entry::auto).forEach(e -> System.out.println("SHOTS found " + e.code() + " = " + e.usage()));
        System.out.println("SHOTS problems " + library.problems());
    }

    private void shot(String name) {
        steps.add(() -> wait = 20);
        steps.add(() -> {
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Files.createDirectories(Path.of("shots"));
                image.writeToFile(Path.of("shots", name + ".png"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void tick(ClientTickEvent.Post event) {
        if (!started) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            started = true;
            plan();
        }
        if (loading) { // until the new world is up and the playtest steps have run
            if (mc.player == null || mc.screen != null || Runner.busy()) return;
            loading = false;
        }
        if (--wait > 0 || mc.getOverlay() != null) return;
        wait = 2;
        Runnable step = steps.poll();
        if (step == null) {
            System.out.println("SHOTS done");
            mc.stop();
        } else step.run();
    }
}
