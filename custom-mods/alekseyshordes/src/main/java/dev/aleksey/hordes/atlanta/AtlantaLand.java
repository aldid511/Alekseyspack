package dev.aleksey.hordes.atlanta;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Density function alekseyshordes:atlanta_land: blocks between here and the first free height of the map, above 0 in the ground. */
enum AtlantaLand implements DensityFunction.SimpleFunction {
    INSTANCE;

    static final MapCodec<AtlantaLand> CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<AtlantaLand> KEY = KeyDispatchDataCodec.of(CODEC);

    @Override
    public double compute(FunctionContext at) { return AtlantaMap.get().free(at.blockX(), at.blockZ()) - at.blockY(); }

    @Override
    public double minValue() { return -400; }

    @Override
    public double maxValue() { return 400; }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() { return KEY; }
}
