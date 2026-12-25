package dev.aleksey.commandmenu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModInfo;

/**
 * The tabs: one per mod that ships commandmenu.json (or is named by a pack file's "mod"), then the pack's other
 * tabs from config/commandmenu/*.json. Read again every time, so edits show without a restart.
 */
public record Library(Map<String, List<Library.Entry>> tabs, List<String> problems) {
    /** A blank in a command: {name=default} or {name=one|two|three}. */
    static final Pattern BLANK = Pattern.compile("\\{([A-Za-z][A-Za-z ]*)=([^{}]*)\\}");

    public record Blank(String name, List<String> choices) {
        public String first() {
            return choices.getFirst();
        }
    }

    /** tab is the mod's name for a mod's entries (section is then the file's "tab"); auto = read from the game, not described. */
    public record Entry(String tab, String section, String code, String name, String desc, String check, List<String> run,
                        String world, String gamemode, boolean confirm, boolean auto) {
        /** How to type it, blanks shown as <name> or <one|two>. */
        public String usage() {
            if (run.size() > 1) {
                StringBuilder s = new StringBuilder("/menu " + code);
                for (Blank blank : blanks()) s.append(" [").append(blank.name()).append(']');
                return s.toString();
            }
            String line = run.getFirst().strip();
            return (line.startsWith("/") ? "" : "/") + BLANK.matcher(line).replaceAll(found -> Matcher.quoteReplacement(
                    "<" + (found.group(2).contains("|") && found.group(2).length() <= 40 ? found.group(2) : found.group(1)) + ">"));
        }

        public List<Blank> blanks() {
            Map<String, Blank> found = new LinkedHashMap<>();
            for (String line : run) {
                Matcher m = BLANK.matcher(line);
                while (m.find()) found.putIfAbsent(m.group(1), new Blank(m.group(1), List.of(m.group(2).split("\\|", -1))));
            }
            return List.copyOf(found.values());
        }

        /** The steps with the blanks filled; values come in the order of blanks(). */
        public List<String> filled(List<String> values) {
            List<Blank> blanks = blanks();
            return run.stream().map(line -> BLANK.matcher(line).replaceAll(found -> {
                for (int i = 0; i < blanks.size(); i++)
                    if (blanks.get(i).name().equals(found.group(1)))
                        return Matcher.quoteReplacement(i < values.size() ? values.get(i) : blanks.get(i).first());
                return "";
            })).toList();
        }

        public boolean needsDetail() {
            return confirm || world != null || !check.isEmpty() || !blanks().isEmpty();
        }
    }

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve("commandmenu");
    }

    /** One .json file: from config/commandmenu, or commandmenu.json inside a mod's jar. */
    private record Source(String file, String mod, String section, int order, List<String> roots, List<JsonObject> entries) {}

    public static Library load() {
        List<Source> sources = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        // the pack's files first, so they can describe a mod's command better than the mod does
        if (Files.isDirectory(folder())) {
            try (Stream<Path> files = Files.list(folder())) {
                for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList())
                    read(file, file.getFileName().toString(), null, sources, problems);
            } catch (IOException e) {
                problems.add(e.getMessage());
            }
        }
        for (IModInfo mod : ModList.get().getMods()) {
            Path file = mod.getOwningFile().getFile().findResource("commandmenu.json");
            if (Files.exists(file)) read(file, mod.getModId() + " commandmenu.json", mod.getModId(), sources, problems);
        }
        sources.sort(Comparator.comparingInt(Source::order)); // stable: the pack's files stay ahead of the jar's

        Map<String, List<Entry>> mods = new LinkedHashMap<>(), others = new LinkedHashMap<>();
        Map<String, Entry> codes = new LinkedHashMap<>();
        Map<String, List<String>> roots = new LinkedHashMap<>(); // mod tab -> its command names
        for (Source source : sources) {
            String modTab = source.mod() == null ? null : modName(source.mod());
            if (modTab != null) {
                mods.computeIfAbsent(modTab, n -> new ArrayList<>());
                roots.computeIfAbsent(modTab, n -> new ArrayList<>()).addAll(source.roots());
            }
            for (JsonObject json : source.entries()) {
                try {
                    String tab = modTab != null ? modTab : source.section();
                    Entry e = entry(tab, modTab != null ? source.section() : "", json);
                    if (codes.putIfAbsent(e.code(), e) != null) problems.add("Codeword used twice: " + e.code());
                    else (modTab != null ? mods : others).computeIfAbsent(tab, n -> new ArrayList<>()).add(e);
                } catch (RuntimeException e) {
                    problems.add(source.file() + ": " + e.getMessage());
                }
            }
        }
        roots.forEach((tab, names) -> Discovery.add(tab, names, codes, mods.get(tab)));
        mods.values().removeIf(List::isEmpty);
        others.forEach((tab, list) -> mods.computeIfAbsent(tab, n -> new ArrayList<>()).addAll(list));
        return new Library(mods, problems);
    }

    private static void read(Path file, String label, String jarMod, List<Source> sources, List<String> problems) {
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            String mod = jarMod != null ? jarMod : json.has("mod") ? json.get("mod").getAsString() : null;
            String section = text(json, "tab");
            if (mod == null && section.isEmpty()) throw new IllegalArgumentException("needs \"tab\" or \"mod\"");
            List<String> roots = new ArrayList<>();
            if (json.has("roots")) json.getAsJsonArray("roots").forEach(r -> roots.add(r.getAsString()));
            List<JsonObject> entries = new ArrayList<>();
            if (json.has("entries")) json.getAsJsonArray("entries").forEach(e -> entries.add(e.getAsJsonObject()));
            sources.add(new Source(label, mod, section, json.has("order") ? json.get("order").getAsInt() : 100, roots, entries));
        } catch (IOException | RuntimeException e) {
            problems.add(label + ": " + e.getMessage());
        }
    }

    private static String modName(String id) {
        return ModList.get().getModContainerById(id).map(c -> c.getModInfo().getDisplayName()).orElse(id);
    }

    private static Entry entry(String tab, String section, JsonObject o) {
        List<String> run = new ArrayList<>();
        if (o.get("run").isJsonArray()) o.getAsJsonArray("run").forEach(line -> run.add(line.getAsString()));
        else run.add(o.get("run").getAsString());
        String code = o.get("code").getAsString().toLowerCase(Locale.ROOT);
        if (!code.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("codeword '" + code + "' may only use a-z, 0-9, - and _");
        return new Entry(tab, section, code, o.get("name").getAsString(), text(o, "desc"), text(o, "check"), List.copyOf(run),
                o.has("world") ? o.get("world").getAsString() : null,
                o.has("gamemode") ? o.get("gamemode").getAsString() : "creative",
                o.has("confirm") && o.get("confirm").getAsBoolean(), false);
    }

    private static String text(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsString() : "";
    }

    public List<Entry> entries() {
        return tabs.values().stream().flatMap(List::stream).toList();
    }

    public Entry find(String code) {
        String wanted = code.toLowerCase(Locale.ROOT);
        return entries().stream().filter(e -> e.code().equals(wanted)).findFirst().orElse(null);
    }
}
