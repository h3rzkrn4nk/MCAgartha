package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/** Fuses the final-density range choices without changing samples or terrain arithmetic.
 *
 * <p>{@code boost} (optional) is added to the cave noise, but only evaluated where the
 * noise is within {@code max_boost} of the threshold: elsewhere it cannot change the
 * outcome. It must stay within 0..max_boost. The Dreaming Deep / Azure chamber boosts
 * evaluated for every covered cell cost ~25% of generation time.
 *
 * <p>With {@code caves} an {@code agartha:staged_noise}, the cave noise also stops after its
 * coarse octaves where the finer ones could not reach the threshold ({@link StagedNoiseDensity}). */
public record GuardedCaveDensity(DensityFunction terrain, DensityFunction continents,
        DensityFunction caves, DensityFunction boost, double maxBoost, int minY, int maxY, double minCover,
        double caveThreshold, double landStart) implements DensityFunction {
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
            Codec.DOUBLE.fieldOf("land_start").forGetter(GuardedCaveDensity::landStart)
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
        double cave = caves instanceof StagedNoiseDensity staged
                ? staged.valueOrBelow(context, caveThreshold, maxBoost, boost) : caves.compute(context);
        if (!(cave < LIMIT)) return height;
        if (cave >= caveThreshold) return -1.0;
        if (cave + maxBoost < caveThreshold) return height;
        cave += boost.compute(context);
        return cave >= caveThreshold && cave < LIMIT ? -1.0 : height;
    }

    @Override public void fillArray(double[] output, ContextProvider provider) {
        provider.fillAllDirectly(output, this);
    }

    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new GuardedCaveDensity(terrain.mapAll(visitor), continents.mapAll(visitor),
                caves.mapAll(visitor), boost.mapAll(visitor), maxBoost, minY, maxY, minCover, caveThreshold, landStart));
    }

    @Override public double minValue() { return Math.min(-1.0, terrain.minValue()); }
    @Override public double maxValue() { return Math.max(-1.0, terrain.maxValue()); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
