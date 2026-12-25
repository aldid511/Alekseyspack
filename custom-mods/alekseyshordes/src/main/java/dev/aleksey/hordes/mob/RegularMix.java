package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.director.MobInfo;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;

/**
 * Which regular infected turns up at each H tier: walkers, with runners, screamers and brutes among them. The shares are
 * for a horde (config "zombie_mix"); above ground and in caves there are fewer of the special ones.
 */
public final class RegularMix {
    private RegularMix() {}

    /** The horde's mix. */
    public static final double HORDE = 1;
    /** Part of the horde's shares used above ground, so that most of what you meet is a walker. */
    public static final double WORLD = 0.5;
    public static final double CAVES = 1;

    public static EntityType<BlightedZombie> pick(int tier, double part, RandomSource rnd) {
        double roll = rnd.nextDouble() * 100 / part;
        if ((roll -= percent(WorldConfig.RUNNERS.get(), tier)) < 0) return ModEntities.REGULAR_RUNNER.get();
        if ((roll -= percent(WorldConfig.BRUTES.get(), tier)) < 0) return ModEntities.REGULAR_BRUTE.get();
        if (roll < percent(WorldConfig.SCREAMERS.get(), tier)) return ModEntities.REGULAR_SCREAMER.get();
        return ModEntities.REGULAR_WALKER.get();
    }

    /** The value of a per-tier list; a list that is too short keeps its last value. */
    public static int percent(List<? extends Integer> perTier, int tier) {
        return perTier.isEmpty() ? 0 : perTier.get(Math.max(0, Math.min(tier, perTier.size() - 1)));
    }

    /** Steps of the stat ladder: kinds that first come at a later tier start with that tier's stats. */
    public static int steps(BlightedKind kind, int tier) { return Math.max(0, tier - MobInfo.of(kind).tier()); }

    /** On a horde night walkers are one step lower, because so many come at once (balancing.md section 2). */
    public static int hordeSteps(BlightedKind kind, int tier) { return Math.max(0, tier - Math.max(1, MobInfo.of(kind).tier())); }
}
