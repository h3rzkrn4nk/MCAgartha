package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Signed horizontal distance, in blocks, to the zero contour of a 2D field: f / |grad f|.
 *
 * <p>Climate noises change at very different rates from place to place, so thresholds in
 * noise units become walls 2 blocks wide in one spot and 40 in another. Converting the
 * field to an approximate distance lets the coastal cliff face, overhang and notch use
 * block-scale widths. The input is sampled at four neighbours, so it must be a pure
 * noise expression (no column caches); wrap this function itself in a column cache.
 *
 * <p>With {@code grid} > 1 the distance is evaluated only at grid corners and bilinearly
 * interpolated (the distance field is smooth, nearly linear near its contour). Corners
 * are shared by neighbouring columns through a small per-thread cache, so a 16x16 chunk
 * evaluates 25 corners at grid 4 instead of 256 columns.
 */
public record ContourDistanceDensity(DensityFunction input, int step, double limit, double cutoff, int grid) implements DensityFunction {
    static final MapCodec<ContourDistanceDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("input").forGetter(ContourDistanceDensity::input),
            Codec.intRange(1, 16).optionalFieldOf("step", 2).forGetter(ContourDistanceDensity::step),
            Codec.doubleRange(1, 4096).optionalFieldOf("limit", 64.0).forGetter(ContourDistanceDensity::limit),
            // Field value beyond which the contour is certainly further than `limit` blocks
            // (|f| > max gradient * limit): return +/-limit after one sample instead of five.
            Codec.doubleRange(0, 1.0E9).optionalFieldOf("cutoff", 1.0E9).forGetter(ContourDistanceDensity::cutoff),
            Codec.intRange(1, 16).optionalFieldOf("grid", 1).forGetter(ContourDistanceDensity::grid)
    ).apply(i, ContourDistanceDensity::new));
    private static final KeyDispatchDataCodec<ContourDistanceDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    private static final int CACHE_SIZE = 256;
    private static final class Corners {
        Object owner;
        final long[] keys = new long[CACHE_SIZE];
        final double[] values = new double[CACHE_SIZE];
        final boolean[] filled = new boolean[CACHE_SIZE];
    }
    private static final ThreadLocal<Corners> CORNERS = ThreadLocal.withInitial(Corners::new);

    @Override public double compute(FunctionContext context) {
        int x = context.blockX(), z = context.blockZ();
        if (grid <= 1) return distance(x, z);
        int gx = Math.floorDiv(x, grid), gz = Math.floorDiv(z, grid);
        double fx = (x - gx * grid) / (double) grid, fz = (z - gz * grid) / (double) grid;
        Corners cache = CORNERS.get();
        if (cache.owner != this) {
            cache.owner = this;
            java.util.Arrays.fill(cache.filled, false);
        }
        double a = corner(cache, gx, gz), b = fx == 0 ? a : corner(cache, gx + 1, gz);
        double c = fz == 0 ? a : corner(cache, gx, gz + 1);
        double d = fx == 0 ? c : fz == 0 ? b : corner(cache, gx + 1, gz + 1);
        return (a * (1 - fx) + b * fx) * (1 - fz) + (c * (1 - fx) + d * fx) * fz;
    }

    private double corner(Corners cache, int gx, int gz) {
        long key = ((long) gx << 32) ^ (gz & 0xFFFFFFFFL);
        int slot = (int) ((gx * 31 + gz) & (CACHE_SIZE - 1));
        if (cache.filled[slot] && cache.keys[slot] == key) return cache.values[slot];
        double value = distance(gx * grid, gz * grid);
        cache.keys[slot] = key;
        cache.values[slot] = value;
        cache.filled[slot] = true;
        return value;
    }

    private double distance(int x, int z) {
        double f = input.compute(new SinglePointContext(x, 0, z));
        if (f > cutoff) return limit;
        if (f < -cutoff) return -limit;
        double gx = input.compute(new SinglePointContext(x + step, 0, z)) - input.compute(new SinglePointContext(x - step, 0, z));
        double gz = input.compute(new SinglePointContext(x, 0, z + step)) - input.compute(new SinglePointContext(x, 0, z - step));
        double gradient = Math.hypot(gx, gz) / (2.0 * step);
        if (gradient < 1.0E-9) return f >= 0 ? limit : -limit;
        return Math.clamp(f / gradient, -limit, limit);
    }

    @Override public void fillArray(double[] output, ContextProvider provider) { provider.fillAllDirectly(output, this); }
    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new ContourDistanceDensity(input.mapAll(visitor), step, limit, cutoff, grid));
    }
    @Override public double minValue() { return -limit; }
    @Override public double maxValue() { return limit; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
