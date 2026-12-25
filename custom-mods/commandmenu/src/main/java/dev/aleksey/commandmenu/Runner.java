package dev.aleksey.commandmenu;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.ClientCommandHandler;

/**
 * Sends an entry's steps as if typed, one a tick. "wait 40" pauses 40 ticks (2 s); a line without a
 * leading slash that is not a wait is sent as a command too.
 */
public final class Runner {
    private static final Deque<String> steps = new ArrayDeque<>();
    private static int wait;
    private static boolean newWorld;

    private Runner() {}

    public static boolean busy() {
        return !steps.isEmpty();
    }

    /** Runs the entry in the world you are in. */
    public static void run(Library.Entry entry, List<String> values) {
        if (Minecraft.getInstance().player == null) return;
        remember(entry.code());
        steps.clear();
        steps.addAll(entry.filled(values));
        wait = 0;
        newWorld = false;
    }

    /** Leaves what you are in, makes a fresh world with cheats on and runs the entry there. */
    public static void runInNewWorld(Library.Entry entry, List<String> values) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            mc.level.disconnect();
            mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        }
        remember(entry.code());
        steps.clear();
        steps.addAll(entry.filled(values));
        wait = 40;
        newWorld = true;
        String name = "Playtest " + entry.code() + " " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH.mm.ss"));
        boolean flat = !"normal".equals(entry.world());
        mc.createWorldOpenFlows().createFreshLevel(name,
                new LevelSettings(name, GameType.byName(entry.gamemode(), GameType.CREATIVE), false, Difficulty.NORMAL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT),
                new WorldOptions(flat ? 4242L : WorldOptions.randomSeed(), !flat, false),
                reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(flat ? WorldPresets.FLAT : WorldPresets.NORMAL)
                        .value().createWorldDimensions(),
                new TitleScreen());
    }

    static void tick(Minecraft mc) {
        if (steps.isEmpty()) return;
        if (mc.player == null) {
            // Still loading a new world: keep the steps. Gave up or left the world: drop them.
            if (!newWorld || mc.screen instanceof TitleScreen) steps.clear();
            return;
        }
        if (newWorld && mc.screen != null) return; // the loading screen
        if (wait > 0) {
            wait--;
            return;
        }
        newWorld = false;
        String step = steps.poll().strip();
        if (step.matches("wait \\d+")) wait = Integer.parseInt(step.substring(5));
        else mc.player.connection.sendCommand(step.startsWith("/") ? step.substring(1) : step);
    }

    /** False when a command of the entry does not exist here (mod missing) or you may not use it. */
    static boolean available(Library.Entry entry) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || Boolean.getBoolean("commandmenu.noCheck")) return true;
        for (String line : entry.run()) {
            String root = line.strip().replaceFirst("^/", "").split(" ")[0];
            if (root.equals("wait")) continue;
            if (mc.getConnection().getCommands().getRoot().getChild(root) == null
                    && (ClientCommandHandler.getDispatcher() == null || ClientCommandHandler.getDispatcher().getRoot().getChild(root) == null))
                return false;
        }
        return true;
    }

    private static Path recentFile() {
        return Library.folder().resolve("recent.txt");
    }

    /** Codewords used lately, newest first. */
    static List<String> recent() {
        try {
            return new ArrayList<>(Files.readAllLines(recentFile()));
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    private static void remember(String code) {
        List<String> list = recent();
        list.remove(code);
        list.addFirst(code);
        try {
            Files.createDirectories(Library.folder());
            Files.write(recentFile(), list.subList(0, Math.min(20, list.size())));
        } catch (IOException ignored) {
            // the Recent tab is a convenience; running the command matters more
        }
    }
}
