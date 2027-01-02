package dev.aleksey.hordes.loot;

import net.neoforged.neoforge.common.ModConfigSpec;

/** config/alekseyshordes-loot.toml. What the pools hold is data (scavenge/*.json); this scales it for the whole pack. */
public final class LootConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue AMOUNT, RESTOCK, GROUP_BONUS, SEARCH_SPEED, SAFE_NOISE;
    public static final ModConfigSpec.IntValue AIRDROPS, CROWBAR;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        AMOUNT = b.comment("Multiplies how much every container holds").defineInRange("amount", 1.0, 0.1, 5.0);
        RESTOCK = b.comment("After a horde night, searched containers away from players and bases fill up again with this share of the loot. 0 = never")
                .defineInRange("restock", 0.6, 0.0, 1.0);
        GROUP_BONUS = b.comment("Extra loot per additional player within 64 blocks of a container when it is first opened, so a group does not share one player's loot")
                .defineInRange("groupBonus", 0.5, 0.0, 1.0);
        SEARCH_SPEED = b.comment("How fast items turn up while you search. 2 = twice as fast, 0 = everything at once").defineInRange("searchSpeed", 1.0, 0.0, 10.0);
        SAFE_NOISE = b.comment("Blocks from which zombies hear a gun safe being forced open").defineInRange("safeNoise", 32.0, 0.0, 128.0);
        CROWBAR = b.comment("A crowbar in hand opens locks this many times as fast").defineInRange("crowbar", 3, 1, 20);
        AIRDROPS = b.comment("Airdrops in each week").defineInRange("airdropsPerWeek", 2, 0, 5);
        SPEC = b.build();
    }

    private LootConfig() {}
}
