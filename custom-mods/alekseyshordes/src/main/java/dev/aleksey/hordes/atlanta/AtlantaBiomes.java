package dev.aleksey.hordes.atlanta;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/** Biome source alekseyshordes:atlanta: the map says what grows where. Only the caves deep below still follow vanilla's climate. */
final class AtlantaBiomes extends BiomeSource {
    static final MapCodec<AtlantaBiomes> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.fieldOf("open").forGetter(b -> b.open), Biome.CODEC.fieldOf("oak").forGetter(b -> b.oak),
            Biome.CODEC.fieldOf("pine").forGetter(b -> b.pine), Biome.CODEC.fieldOf("water").forGetter(b -> b.water),
            Biome.CODEC.fieldOf("swamp").forGetter(b -> b.swamp), Biome.CODEC.fieldOf("lush_caves").forGetter(b -> b.lush),
            Biome.CODEC.fieldOf("dripstone_caves").forGetter(b -> b.dripstone), Biome.CODEC.fieldOf("deep_dark").forGetter(b -> b.dark)
    ).apply(i, AtlantaBiomes::new));

    /** Cave biomes start this far below the ground. */
    private static final int CAVES = 24;

    private final Holder<Biome> open, oak, pine, water, swamp, lush, dripstone, dark;

    private AtlantaBiomes(Holder<Biome> open, Holder<Biome> oak, Holder<Biome> pine, Holder<Biome> water, Holder<Biome> swamp, Holder<Biome> lush, Holder<Biome> dripstone, Holder<Biome> dark) {
        this.open = open;
        this.oak = oak;
        this.pine = pine;
        this.water = water;
        this.swamp = swamp;
        this.lush = lush;
        this.dripstone = dripstone;
        this.dark = dark;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() { return Stream.of(open, oak, pine, water, swamp, lush, dripstone, dark); }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        AtlantaMap map = AtlantaMap.get();
        int x = (qx << 2) + 2, z = (qz << 2) + 2, y = qy << 2;
        if (y < map.free(x, z) - CAVES) {
            Climate.TargetPoint c = sampler.sample(qx, qy, qz);
            if (y < -8 && Climate.unquantizeCoord(c.erosion()) < -0.375F) return dark;
            if (Climate.unquantizeCoord(c.humidity()) > 0.7F) return lush;
            if (Climate.unquantizeCoord(c.continentalness()) > 0.8F) return dripstone;
        }
        return switch (map.cover(x, z)) {
            case OAK -> oak;
            case PINE -> pine;
            case WATER -> water;
            case SWAMP -> swamp;
            case OPEN, TOWN, FIELD -> open;
        };
    }
}
