package dev.agartha.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Signed climate margin by which a cliff biome (Cliffs, Snowy Cliffs, Volcanic Cliffs)
 *  wins the coast band, from the dimension's own biome source
 *  ({@link AgarthaBiomeSource#coastCliffMargin}). Positive where a cliff biome wins.
 *
 * <p>The coastal cliff lift used to follow an erosion threshold, but Sunlit Shallows and
 * Reefstrand win the band for E -0.1..0.35 in warm humid climates, so those beaches were
 * lifted into 30-60 block plateaus with a sheer wall where they met the land. Feeding
 * this margin to {@code agartha:contour_distance} lifts exactly the cliff biomes. The
 * inputs are the router's raw climate noises (no column caches); depth is the surface
 * depth band, where every coast entry has the same depth range.
 */
public record CoastCliffMarginDensity(VolcanoConeDensity.Climate climate) implements DensityFunction {
    static final MapCodec<CoastCliffMarginDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            VolcanoConeDensity.Climate.CODEC.fieldOf("climate").forGetter(CoastCliffMarginDensity::climate)
    ).apply(i, CoastCliffMarginDensity::new));
    private static final KeyDispatchDataCodec<CoastCliffMarginDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    private static final double SURFACE_DEPTH = 0.3;

    @Override public double compute(FunctionContext context) {
        double e = climate.erosion().compute(context);
        AgarthaBiomeSource source = AgarthaBiomeSource.latest();
        if (source == null) return 0.045 - e;
        return source.coastCliffMargin(climate.temperature().compute(context), climate.humidity().compute(context),
                e, SURFACE_DEPTH, climate.weirdness().compute(context));
    }

    @Override public void fillArray(double[] output, ContextProvider provider) { provider.fillAllDirectly(output, this); }
    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new CoastCliffMarginDensity(climate.mapAll(visitor)));
    }
    @Override public double minValue() { return -4; }
    @Override public double maxValue() { return 4; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
