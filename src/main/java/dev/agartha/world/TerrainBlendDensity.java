package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Evaluate a terrain interpolation without duplicating its entire source graph.
 * lowerOnly is the river/lake form: from + (min(from, to) - from) * alpha.
 */
public record TerrainBlendDensity(DensityFunction alpha, DensityFunction from,
        DensityFunction to, boolean lowerOnly) implements DensityFunction {
    static final MapCodec<TerrainBlendDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("alpha").forGetter(TerrainBlendDensity::alpha),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("from").forGetter(TerrainBlendDensity::from),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("to").forGetter(TerrainBlendDensity::to),
            Codec.BOOL.optionalFieldOf("lower_only", false).forGetter(TerrainBlendDensity::lowerOnly)
    ).apply(instance, TerrainBlendDensity::new));
    private static final KeyDispatchDataCodec<TerrainBlendDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    @Override public double compute(FunctionContext context) {
        double weight = Math.clamp(alpha.compute(context), 0.0, 1.0);
        double start = from.compute(context);
        if (weight == 0.0) return start;
        double end = to.compute(context);
        if (lowerOnly) end = Math.min(start, end);
        return start + (end - start) * weight;
    }

    @Override public void fillArray(double[] output, ContextProvider provider) {
        provider.fillAllDirectly(output, this);
    }

    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new TerrainBlendDensity(alpha.mapAll(visitor), from.mapAll(visitor),
                to.mapAll(visitor), lowerOnly));
    }

    @Override public double minValue() { return Math.min(from.minValue(), to.minValue()); }
    @Override public double maxValue() { return lowerOnly ? from.maxValue() : Math.max(from.maxValue(), to.maxValue()); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
