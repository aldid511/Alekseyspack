package dev.aleksey.hordes.landmark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Density function alekseyshordes:city_climate: one of the climate values that shape the land, pulled to the value for
 * a city where one stands (see {@link CityGround}). It carries all three wild values, because they decide whether a
 * site takes a city at all.
 *
 * <p>Vanilla walks and hashes the whole function tree for every chunk and every height it looks up, and these values
 * occur in it hundreds of times. So once its noises are seeded this function is a leaf: it no longer hands its insides
 * to visitors, and its hash is kept.
 */
final class CityClimate implements DensityFunction {
    enum Part implements StringRepresentable {
        CONTINENTS("continents"), EROSION("erosion"), RIDGES("ridges"), MASK("mask");

        static final Codec<Part> CODEC = StringRepresentable.fromEnum(Part::values);
        private final String id;

        Part(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }
    }

    static final MapCodec<CityClimate> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Part.CODEC.fieldOf("part").forGetter(c -> c.part),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(c -> c.continents),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("erosion").forGetter(c -> c.erosion),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(c -> c.ridges)
    ).apply(i, (p, c, e, r) -> new CityClimate(p, c, e, r, null, false)));
    private static final KeyDispatchDataCodec<CityClimate> KEY = KeyDispatchDataCodec.of(CODEC);

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, AlekseysHordes.MODID);

    static {
        TYPES.register("city_climate", () -> CODEC);
    }

    static void register(IEventBus modBus) { TYPES.register(modBus); }

    private final Part part;
    private final DensityFunction continents, erosion, ridges;
    /** Null until {@link CityGround#wire}: then there are no cities. */
    @Nullable private final CityGround ground;
    private final boolean seeded;
    private final int hash;

    private CityClimate(Part part, DensityFunction continents, DensityFunction erosion, DensityFunction ridges, @Nullable CityGround ground, boolean seeded) {
        this.part = part;
        this.continents = continents;
        this.erosion = erosion;
        this.ridges = ridges;
        this.ground = ground;
        this.seeded = seeded;
        this.hash = Objects.hash(part, continents, erosion, ridges, System.identityHashCode(ground), seeded);
    }

    CityClimate in(CityGround ground) { return new CityClimate(part, continents, erosion, ridges, ground, false); }

    CityClimate part(Part part) { return new CityClimate(part, continents, erosion, ridges, ground, seeded); }

    /** The value without any city. */
    double wild(Part part, FunctionContext at) {
        return switch (part) {
            case CONTINENTS -> continents.compute(at);
            case EROSION -> erosion.compute(at);
            case RIDGES -> ridges.compute(at);
            case MASK -> 0;
        };
    }

    @Override
    public double compute(FunctionContext at) {
        double mask = ground == null || !seeded ? 0 : ground.signedMask(at.blockX(), at.blockZ(), this), m = Math.abs(mask);
        if (part == Part.MASK) return m;
        double city = part == Part.CONTINENTS ? CityGround.CONTINENTS : part == Part.EROSION ? CityGround.EROSION : Math.signum(mask) * CityGround.RIDGES;
        return m >= 1 ? city : m <= 0 ? wild(part, at) : Mth.lerp(m, wild(part, at), city);
    }

    @Override
    public void fillArray(double[] out, ContextProvider provider) { provider.fillAllDirectly(out, this); }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        if (seeded) return visitor.apply(this);
        // the first walk after the ground is known is the one that seeds the noises
        return visitor.apply(new CityClimate(part, continents.mapAll(visitor), erosion.mapAll(visitor), ridges.mapAll(visitor), ground, ground != null));
    }

    @Override
    public double minValue() { return part == Part.MASK ? 0 : -2; }

    @Override
    public double maxValue() { return part == Part.MASK ? 1 : 2; }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() { return KEY; }

    @Override
    public int hashCode() { return hash; }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof CityClimate c && hash == c.hash && part == c.part && ground == c.ground && seeded == c.seeded
                && continents.equals(c.continents) && erosion.equals(c.erosion) && ridges.equals(c.ridges);
    }
}
