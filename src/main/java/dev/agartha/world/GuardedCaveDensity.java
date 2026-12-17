package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.DensityFunctions.TwoArgumentSimpleFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;

/** Fuses the final-density range choices without changing samples or terrain arithmetic.
 *
 * <p>{@code boost} (optional) is added to the cave noise, but only evaluated where the
 * noise is within {@code max_boost} of the threshold: elsewhere it cannot change the
 * outcome. It must stay within 0..max_boost. An optional tunnel field opens additional
 * passages where it is nonnegative, subject to the same depth and cover guards.
 *
 * <p>{@code boost_bound} (optional) is a cheap function never below {@code boost}. The cave
 * noise's early stops and the chamber test consult it first, so the boost itself (which may sample
 * its own 3D noise) is only computed where the bound cannot rule a chamber out. Results are
 * unchanged: a cell is ruled out only where even the bound could not open it.
 *
 * <p>With {@code caves} an {@code agartha:staged_noise}, the cave noise also stops after its
 * coarse octaves where the finer ones could not reach the threshold ({@link StagedNoiseDensity}). */
public record GuardedCaveDensity(DensityFunction terrain, DensityFunction continents,
        DensityFunction caves, DensityFunction boost, double maxBoost, int minY, int maxY, double minCover,
        double caveThreshold, double landStart, DensityFunction tunnels, Optional<DensityFunction> boostBound)
        implements DensityFunction {
    @SuppressWarnings("null") // DFU's generic codec getters do not declare nullness.
    static final MapCodec<GuardedCaveDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("terrain").forGetter(GuardedCaveDensity::terrain),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(GuardedCaveDensity::continents),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("caves").forGetter(GuardedCaveDensity::caves),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("boost", DensityFunctions.zero()).forGetter(GuardedCaveDensity::boost),
            Codec.doubleRange(0, 10).optionalFieldOf("max_boost", 0.0).forGetter(GuardedCaveDensity::maxBoost),
            Codec.INT.fieldOf("min_y").forGetter(GuardedCaveDensity::minY),
            Codec.INT.fieldOf("max_y").forGetter(GuardedCaveDensity::maxY),
            Codec.DOUBLE.fieldOf("min_cover").forGetter(GuardedCaveDensity::minCover),
            Codec.DOUBLE.fieldOf("cave_threshold").forGetter(GuardedCaveDensity::caveThreshold),
            Codec.DOUBLE.fieldOf("land_start").forGetter(GuardedCaveDensity::landStart),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("tunnels", DensityFunctions.constant(-1)).forGetter(GuardedCaveDensity::tunnels),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("boost_bound").forGetter(GuardedCaveDensity::boostBound)
    ).apply(instance, GuardedCaveDensity::new));
    private static final KeyDispatchDataCodec<GuardedCaveDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    // Preserve the finite range-choice bounds of the authored graph, too.
    private static final double LIMIT = 1_000_000.0;

    @Override public double compute(FunctionContext context) {
        double height = terrain.compute(context);
        int y = context.blockY();
        if (y < minY || y >= maxY || !canCarve(context, height)) return height;
        return carve(context, height, Double.POSITIVE_INFINITY);
    }

    private boolean canCarve(FunctionContext context, double height) {
        if (!(height >= minCover && height < LIMIT)) return false;
        double c = continents.compute(context);
        return !(c >= -LIMIT && c < landStart);
    }

    private double carve(FunctionContext context, double height, double upper) {
        // A bound can only rule out the chamber. Independent tunnels still get their test.
        DensityFunction bound = boostBound.orElse(boost);
        if (upper < caveThreshold && upper < LIMIT
                && (upper + maxBoost < caveThreshold
                || (boostBound.isPresent() && upper + bound.compute(context) < caveThreshold))) {
            return tunnels.compute(context) >= 0.0 ? -1.0 : height;
        }
        double cave = caves instanceof StagedNoiseDensity staged
                ? staged.valueOrBelow(context, caveThreshold, maxBoost, bound) : caves.compute(context);
        if (!(cave < LIMIT)) return height;
        if (cave >= caveThreshold) return -1.0;
        if (cave + maxBoost >= caveThreshold
                && (boostBound.isEmpty() || cave + boostBound.get().compute(context) >= caveThreshold)) {
            double chamber = cave + boost.compute(context);
            if (chamber >= caveThreshold && chamber < LIMIT) return -1.0;
        }
        return tunnels.compute(context) >= 0.0 ? -1.0 : height;
    }

    @Override public void fillArray(double[] output, ContextProvider provider) {
        if (provider instanceof NoiseChunk chunk
                && output.length == chunk.cellWidth * chunk.cellWidth * chunk.cellHeight
                && tryFillCell(output, chunk, chunk.cellWidth)) return;
        provider.fillAllDirectly(output, this);
    }

    boolean tryFillCell(double[] output, ContextProvider provider, int width) {
        // Recognize land_height after vanilla has resolved the holders. Only the column
        // and Y gradient are separable. Custom graphs and non-cell providers stay scalar.
        if (terrain instanceof TwoArgumentSimpleFunction sum && sum.type() == TwoArgumentSimpleFunction.Type.ADD
                && sum.argument1() instanceof TwoArgumentSimpleFunction base && base.type() == TwoArgumentSimpleFunction.Type.ADD
                && base.argument1() instanceof ColumnCacheDensity surface
                && base.argument2() instanceof TwoArgumentSimpleFunction scale && scale.type() == TwoArgumentSimpleFunction.Type.MUL
                && scale.argument1().equals(DensityFunctions.constant(-1))
                && scale.argument2() instanceof DensityFunctions.YClampedGradient gradient
                && sum.argument2() instanceof DensityFunctions.RangeChoice cliff && gradient.equals(cliff.input())
                && cliff.whenOutOfRange().equals(DensityFunctions.zero())) {
            fillCell(output, provider, width * width, surface, gradient, cliff);
            return true;
        }
        return false;
    }

    private void fillCell(double[] output, ContextProvider provider, int plane, ColumnCacheDensity surface,
            DensityFunctions.YClampedGradient gradient, DensityFunctions.RangeChoice cliff) {
        // NoiseChunk visits X/Z planes from top to bottom. Use the last plane as
        // scratch until we overwrite it, so each column is read once per cell.
        int scratch = output.length - plane;
        for (int i = 0; i < plane; i++) output[scratch + i] = surface.compute(provider.forIndex(i));
        double[] bounds = null;
        int boundsStart = -1;
        for (int start = 0; start < output.length; start += plane) {
            FunctionContext top = provider.forIndex(start);
            int y = top.blockY();
            // minecraft:y is a clamped floating-point gradient, not necessarily exactly y.
            double level = gradient.compute(top);
            boolean overhang = level >= cliff.minInclusive() && level < cliff.maxExclusive();
            boolean cavesHere = y >= minY && y < maxY;
            if (!overhang && !cavesHere) {
                for (int i = 0; i < plane; i++) output[start + i] = (output[scratch + i] - level) + 0.0;
                continue;
            }
            for (int i = 0; i < plane; i++) {
                FunctionContext point = provider.forIndex(start + i);
                double height = (output[scratch + i] - level) + (overhang ? cliff.whenInRange().compute(point) : 0.0);
                if (cavesHere && canCarve(point, height)) {
                    // Bound four consecutive 4x4 planes together, lazily so ocean
                    // and uncovered cells never pay for any chamber noise.
                    if (plane == 16 && caves instanceof StagedNoiseDensity staged
                            && (bounds == null || start >= boundsStart + 64)) {
                        if (bounds == null) bounds = new double[64];
                        boundsStart = start;
                        staged.fillCubeBounds(bounds, point.blockX() - i / 4, y, point.blockZ() - i % 4);
                    }
                    double upper = bounds == null ? Double.POSITIVE_INFINITY : bounds[start + i - boundsStart];
                    height = carve(point, height, upper);
                }
                output[start + i] = height;
            }
        }
    }

    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new GuardedCaveDensity(terrain.mapAll(visitor), continents.mapAll(visitor),
                caves.mapAll(visitor), boost.mapAll(visitor), maxBoost, minY, maxY, minCover, caveThreshold, landStart,
                tunnels.mapAll(visitor), boostBound.map(b -> b.mapAll(visitor))));
    }

    @Override public double minValue() { return Math.min(-1.0, terrain.minValue()); }
    @Override public double maxValue() { return Math.max(-1.0, terrain.maxValue()); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
