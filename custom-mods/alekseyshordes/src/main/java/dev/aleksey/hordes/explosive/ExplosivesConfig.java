package dev.aleksey.hordes.explosive;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Landmines and frag grenades (config/alekseyshordes-explosives.toml). */
public final class ExplosivesConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue MINE_BREAKS_BLOCKS, GRENADE_BREAKS_BLOCKS, MINE_HURTS_PLAYERS, GRENADE_HURTS_PLAYERS;
    public static final ModConfigSpec.DoubleValue GRENADE_NOISE, BOSS_MINE_DAMAGE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("landmine");
        MINE_BREAKS_BLOCKS = b.comment("Landmine blasts break blocks").define("breaksBlocks", false);
        MINE_HURTS_PLAYERS = b.comment("Landmine blasts hurt players. Players never set one off either way").define("hurtsPlayers", false);
        BOSS_MINE_DAMAGE = b.comment("Damage to a boss caught in the kill zone; everything else there dies").defineInRange("bossDamage", 40.0, 0.0, 10000.0);
        b.pop().push("frag_grenade");
        GRENADE_BREAKS_BLOCKS = b.comment("Frag grenades break blocks").define("breaksBlocks", false);
        GRENADE_HURTS_PLAYERS = b.comment("Frag grenades hurt players, the thrower too (half damage)").define("hurtsPlayers", true);
        GRENADE_NOISE = b.comment("How far a frag grenade is heard, in gunshots (gunfireRange)").defineInRange("noiseInGunshots", 2.5, 0.0, 6.0);
        b.pop();
        SPEC = b.build();
    }

    private ExplosivesConfig() {}
}
