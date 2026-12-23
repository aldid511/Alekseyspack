package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import dev.aleksey.hordes.kit.Kits;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Rolls crate contents when a crate is first opened. The category is rolled first (60% the building's own kind,
 * 40% any kind), then stacks are drawn from that category's pool, filtered by the current H tier.
 * Item ids that belong to mods not installed simply parse to EMPTY and are skipped.
 */
public final class CrateLoot {
    private CrateLoot() {}

    /** One pool entry: item spec for Kits.parse, the first H tier it can appear at, and its max stack count. */
    private record Entry(String spec, int minTier, int maxCount) {}

    // Each med turns up one tier before players can comfortably make it, or at its own tier for the strong ones.
    private static final List<Entry> MEDICAL = List.of(
            new Entry("triage:bandage", 1, 4), new Entry("triage:painkillers", 1, 2),
            new Entry("triage:antiseptic", 1, 2), new Entry("triage:splint", 1, 2),
            new Entry("alekseyshordes:herbal_salve", 1, 2), new Entry("alekseyshordes:herbal_antibiotics", 1, 1),
            new Entry("alekseyshordes:cigarette", 1, 4), new Entry("triage:tourniquet", 2, 1),
            new Entry("triage:medkit", 2, 1), new Entry("triage:antibiotics", 2, 1),
            new Entry("alekseyshordes:sterile_gauze", 2, 3), new Entry("alekseyshordes:wound_gel", 2, 2),
            new Entry("triage:morphine", 3, 1), new Entry("triage:saline", 3, 1),
            new Entry("triage:surgical_kit", 3, 1), new Entry("alekseyshordes:plaster_cast", 3, 1),
            new Entry("alekseyshordes:hemostatic_dressing", 4, 1), new Entry("alekseyshordes:bone_knit_serum", 4, 1),
            new Entry("alekseyshordes:antiviral_injector", 4, 1), new Entry("alekseyshordes:combat_stim", 5, 1),
            new Entry("alekseyshordes:panacea_injector", 5, 1));

    private static final List<Entry> FOOD = List.of(
            new Entry("minecraft:bread", 1, 8), new Entry("minecraft:apple", 1, 8),
            new Entry("minecraft:carrot", 1, 8), new Entry("minecraft:baked_potato", 1, 6),
            new Entry("minecraft:cooked_beef", 2, 6), new Entry("minecraft:cooked_porkchop", 2, 6),
            new Entry("minecraft:cooked_chicken", 2, 8), new Entry("minecraft:golden_carrot", 3, 6),
            new Entry("minecraft:cooked_mutton", 3, 6), new Entry("minecraft:pumpkin_pie", 3, 4),
            new Entry("minecraft:mushroom_stew", 4, 2), new Entry("minecraft:golden_apple", 4, 2));

    private static final List<Entry> UTILITY = List.of(
            new Entry("minecraft:cobblestone", 1, 32), new Entry("minecraft:oak_planks", 1, 24),
            new Entry("minecraft:torch", 1, 16), new Entry("minecraft:stick", 1, 16),
            new Entry("minecraft:string", 1, 8), new Entry("minecraft:coal", 1, 16),
            new Entry("minecraft:iron_ingot", 2, 8), new Entry("minecraft:flint_and_steel", 2, 1),
            new Entry("minecraft:redstone", 2, 16), new Entry("minecraft:iron_nugget", 3, 12),
            new Entry("minecraft:gold_ingot", 3, 6), new Entry("minecraft:bucket", 3, 1),
            new Entry("minecraft:diamond", 4, 2));

    /** Ranked bayonets: loot only. A rank appears from its tier on; lower weights are rarer. */
    private record Bayonet(String id, int minTier, int weight) {}

    private static final List<Bayonet> BAYONETS = List.of(
            new Bayonet("horde_bayonet_rusted", 1, 60), new Bayonet("horde_bayonet_surplus", 2, 30),
            new Bayonet("horde_bayonet_tempered", 3, 15), new Bayonet("horde_bayonet_warden", 5, 4));

    private static final float BAYONET_CHANCE = 0.08f;

    /** Category roll: 60% the building's own kind, 40% any of the four. */
    public static CrateKind rollKind(CrateKind preferred, RandomSource rnd) {
        if (rnd.nextFloat() < 0.6f) return preferred;
        CrateKind[] all = CrateKind.values();
        return all[rnd.nextInt(all.length)];
    }

    /** Current H tier, clamped to 1-5 (H0 uses the H1 pools). */
    public static int tier(ServerLevel level) {
        int week = HordeState.get(level.getServer()).week;
        return Math.max(1, Math.min(5, NightPlan.tier(week)));
    }

    /** Full contents for one crate. Returns at most ~12 stacks, to be placed in random slots by the caller. */
    public static List<ItemStack> roll(ServerLevel level, CrateKind preferred) {
        RandomSource rnd = level.getRandom();
        HolderLookup.Provider reg = level.registryAccess();
        CrateKind kind = rollKind(preferred, rnd);
        int t = tier(level);
        List<ItemStack> out = new ArrayList<>();
        switch (kind) {
            case MEDICAL -> pool(out, reg, MEDICAL, t, rnd, 3, 6);
            case FOOD -> pool(out, reg, FOOD, t, rnd, 3, 6);
            case UTILITY -> pool(out, reg, UTILITY, t, rnd, 3, 6);
            case WEAPONS -> weapons(out, reg, t, rnd);
        }
        return out;
    }

    private static void pool(List<ItemStack> out, HolderLookup.Provider reg, List<Entry> all, int t,
                             RandomSource rnd, int minStacks, int maxStacks) {
        List<Entry> ok = new ArrayList<>();
        for (Entry e : all) if (e.minTier() <= t) ok.add(e);
        if (ok.isEmpty()) return;
        int stacks = minStacks + rnd.nextInt(maxStacks - minStacks + 1);
        for (int i = 0; i < stacks; i++) {
            Entry e = ok.get(rnd.nextInt(ok.size()));
            int count = 1 + rnd.nextInt(e.maxCount());
            ItemStack s = Kits.parse(reg, e.spec(), count);
            if (!s.isEmpty()) out.add(s);
        }
    }

    /** Ammo is common: 1-10 per stack, mostly 3-6. Guns are rare and sometimes carry low-tier attachments. */
    private static void weapons(List<ItemStack> out, HolderLookup.Provider reg, int t, RandomSource rnd) {
        String ammo = t <= 2 ? "9mm" : t <= 4 ? "762x39" : (rnd.nextBoolean() ? "50bmg" : "57x28");
        int stacks = 3 + rnd.nextInt(3);
        for (int i = 0; i < stacks; i++) {
            float r = rnd.nextFloat();
            int count = r < 0.15f ? 1 + rnd.nextInt(2) : r < 0.80f ? 3 + rnd.nextInt(4) : 7 + rnd.nextInt(4);
            ItemStack s = Kits.parse(reg, "tacz:ammo[custom_data={AmmoId:\"tacz:" + ammo + "\"}]", count);
            if (!s.isEmpty()) out.add(s);
        }
        if (rnd.nextFloat() < BAYONET_CHANCE) bayonet(out, reg, t, rnd);
        float gunChance = 0.10f + 0.03f * (t - 1);
        if (rnd.nextFloat() < gunChance) {
            String[] gun = t == 1 ? new String[] {"glock_17", "SEMI", "17"}
                    : t == 2 ? new String[] {"p90", "AUTO", "50"} : new String[] {"ak47", "AUTO", "30"};
            String nbt = "";
            if (rnd.nextFloat() < 0.35f) {
                String[][] low = {{"SCOPE", "sight_rmr_dot"}, {"LASER", "laser_compact"}, {"SCOPE", "sight_t2"}};
                String[] a = low[rnd.nextInt(low.length)];
                nbt = ",Attachment" + a[0] + ":{id:\"tacz:attachment\",count:1,components:{\"minecraft:custom_data\":"
                        + "{AttachmentId:\"tacz:" + a[1] + "\"}}}";
            }
            String spec = "tacz:modern_kinetic_gun[custom_data={GunId:\"tacz:" + gun[0] + "\",GunFireMode:\""
                    + gun[1] + "\",GunCurrentAmmoCount:" + gun[2] + ",HasBulletInBarrel:1b" + nbt + "}]";
            ItemStack g = Kits.parse(reg, spec, 1);
            if (!g.isEmpty()) {
                dev.aleksey.hordes.gun.GunDurability.wear(g, rnd); // guns spawn worn
                out.add(g);
            }
        }
    }

    private static void bayonet(List<ItemStack> out, HolderLookup.Provider reg, int t, RandomSource rnd) {
        int total = 0;
        for (Bayonet b : BAYONETS) if (b.minTier() <= t) total += b.weight();
        int roll = rnd.nextInt(total);
        for (Bayonet b : BAYONETS) {
            if (b.minTier() > t) continue;
            roll -= b.weight();
            if (roll < 0) {
                ItemStack s = Kits.parse(reg, "tacz:attachment[custom_data={AttachmentId:\"tacz:" + b.id() + "\"}]", 1);
                if (!s.isEmpty()) out.add(s);
                return;
            }
        }
    }
}
