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
import net.neoforged.fml.loading.FMLPaths;

/** What the pack lists in config/commandmenu/*.json. Read again every time, so edits show without a restart. */
public record Library(Map<String, List<Library.Entry>> tabs, List<String> problems) {
    /** A blank in a command: {name=default} or {name=one|two|three}. */
    static final Pattern BLANK = Pattern.compile("\\{([A-Za-z][A-Za-z ]*)=([^{}]*)\\}");

    public record Blank(String name, List<String> choices) {
        public String first() {
            return choices.getFirst();
        }
    }

    public record Entry(String tab, String code, String name, String desc, String check, List<String> run,
                        String world, String gamemode, boolean confirm) {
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

    public static Library load() {
        record Tab(String name, int order, String file, List<Entry> entries) {}
        List<Tab> read = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        if (Files.isDirectory(folder())) {
            try (Stream<Path> files = Files.list(folder())) {
                for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                    String fileName = file.getFileName().toString();
                    try {
                        JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                        String tab = json.get("tab").getAsString();
                        List<Entry> entries = new ArrayList<>();
                        for (JsonElement e : json.getAsJsonArray("entries")) entries.add(entry(tab, e.getAsJsonObject()));
                        read.add(new Tab(tab, json.has("order") ? json.get("order").getAsInt() : 100, fileName, entries));
                    } catch (IOException | RuntimeException e) {
                        problems.add(fileName + ": " + e.getMessage());
                    }
                }
            } catch (IOException e) {
                problems.add(e.getMessage());
            }
        }
        read.sort(Comparator.comparingInt(Tab::order).thenComparing(Tab::file));
        Map<String, List<Entry>> tabs = new LinkedHashMap<>();
        Map<String, Entry> codes = new LinkedHashMap<>();
        for (Tab tab : read)
            for (Entry e : tab.entries()) {
                if (codes.putIfAbsent(e.code(), e) != null) problems.add("Codeword used twice: " + e.code());
                else tabs.computeIfAbsent(tab.name(), n -> new ArrayList<>()).add(e);
            }
        return new Library(tabs, problems);
    }

    private static Entry entry(String tab, JsonObject o) {
        List<String> run = new ArrayList<>();
        if (o.get("run").isJsonArray()) o.getAsJsonArray("run").forEach(line -> run.add(line.getAsString()));
        else run.add(o.get("run").getAsString());
        String code = o.get("code").getAsString().toLowerCase(Locale.ROOT);
        if (!code.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("codeword '" + code + "' may only use a-z, 0-9, - and _");
        return new Entry(tab, code, o.get("name").getAsString(), text(o, "desc"), text(o, "check"), List.copyOf(run),
                o.has("world") ? o.get("world").getAsString() : null,
                o.has("gamemode") ? o.get("gamemode").getAsString() : "creative",
                o.has("confirm") && o.get("confirm").getAsBoolean());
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
