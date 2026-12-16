package dev.aleksey.prestige.data;

import dev.aleksey.prestige.perk.Perk;
import net.minecraft.nbt.CompoundTag;

/** One player's prestige numbers. Plain mutable data; PrestigeData saves it. */
public final class PlayerPrestige {
    /** XP inside the current bar. */
    public long xp;
    /** Full bars filled this run, not yet paid out. */
    public int pendingPoints;
    public int rank;
    /** Spendable prestige points. */
    public long points;
    public int highestTier;
    public int currentTier = 1;
    /** Level of each perk, indexed by Perk ordinal. Kept across prestiges. */
    public final int[] perks = new int[Perk.values().length];

    public int perk(Perk perk) {
        return perks[perk.ordinal()];
    }

    /** XP needed to fill the bar at the current rank. First guess: it grows a little each rank. */
    public long xpNeeded() {
        return 100L + 50L * rank;
    }

    /** Adds XP, rolling over into pending points each time the bar fills. */
    public void addXp(long amount) {
        if (amount <= 0) return;
        amount = amount * (100L + 10L * perk(Perk.XP_BOOST)) / 100L;
        xp += amount;
        long need = xpNeeded();
        while (xp >= need) {
            xp -= need;
            pendingPoints++;
        }
    }

    /** Points the player would get by prestiging now. First guess: one per filled bar. */
    public long earnedPreview() {
        return Math.round(pendingPoints * (100.0 + 10.0 * perk(Perk.PAYOUT)) / 100.0);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("xp", xp);
        t.putInt("pending", pendingPoints);
        t.putInt("rank", rank);
        t.putLong("points", points);
        t.putInt("highestTier", highestTier);
        t.putInt("currentTier", currentTier);
        t.putIntArray("perks", perks);
        return t;
    }

    public static PlayerPrestige load(CompoundTag t) {
        PlayerPrestige p = new PlayerPrestige();
        p.xp = t.getLong("xp");
        p.pendingPoints = t.getInt("pending");
        p.rank = t.getInt("rank");
        p.points = t.getLong("points");
        p.highestTier = t.getInt("highestTier");
        p.currentTier = Math.max(1, t.getInt("currentTier"));
        int[] saved = t.getIntArray("perks");
        System.arraycopy(saved, 0, p.perks, 0, Math.min(saved.length, p.perks.length));
        return p;
    }
}
