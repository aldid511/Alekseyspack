package dev.aleksey.hordes.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * Rolls what a container holds. No Minecraft types, so tools/loot/Report.java can check the balance offline with the same
 * code. The pools are data/alekseyshordes/scavenge/*.json (written by scripts/gen-loot-tables.py, which explains the format).
 */
public final class LootRoller {
    /** Everything after the campaign. Its weeks use their horde tier, 0 to 5. */
    public static final int ENDLESS = 6;
    /** Extra stacks per danger step, extra weight per step for uncommon, rare and epic, extra chance per step for finds. */
    private static final double DANGER_ROLLS = 0.12, DANGER_FINDS = 0.30;
    private static final double[] DANGER_WEIGHT = {0, 0.3, 0.6, 1.0};
    /** Chance that one piece of gear is a tier ahead, by danger. Never more than one tier, and never past the campaign. */
    private static final double[] AHEAD = {0, 0, 0.04, 0.10};
    /** Most gear is of this week's tier, some is older. */
    private static final double SAME_TIER = 0.65, ONE_BEHIND = 0.90, AMMO_SAME = 0.75;
    /** An ammo stack fits a gun the searcher carries this often, if the week has that ammo. */
    private static final double WANTED_AMMO = 0.35;
    /** After this many containers without a gun, each one more adds this much chance for one. */
    private static final int DRY_FREE = 12;
    private static final double DRY_STEP = 0.04;

    /** What the searcher and the place add to a roll. amount scales the number of stacks (config, group size, restock), place is where it is ({@link #placeOf}). */
    public record Context(int tier, int danger, double amount, Set<String> wantedAmmo, int dry, int week, String place) {
        /** No calendar week (week 0): full ammo stacks. */
        public Context(int tier, int danger, double amount, String place) { this(tier, danger, amount, Set.of(), 0, 0, place); }
    }

    /** One stack to hand out. spec is a /give item, rarity 0 to 3, wear the percent range of a gun (0, 0 for others). */
    /** Least wear, in percent, of junk guns. */
    private static final int JUNK_GUN_WORN = 60;

    public record Drop(String spec, int count, int rarity, int gearTier, int wearMin, int wearMax) {
        public boolean isGun() { return gearTier >= 0; }
    }

    private record Entry(String id, int weight, double chance, int min, int max, int tierMin, int tierMax, int rarity) {
        boolean in(int tier) { return tier >= tierMin && tier <= tierMax; }
    }

    private record Table(int min, int max, List<Entry> entries, List<Entry> chances) {}

    private record Gun(String id, int tier, int weight, String kind, String ammo, int mag, String mode) {}

    private record Part(String id, int tier, int weight, int min, int max) {}

    /** What kind of place a building is: what its template or structure begins with, or the zone it stands in. */
    private record Place(String name, List<String> templates, List<String> structures, List<String> zones) {}

    private final Map<String, Table> tables = new HashMap<>();
    private final List<Place> places = new ArrayList<>();
    /** Place, container as drawn, container that stands there instead: share. */
    private final Map<String, Map<String, Map<String, Double>>> lockers = new HashMap<>();
    private final List<Gun> guns = new ArrayList<>();
    private final List<List<Part>> ammo = new ArrayList<>();
    private final Map<String, List<Part>> parts = new HashMap<>();
    private final List<Double> ammoByWeek = new ArrayList<>();
    private final Map<String, String> gunAmmo = new HashMap<>();

    /** files: name without folder and .json. */
    public LootRoller(Map<String, JsonElement> files) {
        files.forEach((name, json) -> {
            JsonObject o = json.getAsJsonObject();
            if (name.equals("_gear")) { gear(o); return; }
            if (name.equals("_places")) { places(o); return; }
            int[] rolls = range(o.get("rolls").getAsString());
            tables.put(name, new Table(rolls[0], rolls[1], entries(o.getAsJsonArray("entries")), entries(o.getAsJsonArray("chances"))));
        });
    }

    private void gear(JsonObject o) {
        for (JsonElement e : o.getAsJsonArray("guns")) {
            JsonObject g = e.getAsJsonObject();
            guns.add(new Gun(g.get("id").getAsString(), g.get("tier").getAsInt(), g.get("w").getAsInt(), g.get("kind").getAsString(),
                    g.get("ammo").getAsString(), g.get("mag").getAsInt(), g.get("mode").getAsString()));
            gunAmmo.put(g.get("id").getAsString(), g.get("ammo").getAsString());
        }
        for (JsonElement e : o.getAsJsonArray("ammo_by_week")) ammoByWeek.add(e.getAsDouble());
        for (JsonElement e : o.getAsJsonArray("ammo")) ammo.add(parts(e.getAsJsonArray()));
        for (String k : List.of("heavy", "sights", "magazines", "bayonets", "armor")) parts.put(k, parts(o.getAsJsonArray(k)));
    }

    private void places(JsonObject o) {
        o.getAsJsonObject("places").entrySet().forEach(e -> {
            JsonObject p = e.getValue().getAsJsonObject();
            places.add(new Place(e.getKey(), strings(p, "templates"), strings(p, "structures"), strings(p, "zones")));
        });
        o.getAsJsonObject("lockers").entrySet().forEach(place -> place.getValue().getAsJsonObject().entrySet().forEach(from -> from.getValue().getAsJsonObject().entrySet().forEach(to ->
                lockers.computeIfAbsent(place.getKey(), k -> new HashMap<>()).computeIfAbsent(from.getKey(), k -> new LinkedHashMap<>()).put(to.getKey(), to.getValue().getAsDouble()))));
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) for (JsonElement e : o.getAsJsonArray(key)) out.add(e.getAsString());
        return out;
    }

    /** The kind of place with this building template and structure (empty = no building of ours) in this zone (or empty). */
    public String placeOf(String template, String structure, String zone) {
        for (Place p : places) if (!template.isEmpty() && p.templates().stream().anyMatch(template::startsWith)) return p.name();
        for (Place p : places) if (!structure.isEmpty() && p.structures().stream().anyMatch(structure::startsWith)) return p.name();
        for (Place p : places) if (p.zones().contains(zone)) return p.name();
        return structure.isEmpty() ? "street" : "home";
    }

    public List<String> placeNames() {
        List<String> out = new ArrayList<>(places.stream().map(Place::name).toList());
        out.add("home");
        out.add("street");
        return out;
    }

    /** What stands in this place where a container of that name was drawn; roll is 0 to 1. */
    public String standsThere(String place, String container, double roll) {
        for (var e : lockers.getOrDefault(place, Map.of()).getOrDefault(container, Map.of()).entrySet()) {
            roll -= e.getValue();
            if (roll < 0) return e.getKey();
        }
        return container;
    }

    /** The pool that counts in this place: "clothes-police" for "clothes" if there is one, else the pool itself. */
    public String pool(String table, String place) {
        String own = table + "-" + place;
        return tables.containsKey(own) ? own : table;
    }

    private static List<Part> parts(JsonArray a) {
        List<Part> out = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject p = e.getAsJsonObject();
            int[] n = range(p.has("n") ? p.get("n").getAsString() : "1");
            out.add(new Part(p.get("id").getAsString(), p.has("tier") ? p.get("tier").getAsInt() : 0, p.get("w").getAsInt(), n[0], n[1]));
        }
        return out;
    }

    private static List<Entry> entries(JsonArray a) {
        List<Entry> out = new ArrayList<>();
        if (a != null) for (JsonElement e : a) {
            JsonObject o = e.getAsJsonObject();
            int[] n = range(o.has("n") ? o.get("n").getAsString() : "1"), t = o.has("tier") ? range(o.get("tier").getAsString()) : new int[] {0, ENDLESS};
            out.add(new Entry(o.get("id").getAsString(), o.has("w") ? o.get("w").getAsInt() : 0, o.has("p") ? o.get("p").getAsDouble() : 0,
                    n[0], n[1], t[0], t[1], o.has("r") ? o.get("r").getAsInt() : 0));
        }
        return out;
    }

    private static int[] range(String s) {
        int i = s.indexOf('-');
        return i < 0 ? new int[] {Integer.parseInt(s), Integer.parseInt(s)} : new int[] {Integer.parseInt(s.substring(0, i)), Integer.parseInt(s.substring(i + 1))};
    }

    /** TaCZ ammo id (without namespace) of a gun id, or null. */
    public String ammoOf(String gunId) { return gunAmmo.get(gunId.startsWith("tacz:") ? gunId.substring(5) : gunId); }

    public Set<String> tableNames() { return tables.keySet(); }

    /** Every plain item id the pools can give, to check at server start that they all exist. */
    public Set<String> itemIds() {
        Set<String> out = new HashSet<>();
        for (Table t : tables.values()) for (List<Entry> l : List.of(t.entries(), t.chances())) for (Entry e : l)
            if (e.id().charAt(0) != '@' && e.id().charAt(0) != '#') out.add(e.id());
        for (Part p : parts.getOrDefault("armor", List.of())) out.add("alekseyssurvival:" + p.id());
        return out;
    }

    /** Pool references and names that lead nowhere. */
    public Set<String> brokenReferences() {
        Set<String> out = new HashSet<>();
        for (Table t : tables.values()) for (List<Entry> l : List.of(t.entries(), t.chances())) for (Entry e : l)
            if (e.id().charAt(0) == '#' && !tables.containsKey(e.id().substring(1))) out.add(e.id());
        return out;
    }

    // ---------------------------------------------------------------- rolling

    /** Contents of a container; guns gives the drought bonus only to containers whose pool can hold one. */
    public List<Drop> roll(String table, Context c, RandomGenerator rnd) {
        List<Drop> out = new ArrayList<>();
        Table t = tables.get(pool(table, c.place()));
        if (t == null) return out;
        double stacks = (t.min() + rnd.nextInt(t.max() - t.min() + 1)) * (1 + DANGER_ROLLS * c.danger()) * c.amount();
        int n = (int) stacks + (rnd.nextDouble() < stacks - (int) stacks ? 1 : 0);
        for (int i = 0; i < n; i++) {
            Entry e = pick(t.entries(), c, rnd);
            if (e != null) give(out, e, c, rnd);
        }
        boolean armed = false;
        for (Entry e : t.chances()) {
            if (!e.in(c.tier())) continue;
            boolean gun = e.id().equals("@gun") || e.id().equals("@pistol") || e.id().equals("@long");
            armed |= gun;
            // A second helping (restock, bigger group) also scales the finds.
            if (rnd.nextDouble() < e.chance() * (1 + DANGER_FINDS * c.danger()) * c.amount()) give(out, e, c, rnd);
        }
        if (armed && c.dry() > DRY_FREE && out.stream().noneMatch(d -> d.isGun() && d.rarity() > 0) && rnd.nextDouble() < (c.dry() - DRY_FREE) * DRY_STEP) {
            give(out, new Entry("@gun", 0, 1, 1, 1, 0, ENDLESS, 0), c, rnd);
        }
        return out;
    }

    private static Entry pick(List<Entry> entries, Context c, RandomGenerator rnd) {
        double total = 0;
        for (Entry e : entries) if (e.in(c.tier())) total += weight(e, c);
        double roll = rnd.nextDouble() * total;
        for (Entry e : entries) {
            if (!e.in(c.tier())) continue;
            roll -= weight(e, c);
            if (roll < 0) return e;
        }
        return null;
    }

    private static double weight(Entry e, Context c) { return e.weight() * (1 + DANGER_WEIGHT[e.rarity()] * c.danger()); }

    private void give(List<Drop> out, Entry e, Context c, RandomGenerator rnd) {
        switch (e.id()) {
            case "@ammo" -> ammo(out, c, rnd);
            case "@gun" -> gun(out, c, rnd, g -> !g.kind().equals("launcher"));
            case "@pistol" -> gun(out, c, rnd, g -> g.kind().equals("pistol"));
            case "@long" -> gun(out, c, rnd, g -> g.kind().equals("long"));
            case "@launcher" -> gun(out, c, rnd, g -> g.kind().equals("launcher"));
            case "@armor" -> armor(out, c, rnd);
            case "@junkgun" -> junkGun(out, c, rnd);
            case "@heavy" -> {
                Part p = part("heavy", c.tier(), rnd);
                if (p != null) out.add(plain(ammoSpec(p.id()), between(p.min(), p.max(), rnd), 2));
            }
            case "@sight" -> attachment(out, "sights", c, rnd, 1);
            case "@magazine" -> attachment(out, "magazines", c, rnd, 2);
            case "@bayonet" -> attachment(out, "bayonets", c, rnd, 2);
            default -> {
                if (e.id().charAt(0) == '#') {
                    Table t = tables.get(pool(e.id().substring(1), c.place()));
                    Entry inner = t == null ? null : pick(t.entries(), c, rnd);
                    if (inner != null) give(out, inner, c, rnd);
                } else out.add(plain(e.id(), between(e.min(), e.max(), rnd), e.rarity()));
            }
        }
    }

    private static Drop plain(String spec, int count, int rarity) { return new Drop(spec, count, rarity, -1, 0, 0); }

    private static int between(int min, int max, RandomGenerator rnd) { return min + rnd.nextInt(max - min + 1); }

    /** Tier of one piece of gear: mostly this week's, sometimes older, rarely the next in a dangerous place. */
    private static int gearTier(Context c, RandomGenerator rnd) {
        if (c.tier() < 5 && rnd.nextDouble() < AHEAD[c.danger()]) return c.tier() + 1;
        double r = rnd.nextDouble();
        return Math.max(0, c.tier() - (r < SAME_TIER ? 0 : r < ONE_BEHIND ? 1 : 2));
    }

    private void gun(List<Drop> out, Context c, RandomGenerator rnd, Predicate<Gun> kind) {
        int tier = gearTier(c, rnd);
        List<Gun> ok = List.of();
        for (int t = tier; t >= 0 && ok.isEmpty(); t--) { // a tier may have no gun of that kind
            int want = t;
            ok = guns.stream().filter(g -> g.tier() == want).filter(kind).toList();
        }
        if (ok.isEmpty()) return;
        int roll = rnd.nextInt(ok.stream().mapToInt(Gun::weight).sum());
        Gun gun = ok.get(0);
        for (Gun g : ok) { roll -= g.weight(); if (roll < 0) { gun = g; break; } }
        String sight = "";
        // balancing.md section 4: no attachments before H2
        if (gun.tier() >= 2 && rnd.nextDouble() < 0.35) sight = ",AttachmentSCOPE:{id:\"tacz:attachment\",count:1,components:{\"minecraft:custom_data\":{AttachmentId:\"tacz:"
                + (rnd.nextBoolean() ? "sight_rmr_dot" : "sight_t2") + "\"}}}";
        int loaded = rnd.nextInt(gun.mag() + 1);
        String spec = "tacz:modern_kinetic_gun[custom_data={GunId:\"tacz:" + gun.id() + "\",GunFireMode:\"" + gun.mode() + "\",GunCurrentAmmoCount:" + loaded
                + ",HasBulletInBarrel:" + (loaded > 0 ? "1b" : "0b") + sight + "}]";
        boolean ahead = gun.tier() > c.tier();
        int low = ahead ? 60 : Math.max(0, 40 - 12 * c.danger());
        out.add(new Drop(spec, 1, ahead ? 3 : gun.tier() == c.tier() ? 2 : 1, gun.tier(), low, low + 30));
        if (!gun.kind().equals("launcher")) out.add(rounds(gun.ammo(), Math.max(3, Math.min(60, between(gun.mag() / 2, gun.mag() * 3 / 2, rnd))), c));
    }

    /** A beat-up starter gun with a few rounds: it jams, but it arms one more player. */
    private void junkGun(List<Drop> out, Context c, RandomGenerator rnd) {
        List<Gun> ok = guns.stream().filter(g -> g.tier() == 0 && !g.kind().equals("launcher")).toList();
        if (ok.isEmpty()) return;
        Gun gun = ok.get(rnd.nextInt(ok.size()));
        int loaded = rnd.nextInt(gun.mag() / 2 + 1);
        String spec = "tacz:modern_kinetic_gun[custom_data={GunId:\"tacz:" + gun.id() + "\",GunFireMode:\"" + gun.mode() + "\",GunCurrentAmmoCount:" + loaded
                + ",HasBulletInBarrel:" + (loaded > 0 ? "1b" : "0b") + "}]";
        out.add(new Drop(spec, 1, 0, 0, JUNK_GUN_WORN, JUNK_GUN_WORN + 25));
        out.add(rounds(gun.ammo(), between(4, 12, rnd), c));
    }

    private void ammo(List<Drop> out, Context c, RandomGenerator rnd) {
        int tier = Math.max(0, c.tier() - (rnd.nextDouble() < AMMO_SAME ? 0 : 1));
        List<Part> pool = ammo.get(tier);
        if (!c.wantedAmmo().isEmpty() && rnd.nextDouble() < WANTED_AMMO) {
            List<Part> fits = new ArrayList<>();
            for (int t = c.tier(); t >= 0 && fits.isEmpty(); t--) for (Part p : ammo.get(t)) if (c.wantedAmmo().contains(p.id())) fits.add(p);
            if (!fits.isEmpty()) pool = fits;
        }
        Part p = pick(pool, rnd);
        out.add(rounds(p.id(), between(p.min(), p.max(), rnd), c));
    }

    /** A stack of rounds, smaller in the first calendar weeks. */
    private Drop rounds(String id, int count, Context c) {
        double share = c.week() >= 1 && c.week() <= ammoByWeek.size() ? ammoByWeek.get(c.week() - 1) : 1;
        return plain(ammoSpec(id), Math.max(1, (int) Math.round(count * share)), 0);
    }

    private void armor(List<Drop> out, Context c, RandomGenerator rnd) {
        int tier = Math.min(5, gearTier(c, rnd));
        List<Part> ofTier = parts.getOrDefault("armor", List.of()).stream().filter(p -> p.tier() == tier).toList();
        if (!ofTier.isEmpty()) out.add(plain("alekseyssurvival:" + pick(ofTier, rnd).id(), 1, tier > c.tier() ? 3 : tier == 0 ? 1 : 2));
    }

    private void attachment(List<Drop> out, String kind, Context c, RandomGenerator rnd, int rarity) {
        Part p = part(kind, c.tier(), rnd);
        if (p != null) out.add(plain("tacz:attachment[custom_data={AttachmentId:\"tacz:" + p.id() + "\"}]", 1, p.id().endsWith("_warden") ? 3 : rarity));
    }

    private Part part(String kind, int tier, RandomGenerator rnd) {
        List<Part> ok = parts.getOrDefault(kind, List.of()).stream().filter(p -> p.tier() <= tier).toList();
        return ok.isEmpty() ? null : pick(ok, rnd);
    }

    private static Part pick(List<Part> parts, RandomGenerator rnd) {
        int roll = rnd.nextInt(parts.stream().mapToInt(Part::weight).sum());
        for (Part p : parts) { roll -= p.weight(); if (roll < 0) return p; }
        return parts.get(0);
    }

    private static String ammoSpec(String id) { return "tacz:ammo[custom_data={AmmoId:\"tacz:" + id + "\"}]"; }
}
