import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.aleksey.hordes.loot.LootRoller;
import java.nio.file.*;
import java.util.*;

/** Prints what the loot pools are worth, for balancing.md section 12. Run tools/loot/report.sh from the repo root. */
public class Report {
    static final String[] TIER = {"H0", "H1", "H2", "H3", "H4", "H5", "E"};
    /** Iron price of a gun of each tier (balancing.md section 3), and of 100 rounds. */
    static final double[] GUN = {15, 30, 60, 110, 190, 400, 800};
    static final Map<String, Double> ROUND = Map.of("50bmg", .95, "338", .5, "762x54", .15, "308", .19, "762x39", .13, "556x45", .13, "rpg_rocket", 25.0, "40mm", 12.0);
    static final Map<String, Double> ITEM = new HashMap<>();
    static {
        String s = "create:shaft .1 create:cogwheel .2 create:large_cogwheel .3 create:belt_connector .3 create:fluid_pipe .2 create:propeller 2 create:whisk 1 create:andesite_casing .5 create:electron_tube 1 create:wrench 2 create:precision_mechanism 4 "
                + "immersiveengineering:component_iron 2 immersiveengineering:component_steel 8 mekanism:basic_control_circuit 2 mekanism:advanced_control_circuit 5 mekanism:elite_control_circuit 13 "
                + "mekanism:ultimate_control_circuit 29 basic_repair_kit 4 reinforced_repair_kit 23 heavy_repair_kit 36 gun_repair_kit 5 bucket 3 iron_pickaxe 3 iron_axe 3 shears 2 "
                + "flint_and_steel 1 tnt 1 police_helmet 6 stab_vest 9 police_pants 8 work_boots 6 light_combat_helmet 8 light_carrier 11 field_pants 10 steel_plate 9 combat_helmet 16 plate_carrier 16 combat_pants 20 combat_boots 16 ceramic_plate 18 riot_helmet 21 heavy_carrier 33 composite_plate 25 riot_suit 46 heavy_combat_helmet 56 assault_carrier 56 heavy_combat_pants 64 assault_boots 56 heavy_plate 33 heavy_riot_suit 126 iron_ 6";
        String[] p = s.split(" ");
        for (int i = 0; i < p.length; i += 2) ITEM.put(p[i], Double.parseDouble(p[i + 1]));
    }

    /** Clothes and backpacks of the Survival mod (pool "clothes"): counted apart from its medicine. */
    static final String WEAR = "(alekseyssurvival:)(.*_shirt|.*_jacket|hoodie|beanie|ball_cap|.*pants|jeans|.*_gloves|sneakers|hiking_boots|work_boots|scrubs|bike_helmet|hard_hat|chest_rig|school_bag|duffel|.*pack)";

    /** More in a box: SupplyCrateBlockEntity.BONUS. */
    static double amount = 1;
    /** Where the boxes stand (LootRoller.placeOf): decides the clothes and lockers. */
    static String place = "home";

    record Sum(double stacks, double guns, double rounds, double meds, double food, double iron, double ahead, double wear) {}

    static Sum run(LootRoller r, Map<String, Integer> places, int tier, int danger, int times) {
        SplittableRandom rnd = new SplittableRandom(7);
        double stacks = 0, guns = 0, rounds = 0, meds = 0, food = 0, iron = 0, ahead = 0, wear = 0;
        for (int i = 0; i < times; i++) for (var e : places.entrySet()) for (int k = 0; k < e.getValue(); k++)
            for (LootRoller.Drop d : r.roll(e.getKey(), new LootRoller.Context(tier, danger, amount, place), rnd)) {
                String id = d.spec().replaceAll("\\[.*", "").replace("minecraft:", "").replace("alekseyshordes:", "");
                stacks++;
                if (d.isGun()) { guns++; iron += GUN[d.gearTier()] * (1 - (d.wearMin() + d.wearMax()) / 200.0); if (d.gearTier() > tier) ahead++; }
                else if (id.equals("tacz:ammo")) {
                    String a = d.spec().replaceAll(".*AmmoId:\"tacz:", "").replaceAll("\".*", "");
                    if (!a.equals("40mm") && !a.equals("rpg_rocket")) rounds += d.count();
                    iron += d.count() * ROUND.getOrDefault(a, tier < 2 ? .03 : .06);
                } else if (ITEM.containsKey(id.replace("alekseyssurvival:", ""))) iron += ITEM.get(id.replace("alekseyssurvival:", "")); // armor
                else if (id.matches(WEAR)) wear++;
                else if (id.endsWith(":cloth_strip")) continue;
                else if (id.contains(":canned_")) food += d.count();
                else if (id.startsWith("alekseyssurvival:") || id.endsWith("panacea_injector")) meds += d.count();
                else if (id.matches("bread|baked_potato|carrot|apple|.*_soup|.*_stew|cooked_.*|golden_carrot|golden_apple|.*_rations|.*_meal|siege_feast|melon_slice|sweet_berries")) food += d.count();
                else for (var p : ITEM.entrySet()) if (id.equals(p.getKey()) || p.getKey().endsWith("_") && id.startsWith(p.getKey())) { iron += p.getValue() * d.count(); break; }
            }
        double n = times;
        return new Sum(stacks / n, guns / n, rounds / n, meds / n, food / n, iron / n, ahead / n, wear / n);
    }

    static void print(String name, Sum[] s) {
        System.out.println(name);
        String[] row = {"  stacks ", "  guns   ", "  a tier ahead ", "  rounds ", "  meds   ", "  food   ", "  iron   ", "  clothes "};
        for (int i = 0; i < row.length; i++) {
            StringBuilder b = new StringBuilder(String.format("%-16s", row[i]));
            for (Sum x : s) b.append(String.format("%8.2f", new double[] {x.stacks, x.guns, x.ahead, x.rounds, x.meds, x.food, x.iron, x.wear}[i]));
            System.out.println(b);
        }
    }

    public static void main(String[] a) throws Exception {
        Map<String, JsonElement> files = new HashMap<>();
        try (var ds = Files.newDirectoryStream(Path.of(a[0]), "*.json")) {
            for (Path p : ds) files.put(p.getFileName().toString().replace(".json", ""), JsonParser.parseString(Files.readString(p)));
        }
        LootRoller r = new LootRoller(files);
        if (!r.brokenReferences().isEmpty()) throw new IllegalStateException("broken: " + r.brokenReferences());
        if (a.length > 2 && a[1].equals("zones")) { zones(r, Path.of(a[2])); return; }
        System.out.println("                " + "      H0      H1      H2      H3      H4      H5       E");
        if (a.length > 1) for (String t : new TreeSet<>(r.tableNames())) print(t, all(r, Map.of(t, 1), Integer.parseInt(a[1])));
        print("one house (kitchen, fridge, bathroom, bedroom, garage, trash)", all(r, Map.of("kitchen_cabinet", 1, "fridge", 1, "medicine_cabinet", 1, "dresser", 1, "tool_chest", 1, "trash_pile", 1), 0));
        print("town trip, 40 containers, danger 0", all(r, Map.of("kitchen_cabinet", 9, "fridge", 5, "medicine_cabinet", 5, "dresser", 7, "filing_cabinet", 3, "tool_chest", 4, "trash_pile", 5, "gun_safe", 1, "duffel_bag", 1), 0));
        // LootVariety.options, danger 0 and 3: what 100 crates become; the towns hold 28 food, 24 medical, 29 utility and 19 weapon crates
        Map<String, Integer> town = new HashMap<>(), bunker = new HashMap<>();
        add(town, 28, "kitchen_cabinet 38 fridge 22 cooler 18 ration_crate 4 supply_crate_food 18");
        add(town, 24, "medicine_cabinet 45 dresser 20 trash_pile 20 medical_chest 7 supply_crate_medical 8");
        add(town, 29, "dresser 35 filing_cabinet 20 trash_pile 20 tool_chest 12 duffel_bag 7 parts_crate 2 supply_crate_utility 4");
        add(town, 19, "dresser 27 duffel_bag 25 trash_pile 18 filing_cabinet 14 ammo_box 5 gun_safe 5 rifle_case 2 supply_crate_weapons 4");
        add(bunker, 20, "ration_crate 50 cooler 20 supply_crate_food 30"); add(bunker, 20, "medical_chest 60 medicine_cabinet 15 supply_crate_medical 25");
        add(bunker, 20, "parts_crate 40 tool_chest 25 filing_cabinet 15 duffel_bag 10 supply_crate_utility 10"); add(bunker, 40, "military_crate 45 ammo_box 27 ordnance_crate 10 rifle_case 8 supply_crate_weapons 10");
        print("town of 55 supply crates, themed, danger 0", part(all(r, town, 0), 55));
        print("bunker of 12 supply crates, themed, danger 3", part(all(r, bunker, 3), 12));
        // a 14-floor tower as spots.py fills it: a few key crates and whole boxes, all with the bonus; LootSpots.towerBox at mid height
        amount = 1.6;
        print("skyscraper, 18 boxes, danger 0", all(r, Map.of("filing_cabinet", 4, "kitchen_cabinet", 2, "medicine_cabinet", 2, "dresser", 2, "duffel_bag", 3, "tool_chest", 2,
                "ammo_box", 1, "military_crate", 1, "rifle_case", 1), 0));
        amount = 1;
        print("police station or hospital, 12 containers, danger 2", all(r, Map.of("filing_cabinet", 3, "ammo_box", 2, "gun_safe", 1, "medical_chest", 2, "supply_crate_weapons", 1, "duffel_bag", 1, "ration_crate", 1, "medicine_cabinet", 1), 2));
        print("bunker or checkpoint, 14 containers, danger 3", all(r, Map.of("military_crate", 4, "ammo_box", 3, "rifle_case", 1, "ordnance_crate", 1, "medical_chest", 2, "ration_crate", 2, "duffel_bag", 1), 3));
        print("airdrop", all(r, Map.of("airdrop_crate", 1), 2));
        places(r);
        // military places: the key containers of each design; danger as in tags loot_danger_*
        site(r, "street_roadblock", 0, "ammo_box 1 military_crate 1 duffel_bag 1");
        site(r, "tent_camp", 0, "medical_chest 1 duffel_bag 1 ration_crate 1");
        site(r, "town_checkpoint", 1, "ammo_box 1 military_crate 1 duffel_bag 1 medical_chest 1");
        site(r, "street_outpost", 2, "ammo_box 4 ration_crate 1");
        site(r, "command_post", 2, "gun_safe 1 military_crate 2 ammo_box 1 medical_chest 1");
        site(r, "city_fob", 3, "ammo_box 5 military_crate 3 rifle_case 1 ordnance_crate 2 gun_safe 1 medical_chest 1 ration_crate 1");
    }

    /**
     * The ZONECOUNT lines a server wrote (/horde loot zone, loot/ZoneCount) as what an average building there is worth in
     * week 1 (H0). "weapon %" is the chance that one building holds a gun or a melee weapon.
     */
    static void zones(LootRoller r, Path log) throws Exception {
        System.out.printf("%-10s %9s %8s %8s %8s %7s %7s %7s %7s %8s%n", "zone", "buildings", "zombies", "boxes", "weapon%", "guns", "melee", "rounds", "meds", "iron");
        Set<String> done = new HashSet<>();
        for (String line : Files.readAllLines(log)) {
            int at = line.indexOf("ZONECOUNT ");
            if (at < 0) continue;
            Map<String, String> f = new HashMap<>();
            for (String part : line.substring(at + 10).trim().split(" ")) { int eq = part.indexOf('='); f.put(part.substring(0, eq), part.substring(eq + 1)); }
            int buildings = Integer.parseInt(f.get("buildings"));
            if (buildings == 0 || !done.add(f.get("zone"))) continue;
            double guns = 0, melee = 0, rounds = 0, meds = 0, iron = 0, none = 0;
            SplittableRandom rnd = new SplittableRandom(5);
            for (String pool : f.getOrDefault("pools", "").split(",")) {
                if (pool.isEmpty()) continue;
                int colon = pool.lastIndexOf(':'), mark = pool.lastIndexOf('@');
                int boxes = Integer.parseInt(pool.substring(colon + 1)), danger = pool.charAt(mark + 1) - '0';
                double more = pool.substring(mark, colon).endsWith("+") ? 1.6 : 1;
                int times = 4000, without = 0;
                double g = 0, m = 0, ro = 0, me = 0, ir = 0;
                for (int i = 0; i < times; i++) {
                    boolean armed = false;
                    for (LootRoller.Drop d : r.roll(pool.substring(0, mark), new LootRoller.Context(0, danger, more, ""), rnd)) {
                        String id = d.spec().replaceAll("\\[.*", "").replace("minecraft:", "").replace("alekseyshordes:", "");
                        if (d.isGun()) { g++; armed = true; ir += GUN[d.gearTier()] * (1 - (d.wearMin() + d.wearMax()) / 200.0); }
                        else if (id.equals("tacz:ammo")) { ro += d.count(); ir += d.count() * .03; }
                        else if (id.matches("(stone|iron)_(sword|axe|shovel)|farmersdelight:iron_knife")) { m++; armed = true; }
                        else if (id.startsWith("alekseyssurvival:") && !id.endsWith(":cloth_strip") && !id.matches(WEAR) && !id.contains(":canned_")) me += d.count();
                        else for (var p : ITEM.entrySet()) if (id.equals(p.getKey()) || p.getKey().endsWith("_") && id.startsWith(p.getKey())) { ir += p.getValue() * d.count(); break; }
                    }
                    if (!armed) without++;
                }
                guns += g / times * boxes; melee += m / times * boxes; rounds += ro / times * boxes; meds += me / times * boxes; iron += ir / times * boxes;
                none += boxes * Math.log(Math.max(without, 1) / (double) times);
            }
            System.out.printf("%-10s %9d %8.1f %8.1f %8.0f %7.2f %7.2f %7.1f %7.1f %8.1f%n", f.get("zone"), buildings,
                    Integer.parseInt(f.get("sleepers")) / (double) buildings, Integer.parseInt(f.get("containers")) / (double) buildings,
                    100 * (1 - Math.exp(none / buildings)), guns / buildings, melee / buildings, rounds / buildings, meds / buildings, iron / buildings);
        }
    }

    /** What people wore in each place: pieces in a locker, and its five commonest at H1 and H4. */
    static void places(LootRoller r) {
        System.out.println("one locker by place: pieces of clothing and armor, commonest first");
        for (String where : r.placeNames()) for (int tier : new int[] {1, 4}) {
            Map<String, Integer> seen = new HashMap<>();
            SplittableRandom rnd = new SplittableRandom(3);
            int n = 0, times = 4000;
            for (int i = 0; i < times; i++) for (LootRoller.Drop d : r.roll("locker", new LootRoller.Context(tier, 0, 1, where), rnd)) {
                String id = d.spec().replace("alekseyssurvival:", "");
                if (!d.spec().matches(WEAR) && !ITEM.containsKey(id)) continue;
                seen.merge(id, 1, Integer::sum);
                n++;
            }
            System.out.printf("  %-9s H%d %5.2f  %s%n", where, tier, n / (double) times, String.join(", ", seen.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(5).map(Map.Entry::getKey).toList()));
        }
    }

    /** What a whole visit is worth, and how often it gives a gun at all. */
    static void site(LootRoller r, String place, int danger, String containers) {
        Map<String, Integer> in = new HashMap<>();
        String[] p = containers.split(" ");
        for (int i = 0; i < p.length; i += 2) in.put(r.tableNames().contains(place + "-" + p[i]) ? place + "-" + p[i] : p[i], Integer.parseInt(p[i + 1]));
        print(place + ", danger " + danger, all(r, in, danger));
        StringBuilder b = new StringBuilder(String.format("%-16s", "  any gun %"));
        for (int t = 0; t < TIER.length; t++) {
            SplittableRandom rnd = new SplittableRandom(11);
            int with = 0;
            for (int i = 0; i < 4000; i++) {
                boolean gun = false;
                for (var e : in.entrySet()) for (int k = 0; k < e.getValue(); k++)
                    for (LootRoller.Drop d : r.roll(e.getKey(), new LootRoller.Context(t, danger, 1, ""), rnd)) gun |= d.isGun();
                if (gun) with++;
            }
            b.append(String.format("%8d", with / 40));
        }
        System.out.println(b);
    }

    /** Adds n crates split by the percentages, times 100. */
    static void add(Map<String, Integer> to, int n, String percents) {
        String[] p = percents.split(" ");
        for (int i = 0; i < p.length; i += 2) to.merge(p[i], n * Integer.parseInt(p[i + 1]) / 10, Integer::sum);
    }

    /** From a mix of 1,000 containers to n of them. */
    static Sum[] part(Sum[] s, int n) {
        double k = n / 1000.0;
        return Arrays.stream(s).map(x -> new Sum(x.stacks * k, x.guns * k, x.rounds * k, x.meds * k, x.food * k, x.iron * k, x.ahead * k, x.wear * k)).toArray(Sum[]::new);
    }

    static Sum[] all(LootRoller r, Map<String, Integer> places, int danger) {
        Sum[] s = new Sum[TIER.length];
        for (int t = 0; t < s.length; t++) s[t] = run(r, places, t, danger, Math.max(40, 40000 / places.values().stream().mapToInt(i -> i).sum()));
        return s;
    }
}
