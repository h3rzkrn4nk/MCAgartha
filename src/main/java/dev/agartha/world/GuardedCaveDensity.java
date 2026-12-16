package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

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
        if (y < minY || y >= maxY || !(height >= minCover && height < LIMIT)) return height;
        double c = continents.compute(context);
        if (c >= -LIMIT && c < landStart) return height;
        // A staged noise stops as soon as no cave can open here (negative infinity), which the
        // tests below treat like any other value too low for a cave.
        // The staged noise only needs an upper bound of the boost to stop early.
        DensityFunction bound = boostBound.orElse(boost);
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
        provider.fillAllDirectly(output, this);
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
