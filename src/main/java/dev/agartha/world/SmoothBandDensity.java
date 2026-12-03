package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Smoothstep ramp, or band of two ramps, evaluating its input once.
 *
 * <p>The terrain generator's {@code ramp(x)} is {@code s*s*(3-2s)} with
 * {@code s = clamp((x - lo) * scale)}, which as vanilla nodes repeats {@code x} three times,
 * and {@code band} multiplies two ramps (six copies). Without shared subexpressions every
 * copy re-sampled its noise. This node does the same arithmetic in the same order:
 * {@code ramp(a) * (1 - ramp(b))}, or {@code ramp(a)} alone when {@code b_scale} is 0.
 * It is pure, so it may sit inside sampled-elsewhere inputs (contour distance, cones).
 */
public record SmoothBandDensity(DensityFunction input, double aLo, double aScale, double bLo, double bScale)
        implements DensityFunction {
    @SuppressWarnings("null") // DFU's generic codec getters do not declare nullness.
    static final MapCodec<SmoothBandDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(SmoothBandDensity::input),
            Codec.DOUBLE.fieldOf("a_lo").forGetter(SmoothBandDensity::aLo),
            Codec.DOUBLE.fieldOf("a_scale").forGetter(SmoothBandDensity::aScale),
            Codec.DOUBLE.optionalFieldOf("b_lo", 0.0).forGetter(SmoothBandDensity::bLo),
            Codec.DOUBLE.optionalFieldOf("b_scale", 0.0).forGetter(SmoothBandDensity::bScale)
    ).apply(i, SmoothBandDensity::new));
    private static final KeyDispatchDataCodec<SmoothBandDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    private static double ramp(double x, double lo, double scale) {
        double s = Math.clamp(scale * (x + -1.0 * lo), 0.0, 1.0);
        return s * s * (3.0 + -1.0 * (2.0 * s));
    }

    @Override public double compute(FunctionContext context) {
        double x = input.compute(context);
        double a = ramp(x, aLo, aScale);
        if (bScale == 0.0 || a == 0.0) return a;
        return a * (1.0 + -1.0 * ramp(x, bLo, bScale));
    }

    @Override public void fillArray(double[] output, ContextProvider provider) { provider.fillAllDirectly(output, this); }
    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SmoothBandDensity(input.mapAll(visitor), aLo, aScale, bLo, bScale));
    }
    @Override public double minValue() { return 0.0; }
    @Override public double maxValue() { return 1.0; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
