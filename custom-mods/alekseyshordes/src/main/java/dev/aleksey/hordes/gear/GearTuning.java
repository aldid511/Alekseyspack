package dev.aleksey.hordes.gear;

/** Every balance number for military armor and zombie pierce in one place. */
public final class GearTuning {
    private GearTuning() {}

    /** Share of vanilla armor absorb that zombies keep ignoring (0.95 = regular armor is almost useless). */
    public static final double VANILLA_PIERCE = 0.95;
    /** Share of military armor absorb that zombies ignore. */
    public static final double MIL_PIERCE = 0.30;
    /** Absorb per military piece at matching tier. */
    public static final double MIL_PER_PIECE = 0.15;
    /** Cap on total military absorb. */
    public static final double MIL_CAP = 0.60;
    /** Armor effectiveness lost per H tier the mob is above the armor (floored at 0). */
    public static final double TIER_GAP_PENALTY = 0.25;
    /** Mob tier used for non-horde zombies. */
    public static final int VANILLA_MOB_TIER = 1;
    /** Tier of gear on spawn until spawn gear is tied to the horde tier. */
    public static final int SPAWN_GEAR_TIER = 1;
    /** Boss damage taken through each armor tier's piece, 1.0 = full damage. Index = tier-1. */
    public static final double[] BOSS_DAMAGE_BY_TIER = {1.0, 0.9, 0.8, 0.7, 0.6};
    /** Extra gun damage per H tier a gun is above the mob it hits (+50% per tier). */
    public static final double GUN_BONUS_PER_TIER = 0.5;
    /** H tier of each TaCZ gun id. Unknown guns count as H1. */
    public static final java.util.Map<String, Integer> GUN_TIERS = java.util.Map.of(
            "tacz:ak47", 1,
            "tacz:p90", 2,
            "tacz:m4a1", 3);
    public static final int DEFAULT_GUN_TIER = 1;
}
