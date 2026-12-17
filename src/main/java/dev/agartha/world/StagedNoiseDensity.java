package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.mixin.NormalNoiseAccessor;
import dev.agartha.mixin.PerlinNoiseAccessor;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;

/**
 * {@code minecraft:noise} that can stop early. {@link #compute} is the vanilla noise function, value
 * for value. {@link #valueOrBelow} adds the octaves itself, coarsest first, in the same order and with
 * the same arithmetic as {@link PerlinNoise#getValue} and {@link NormalNoise#getValue}, so a value it
 * finishes is bit-identical. After each octave it bounds what the finer octaves can still add, and
 * stops when even that could not reach the caller's threshold.
 *
 * <p>The bound: one {@link ImprovedNoise} sample (with no y fudge) is a smoothstep-weighted blend of
 * eight corner dot products with gradients of two unit components, which never exceeds 1.0364 in
 * magnitude (vanilla's own {@code maxValue} assumes 2.0). {@link #SAMPLE_BOUND} adds margin to that.
 */
public final class StagedNoiseDensity implements DensityFunction {
    @SuppressWarnings("null") // DFU's generic codec getters do not declare nullness.
    static final MapCodec<StagedNoiseDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(s -> s.noise),
            Codec.DOUBLE.fieldOf("xz_scale").forGetter(s -> s.xzScale),
            Codec.DOUBLE.fieldOf("y_scale").forGetter(s -> s.yScale)
    ).apply(i, StagedNoiseDensity::new));
    private static final KeyDispatchDataCodec<StagedNoiseDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    /** Largest magnitude of one ImprovedNoise sample, with margin (the true maximum is about 1.0364). */
    static final double SAMPLE_BOUND = 1.05;
    /** NormalNoise's input factor for its second octave set. */
    private static final double SECOND_INPUT = 1.0181268882175227;
    /** The first octave after which the boost is evaluated to stop early. */
    private static final int BOOST_FROM = 1;
    /** Absolute margin for rounding in the bound. */
    private static final double EPSILON = 1e-9;

    private final NoiseHolder noise;
    private final double xzScale;
    private final double yScale;
    /** Null until the noise is instantiated, or when its internals are out of reach. */
    private final Octaves octaves;
    private final CubeError cubeError;

    public StagedNoiseDensity(NoiseHolder noise, double xzScale, double yScale) {
        this.noise = noise;
        this.xzScale = xzScale;
        this.yScale = yScale;
        this.octaves = Octaves.of(noise.noise());
        this.cubeError = CubeError.of(octaves, xzScale, yScale);
    }

    /** The octave tables of both halves of a {@link NormalNoise}, in sampling order. */
    private record Octaves(ImprovedNoise[] first, double[] firstAmplitudes, double firstInput, double firstValue,
            ImprovedNoise[] second, double[] secondAmplitudes, double secondInput, double secondValue,
            double valueFactor, double[] rest) {
        static Octaves of(NormalNoise normal) {
            if (normal == null || !((Object) normal instanceof NormalNoiseAccessor accessor)) return null;
            PerlinNoise a = accessor.agartha$first(), b = accessor.agartha$second();
            if (!((Object) a instanceof PerlinNoiseAccessor pa) || !((Object) b instanceof PerlinNoiseAccessor pb)) return null;
            ImprovedNoise[] first = pa.agartha$noiseLevels(), second = pb.agartha$noiseLevels();
            if (first.length != second.length) return null;
            int n = first.length;
            double[] firstAmplitudes = amplitudes(pa.agartha$amplitudes(), n), secondAmplitudes = amplitudes(pb.agartha$amplitudes(), n);
            // rest[k]: the most octaves k.. of both halves can add, before the value factor.
            double[] rest = new double[n + 1];
            for (int k = n - 1; k >= 0; k--) {
                double v1 = pa.agartha$lowestFreqValueFactor() / Math.pow(2.0, k);
                double v2 = pb.agartha$lowestFreqValueFactor() / Math.pow(2.0, k);
                double term = (first[k] == null ? 0 : Math.abs(firstAmplitudes[k]) * v1)
                        + (second[k] == null ? 0 : Math.abs(secondAmplitudes[k]) * v2);
                rest[k] = rest[k + 1] + term * SAMPLE_BOUND * (1 + 1e-9);
            }
            return new Octaves(first, firstAmplitudes, pa.agartha$lowestFreqInputFactor(), pa.agartha$lowestFreqValueFactor(),
                    second, secondAmplitudes, pb.agartha$lowestFreqInputFactor(), pb.agartha$lowestFreqValueFactor(),
                    accessor.agartha$valueFactor(), rest);
        }

        private static double[] amplitudes(DoubleList list, int n) {
            double[] out = new double[n];
            for (int i = 0; i < n; i++) out[i] = list.getDouble(i);
            return out;
        }
    }

    /** Whether {@link #valueOrBelow} can stop early: the noise is instantiated and readable. */
    public boolean staged() {
        return octaves != null;
    }

    /**
     * An upper bound for a 4x4x4 block cube, including the unsampled fine octaves.
     * Only the first two octave pairs are sampled, at the eight corners. If this
     * cannot rule out a cave the caller still samples the exact noise as usual.
     *
     * <p>Along any axis ImprovedNoise interpolates two affine functions a and b
     * with quintic smoothstep s. The second derivative is
     * 2s'(b'-a') + s''(b-a). Gradients have components in [-1,1], so the slope
     * difference is at most 2. The two distances along this axis sum to 1; each
     * other axis contributes at most 2 * 0.5 after averaging the corner distances
     * with smoothstep weights. Thus {@code |b-a| <= 3, |s'| <= 1.875, |s''| < 6} and
     * the second derivative is bounded by 26, including across lattice cells.
     *
     * <p>Linear interpolation at offsets 0,1,2,3 has error at most that bound
     * times the squared octave step (max i*(3-i)/2 = 1). The three axis errors
     * add, since each interpolation is a convex combination. Include extra margin
     * for rounding. A corner has no interpolation error on any axis.
     */
    private record CubeError(double tail, double horizontal, double vertical) {
        static CubeError of(Octaves o, double xzScale, double yScale) {
            if (o == null || o.first.length < 2 || o.firstInput > 1 || o.secondInput > 1
                    || Math.abs(xzScale) > 1 || Math.abs(yScale) > 1) return null;
            double tail = o.rest[2];
            double curvature = 0;
            for (int i = 0; i < 2; i++) {
                double frequency = 1 << i;
                double first = o.firstInput * frequency;
                double second = o.secondInput * SECOND_INPUT * frequency;
                double a = Math.abs(o.firstAmplitudes[i]) * o.firstValue / frequency;
                double b = Math.abs(o.secondAmplitudes[i]) * o.secondValue / frequency;
                curvature += 26 * (a * first * first + b * second * second);
                tail += (a + b) * 1e-6;
            }
            return new CubeError(tail, curvature * xzScale * xzScale * o.valueFactor,
                    curvature * yScale * yScale * o.valueFactor);
        }
    }

    void fillCubeBounds(double[] bounds, int x, int topY, int z) {
        if (cubeError == null) {
            java.util.Arrays.fill(bounds, Double.POSITIVE_INFINITY);
            return;
        }
        Octaves o = octaves;
        // Match NoiseChunk's descending Y, then X, then Z order. Fill the edges
        // parallel to Z first, then each X row and finally the two interior planes.
        for (int dy = 0; dy <= 3; dy += 3) {
            for (int dx = 0; dx <= 3; dx += 3) {
                int row = dy * 16 + dx * 4;
                for (int dz = 0; dz <= 3; dz += 3) {
                    double bx = (x + dx) * xzScale, by = (topY - dy) * yScale, bz = (z + dz) * xzScale;
                    double value = coarse(o.first, o.firstAmplitudes, o.firstInput, o.firstValue, bx, by, bz)
                            + coarse(o.second, o.secondAmplitudes, o.secondInput, o.secondValue,
                                    bx * SECOND_INPUT, by * SECOND_INPUT, bz * SECOND_INPUT);
                    bounds[row + dz] = (value + cubeError.tail) * o.valueFactor + EPSILON;
                }
                interpolateBounds(bounds, row, 1, cubeError.horizontal);
            }
            for (int i = 0; i < 4; i++) interpolateBounds(bounds, dy * 16 + i, 4, cubeError.horizontal);
        }
        for (int i = 0; i < 16; i++) interpolateBounds(bounds, i, 16, cubeError.vertical);
    }

    private static void interpolateBounds(double[] bounds, int start, int stride, double error) {
        double a = bounds[start], b = bounds[start + 3 * stride];
        double step = (b - a) / 3;
        bounds[start + stride] = a + step + error;
        bounds[start + 2 * stride] = b - step + error;
    }

    private static double coarse(ImprovedNoise[] levels, double[] amplitudes, double input, double weight,
            double x, double y, double z) {
        double value = 0;
        for (int i = 0; i < 2; i++) {
            if (levels[i] != null) {
                value += amplitudes[i] * levels[i].noise(PerlinNoise.wrap(x * input), PerlinNoise.wrap(y * input),
                        PerlinNoise.wrap(z * input)) * weight;
            }
            input *= 2;
            weight *= 0.5;
        }
        return value;
    }

    @Override public double compute(FunctionContext context) {
        return noise.getValue(context.blockX() * xzScale, context.blockY() * yScale, context.blockZ() * xzScale);
    }

    /** The same wired sampler without the CPU cave threshold shortcuts. */
    public DensityFunction fullNoise() {
        return DensityFunctions.noise(noise.noiseData(), xzScale, yScale).mapAll(new Visitor() {
            @Override public DensityFunction apply(DensityFunction function) { return function; }
            @Override public NoiseHolder visitNoise(NoiseHolder ignored) { return noise; }
        });
    }

    /**
     * The exact {@link #compute} value, or negative infinity once it is certain that neither the value
     * nor the value plus {@code boost} reaches {@code threshold} (with {@code boost} at most
     * {@code maxBoost}; it is only evaluated when {@code maxBoost} alone leaves the question open, and
     * not before the second octave).
     */
    public double valueOrBelow(FunctionContext context, double threshold, double maxBoost, DensityFunction boost) {
        Octaves o = octaves;
        if (o == null) return compute(context);
        double x = context.blockX() * xzScale, y = context.blockY() * yScale, z = context.blockZ() * xzScale;
        double x2 = x * SECOND_INPUT, y2 = y * SECOND_INPUT, z2 = z * SECOND_INPUT;
        double v1 = 0.0, v2 = 0.0;
        double f1 = o.firstInput, s1 = o.firstValue, f2 = o.secondInput, s2 = o.secondValue;
        double added = Double.NaN;
        int n = o.first.length;
        for (int i = 0; i < n; i++) {
            ImprovedNoise a = o.first[i];
            if (a != null) {
                double sample = a.noise(PerlinNoise.wrap(x * f1), PerlinNoise.wrap(y * f1), PerlinNoise.wrap(z * f1));
                v1 += o.firstAmplitudes[i] * sample * s1;
            }
            f1 *= 2.0;
            s1 /= 2.0;
            ImprovedNoise b = o.second[i];
            if (b != null) {
                double sample = b.noise(PerlinNoise.wrap(x2 * f2), PerlinNoise.wrap(y2 * f2), PerlinNoise.wrap(z2 * f2));
                v2 += o.secondAmplitudes[i] * sample * s2;
            }
            f2 *= 2.0;
            s2 /= 2.0;
            if (i + 1 < n) {
                double upper = (v1 + v2 + o.rest[i + 1]) * o.valueFactor + EPSILON;
                if (upper + maxBoost < threshold) return Double.NEGATIVE_INFINITY;
                // The boost (or its cheap bound) costs about one octave: only ask once the bound is tight.
                if (i >= BOOST_FROM && upper < threshold) {
                    if (Double.isNaN(added)) added = boost.compute(context);
                    if (upper + added < threshold) return Double.NEGATIVE_INFINITY;
                }
            }
        }
        return (v1 + v2) * o.valueFactor;
    }

    @Override public void fillArray(double[] output, ContextProvider provider) {
        provider.fillAllDirectly(output, this);
    }

    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new StagedNoiseDensity(visitor.visitNoise(noise), xzScale, yScale));
    }

    @Override public double minValue() { return -maxValue(); }
    @Override public double maxValue() { return noise.maxValue(); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
