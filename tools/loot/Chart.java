import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.aleksey.hordes.loot.LootRoller;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.*;
import java.util.stream.*;

/** Rolls every container at every tier and danger with the game's roller and writes the counts as JSON. Run by chart.py. */
public class Chart {
    static final Pattern GUN = Pattern.compile("GunId:\"tacz:(\\w+)\""), AMMO = Pattern.compile("^tacz:ammo\\[.*AmmoId:\"tacz:(\\w+)\""),
            PART = Pattern.compile("^tacz:attachment\\[.*AttachmentId:\"tacz:(\\w+)\"");
    /** Shared pools that other pools roll into; no block of their own. */
    static final Set<String> SHARED = Set.of("food", "meds", "meds_basic", "materials", "tools");

    static String key(LootRoller.Drop d) {
        Matcher m;
        if (d.isGun() && (m = GUN.matcher(d.spec())).find()) return "gun:" + m.group(1);
        if ((m = AMMO.matcher(d.spec())).find()) return "ammo:" + m.group(1);
        if ((m = PART.matcher(d.spec())).find()) return "part:" + m.group(1);
        return d.spec().replaceAll("\\[.*", "");
    }

    static String group(String k) {
        String id = k.substring(k.indexOf(':') + 1);
        if (k.startsWith("gun:")) return "Guns";
        if (k.startsWith("ammo:")) return "Ammo";
        if (k.startsWith("part:") || id.equals("gun_repair_kit") || id.equals("bandoleer")) return "Gun parts & kit";
        if (id.matches("(military_h\\d|leather|iron)_(helmet|chestplate|leggings|boots)")) return "Armor";
        if (k.startsWith("triage:") || id.matches("herbal_.*|sterile_gauze|wound_gel|plaster_cast|hemostatic_dressing|.*_injector|bone_knit_serum|combat_stim|cigarette|vodka")) return "Medicine & stress";
        if (id.matches("bread|baked_potato|carrot|apple|poisonous_potato|.*_soup|.*_stew|cooked_.*|golden_carrot|golden_apple|.*_rations|.*_meal|siege_feast|melon_slice|sweet_berries|honey_bottle|milk_bucket|egg|rotten_flesh|sugar")) return "Food";
        if (id.matches(".*_ingot|coal|gunpowder|redstone|diamond|netherite_scrap|andesite_alloy|precision_mechanism|component_steel|alloy_.*|.*_control_circuit|tnt|fire_charge")) return "Materials";
        return "Tools & junk";
    }

    static final class Stat { int hits, min = Integer.MAX_VALUE, max; long total; }

    public static void main(String[] a) throws Exception {
        Map<String, JsonElement> files = new HashMap<>();
        try (var ds = Files.newDirectoryStream(Path.of(a[0]), "*.json")) {
            for (Path p : ds) files.put(p.getFileName().toString().replace(".json", ""), JsonParser.parseString(Files.readString(p)));
        }
        LootRoller r = new LootRoller(files);
        if (!r.brokenReferences().isEmpty()) throw new IllegalStateException("broken: " + r.brokenReferences());
        int samples = Integer.parseInt(a[1]);
        Map<String, Object> out = new ConcurrentHashMap<>();
        List<String> tables = r.tableNames().stream().filter(t -> !SHARED.contains(t)).sorted().toList();
        IntStream.range(0, tables.size() * 28).parallel().forEach(j -> {
            String table = tables.get(j / 28);
            int tier = j % 28 / 4, danger = j % 4;
            SplittableRandom rnd = new SplittableRandom(1000 + j);
            Map<String, Stat> items = new HashMap<>(), groups = new HashMap<>();
            Map<String, Integer> here = new HashMap<>();
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < samples; i++) {
                here.clear(); seen.clear();
                for (LootRoller.Drop d : r.roll(table, new LootRoller.Context(tier, danger), rnd)) here.merge(key(d), d.count(), Integer::sum);
                for (var e : here.entrySet()) {
                    Stat s = items.computeIfAbsent(e.getKey(), k -> new Stat());
                    int n = e.getValue();
                    s.hits++; s.total += n; s.min = Math.min(s.min, n); s.max = Math.max(s.max, n);
                    if (seen.add(group(e.getKey()))) groups.computeIfAbsent(group(e.getKey()), k -> new Stat()).hits++;
                }
            }
            List<Object[]> rows = new ArrayList<>(); // key, group, containers with it, min, max, total items
            items.forEach((k, s) -> rows.add(new Object[] {k, group(k), s.hits, s.min, s.max, s.total}));
            Map<String, Integer> g = new HashMap<>();
            groups.forEach((k, s) -> g.put(k, s.hits));
            out.put(table + "|" + tier + "|" + danger, Map.of("rows", rows, "groups", g));
        });
        System.out.println(new Gson().toJson(Map.of("samples", samples, "tables", tables, "data", out)));
    }
}
