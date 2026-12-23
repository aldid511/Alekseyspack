package dev.aleksey.hordes.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * Minimum-spacing filter for villages. The world is cut into cells of {@code spacing} blocks; each cell gets one
 * candidate point at a seeded position inside its middle half. A candidate is emitted only from the chunk it lies in,
 * so two village centres are never closer than spacing/2 and placement stays deterministic per seed.
 */
public class SpacingPlacement extends PlacementModifier {
    public static final MapCodec<SpacingPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(64, 1024).fieldOf("spacing").forGetter(p -> p.spacing)
    ).apply(i, SpacingPlacement::new));

    /** Keep the area around world spawn free of ruins. */
    private static final int SPAWN_CLEAR = 256;

    private final int spacing;

    public SpacingPlacement(int spacing) {
        this.spacing = spacing;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext ctx, RandomSource rand, BlockPos pos) {
        if (ctx.getLevel().getLevel().dimension() != net.minecraft.world.level.Level.OVERWORLD) return Stream.empty();
        int s = spacing;
        int half = s / 4;
        int span = s - 2 * half;
        int cx = Math.floorDiv(pos.getX(), s);
        int cz = Math.floorDiv(pos.getZ(), s);
        long h = mix(ctx.getLevel().getSeed() ^ (cx * 341873128712L) ^ (cz * 132897987541L));
        int x = cx * s + half + (int) Math.floorMod(h, (long) span);
        int z = cz * s + half + (int) Math.floorMod(h >>> 32, (long) span);
        if (Math.abs(x) < SPAWN_CLEAR && Math.abs(z) < SPAWN_CLEAR) return Stream.empty();
        if ((x >> 4) != (pos.getX() >> 4) || (z >> 4) != (pos.getZ() >> 4)) return Stream.empty();
        return Stream.of(new BlockPos(x, pos.getY(), z));
    }

    @Override
    public PlacementModifierType<?> type() {
        return VillageRegistry.SPACING.get();
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }
}
