package dev.aleksey.hordes.gear;

import java.util.Map;

/** Every balance number for power armor, guns and zombie pierce in one place. Clothes and armor: scripts/data/gear.csv. */
public final class GearTuning {
    private GearTuning() {}

    /** Share of vanilla armor absorb that zombies keep ignoring (0.95 = regular armor is almost useless). */
    public static final double VANILLA_PIERCE = 0.95;
    /** Share of power armor absorb that zombies ignore. */
    public static final double MIL_PIERCE = 0.30;
    /** Absorb per piece of power armor, and of gear on a Revenant, at matching tier. */
    public static final double MIL_PER_PIECE = 0.15;
    /** Cap on that. */
    public static final double MIL_CAP = 0.60;
    /** Armor effectiveness lost per H tier the mob is above the armor (floored at 0). */
    public static final double TIER_GAP_PENALTY = 0.25;
    /** Mob tier used for non-horde zombies. */
    public static final int VANILLA_MOB_TIER = 1;
    /** Power armor (item tag alekseyshordes:power_armor) is good for this tier. */
    public static final int POWER_ARMOR_TIER = 5;
    /** Tier of gear on spawn until spawn gear is tied to the horde tier. */
    public static final int SPAWN_GEAR_TIER = 1;
    /** The boss hits like a zombie of this tier: armor behind it stops less. */
    public static final int BOSS_TIER = 3;
    /** Vanilla armor points a zombie gets for each piece of police or army gear: head, body, legs, feet. */
    public static final int[] ZOMBIE_ARMOR = {2, 6, 5, 2};
    /** Extra gun damage per H tier a gun is above the mob it hits (+25% per tier). */
    public static final double GUN_BONUS_PER_TIER = 0.25;
    /** H tier of each TaCZ default gun id (pistols/shotguns H1, SMGs H2, rifles H3, DMRs/LMGs H4, heavy snipers H5). Unknown guns count as H1. */
    /** Pistols and the smallest others: they fit the main inventory rows and bags. Every other gun is long (hotbar or rifle slot). */
    public static final java.util.Set<String> SMALL_GUNS = java.util.Set.of("tacz:cz75", "tacz:deagle", "tacz:deagle_golden", "tacz:glock_17", "tacz:hk_mk23", "tacz:m1911",
            "tacz:p320", "tacz:rhino357", "tacz:taurus500", "tacz:taurus943", "tacz:timeless50", "tacz:m9a4", "tacz:b93r", "tacz:tec_9", "tacz:db_short", "tacz:uzi");

    public static final Map<String, Integer> GUN_TIERS = Map.ofEntries(
            Map.entry("tacz:cz75", 1),
            Map.entry("tacz:db_long", 1),
            Map.entry("tacz:db_short", 1),
            Map.entry("tacz:deagle", 1),
            Map.entry("tacz:deagle_golden", 1),
            Map.entry("tacz:glock_17", 1),
            Map.entry("tacz:hk_mk23", 1),
            Map.entry("tacz:m1866", 1),
            Map.entry("tacz:m1897", 1),
            Map.entry("tacz:m1911", 1),
            Map.entry("tacz:m870", 1),
            Map.entry("tacz:m1014", 2),
            Map.entry("tacz:p320", 1),
            Map.entry("tacz:rhino357", 1),
            Map.entry("tacz:spas_12", 2),
            Map.entry("tacz:taurus500", 2),
            Map.entry("tacz:taurus943", 1),
            Map.entry("tacz:timeless50", 1),
            Map.entry("tacz:m9a4", 1),
            Map.entry("tacz:aa12", 3),
            Map.entry("tacz:springfield1873", 1),
            Map.entry("tacz:b93r", 2),
            Map.entry("tacz:tec_9", 2),
            Map.entry("tacz:ump45", 2),
            Map.entry("tacz:uzi", 2),
            Map.entry("tacz:vector45", 2),
            Map.entry("tacz:hk_mp5a5", 2),
            Map.entry("tacz:hk_mp7a1", 2),
            Map.entry("tacz:p90", 2),
            Map.entry("tacz:urgi", 3),
            Map.entry("tacz:fn_evolys", 5),
            Map.entry("tacz:ak12", 3),
            Map.entry("tacz:ak47", 3),
            Map.entry("tacz:ak74m", 3),
            Map.entry("tacz:aug", 3),
            Map.entry("tacz:fn_fal", 3),
            Map.entry("tacz:g36k", 3),
            Map.entry("tacz:hk416d", 3),
            Map.entry("tacz:hk_g3", 3),
            Map.entry("tacz:m16a1", 3),
            Map.entry("tacz:m16a4", 3),
            Map.entry("tacz:mk18", 3),
            Map.entry("tacz:qbz_191", 3),
            Map.entry("tacz:qbz_95", 3),
            Map.entry("tacz:scar_l", 3),
            Map.entry("tacz:type_81", 3),
            Map.entry("tacz:mcx_spear_lt", 3),
            Map.entry("tacz:qr_24", 3),
            Map.entry("tacz:hcar", 3),
            Map.entry("tacz:hm50b", 5),
            Map.entry("tacz:lonetrail", 3),
            Map.entry("tacz:spr15hb", 3),
            Map.entry("tacz:m4a1", 3),
            Map.entry("tacz:mk14", 4),
            Map.entry("tacz:scar_h", 4),
            Map.entry("tacz:scar_mk20", 4),
            Map.entry("tacz:sks_tactical", 4),
            Map.entry("tacz:kar98", 4),
            Map.entry("tacz:svd", 4),
            Map.entry("tacz:m249", 4),
            Map.entry("tacz:pkm", 5),
            Map.entry("tacz:rpk", 4),
            Map.entry("tacz:minigun", 5),
            Map.entry("tacz:m320", 4),
            Map.entry("tacz:ai_awp", 5),
            Map.entry("tacz:m107", 5),
            Map.entry("tacz:m95", 5),
            Map.entry("tacz:mrad", 5),
            Map.entry("tacz:m700", 5),
            Map.entry("tacz:rpg7", 5));
    public static final int DEFAULT_GUN_TIER = 1;
    /** Revenant damage taken from melee, 1.5 = 50% more (zombies hit it harder than bullets). */
    public static final double REVENANT_MELEE_MULT = 1.5;
    /** Zombie classes for the damage matrix: 0 unarmored, 1 armored, 2 heavy, 3 brute. */
    public static final double[] MATRIX_EXPLOSION = {1.5, 1.0, 0.6, 1.0};
    public static final double[] MATRIX_FIRE = {1.0, 1.0, 1.0, 0.2};
    public static final double[] MATRIX_BULLET = {1.0, 0.9, 0.6, 0.3};
    /** Brute cripple from an explosion: slowness duration (ticks) and amplifier (0 = Slowness I). */
    public static final int BRUTE_CRIPPLE_TICKS = 100;
    public static final int BRUTE_CRIPPLE_LEVEL = 1;
}
