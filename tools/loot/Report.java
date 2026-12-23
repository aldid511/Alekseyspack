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
        String s = "iron_ingot 1 copper_ingot .3 coal .1 gunpowder .2 iron_nugget .11 redstone .25 gold_ingot 2 gold_nugget .2 create:andesite_alloy .2 create:brass_ingot .4 create:precision_mechanism 4 "
                + "immersiveengineering:ingot_steel 2 immersiveengineering:component_steel 8 mekanism:alloy_infused 1.5 mekanism:alloy_reinforced 4 mekanism:advanced_control_circuit 5 mekanism:elite_control_circuit 13 "
                + "mekanism:alloy_atomic 8 mekanism:ultimate_control_circuit 29 diamond 8 netherite_scrap 9 basic_repair_kit 4 reinforced_repair_kit 23 heavy_repair_kit 36 gun_repair_kit 5 bucket 3 iron_pickaxe 3 iron_axe 3 shears 2 "
                + "flint_and_steel 1 tnt 1 military_h1 7.5 military_h2 10 military_h3 19 military_h4 26 military_h5 60 iron_ 6";
        String[] p = s.split(" ");
        for (int i = 0; i < p.length; i += 2) ITEM.put(p[i], Double.parseDouble(p[i + 1]));
    }

    record Sum(double stacks, double guns, double rounds, double meds, double food, double iron, double ahead) {}

    static Sum run(LootRoller r, Map<String, Integer> places, int tier, int danger, int times) {
        SplittableRandom rnd = new SplittableRandom(7);
        double stacks = 0, guns = 0, rounds = 0, meds = 0, food = 0, iron = 0, ahead = 0;
        for (int i = 0; i < times; i++) for (var e : places.entrySet()) for (int k = 0; k < e.getValue(); k++)
            for (LootRoller.Drop d : r.roll(e.getKey(), new LootRoller.Context(tier, danger), rnd)) {
                String id = d.spec().replaceAll("\\[.*", "").replace("minecraft:", "").replace("alekseyshordes:", "");
                stacks++;
                if (d.isGun()) { guns++; iron += GUN[d.gearTier()] * (1 - (d.wearMin() + d.wearMax()) / 200.0); if (d.gearTier() > tier) ahead++; }
                else if (id.equals("tacz:ammo")) {
                    String a = d.spec().replaceAll(".*AmmoId:\"tacz:", "").replaceAll("\".*", "");
                    if (!a.equals("40mm") && !a.equals("rpg_rocket")) rounds += d.count();
                    iron += d.count() * ROUND.getOrDefault(a, tier < 2 ? .03 : .06);
                } else if (id.startsWith("triage:") || id.matches("herbal_.*|sterile_gauze|wound_gel|plaster_cast|hemostatic_dressing|.*_injector|bone_knit_serum|combat_stim")) meds += d.count();
                else if (id.matches("bread|baked_potato|carrot|apple|.*_soup|.*_stew|cooked_.*|golden_carrot|golden_apple|.*_rations|.*_meal|siege_feast|melon_slice|sweet_berries")) food += d.count();
                else for (var p : ITEM.entrySet()) if (id.equals(p.getKey()) || (p.getKey().startsWith("military") || p.getKey().endsWith("_")) && id.startsWith(p.getKey())) { iron += p.getValue() * d.count(); break; }
            }
        double n = times;
        return new Sum(stacks / n, guns / n, rounds / n, meds / n, food / n, iron / n, ahead / n);
    }

    static void print(String name, Sum[] s) {
        System.out.println(name);
        String[] row = {"  stacks ", "  guns   ", "  a tier ahead ", "  rounds ", "  meds   ", "  food   ", "  iron   "};
        for (int i = 0; i < row.length; i++) {
            StringBuilder b = new StringBuilder(String.format("%-16s", row[i]));
            for (Sum x : s) b.append(String.format("%8.2f", new double[] {x.stacks, x.guns, x.ahead, x.rounds, x.meds, x.food, x.iron}[i]));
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
        System.out.println("                " + "      H0      H1      H2      H3      H4      H5       E");
        if (a.length > 1) for (String t : new TreeSet<>(r.tableNames())) print(t, all(r, Map.of(t, 1), Integer.parseInt(a[1])));
        print("one house (kitchen, fridge, bathroom, bedroom, garage, trash)", all(r, Map.of("kitchen_cabinet", 1, "fridge", 1, "medicine_cabinet", 1, "dresser", 1, "tool_chest", 1, "trash_pile", 1), 0));
        print("town trip, 40 containers, danger 0", all(r, Map.of("kitchen_cabinet", 9, "fridge", 5, "medicine_cabinet", 5, "dresser", 7, "filing_cabinet", 3, "tool_chest", 4, "trash_pile", 5, "gun_safe", 1, "duffel_bag", 1), 0));
        print("police station or hospital, 12 containers, danger 2", all(r, Map.of("filing_cabinet", 3, "ammo_box", 2, "gun_safe", 1, "medical_chest", 2, "supply_crate_weapons", 1, "duffel_bag", 1, "ration_crate", 1, "medicine_cabinet", 1), 2));
        print("bunker or checkpoint, 14 containers, danger 3", all(r, Map.of("military_crate", 4, "ammo_box", 3, "rifle_case", 1, "ordnance_crate", 1, "medical_chest", 2, "ration_crate", 2, "duffel_bag", 1), 3));
        print("airdrop", all(r, Map.of("airdrop_crate", 1), 2));
    }

    static Sum[] all(LootRoller r, Map<String, Integer> places, int danger) {
        Sum[] s = new Sum[TIER.length];
        for (int t = 0; t < s.length; t++) s[t] = run(r, places, t, danger, 4000);
        return s;
    }
}
