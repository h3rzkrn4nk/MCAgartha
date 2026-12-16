package dev.agartha.validation;

import dev.agartha.world.GuardedCaveDensity;
import dev.agartha.world.StagedNoiseDensity;
import java.util.Random;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Dev benchmark preflight: compares against the original vanilla range-choice graph. */
public final class GuardedCaveDensityVerification {
    private static final double LIMIT = 1_000_000.0;

    public static void verify() {
        var terrain = new Input();
        var continents = new Input();
        var caves = new Input();
        var noTunnels = DensityFunctions.constant(-1);
        var optimized = new GuardedCaveDensity(terrain, continents, caves, DensityFunctions.zero(), 0.0, 5, 90, 15, .62, -.32, noTunnels,
                java.util.Optional.empty());
        // Same graph as 338ece3 (cache markers are identities outside NoiseChunk).
        DensityFunction reference = DensityFunctions.rangeChoice(continents, -LIMIT, -.32, terrain,
                DensityFunctions.rangeChoice(DensityFunctions.yClampedGradient(-4064, 4062, -4064, 4062), 5, 90,
                    DensityFunctions.rangeChoice(
                        DensityFunctions.rangeChoice(terrain, 15, LIMIT, caves, DensityFunctions.constant(-1)),
                        .62, LIMIT, DensityFunctions.constant(-1), terrain), terrain));
        double[] heights = {-10, -1, 0, Math.nextDown(15.0), 15, Math.nextUp(15.0),
                100, Math.nextDown(LIMIT), LIMIT, Double.NaN};
        double[] climate = {-LIMIT, -1, Math.nextDown(-.32), -.32, Math.nextUp(-.32), 1};
        double[] noise = {-1, Math.nextDown(.62), .62, Math.nextUp(.62), LIMIT, Double.NaN};
        int[] ys = {0, 4, 5, 6, 89, 90, 91, 383};
        int comparisons = 0;
        for (double h : heights) for (double c : climate) for (double n : noise) for (int y : ys) {
            terrain.value = h; continents.value = c; caves.value = n;
            compare(reference, optimized, y);
            comparisons++;
        }
        var random = new Random(12345);
        for (int i = 0; i < 100_000; i++) {
            terrain.value = random.nextDouble() * 400 - 100;
            continents.value = random.nextDouble() * 2 - 1;
            caves.value = random.nextDouble() * 2 - 1;
            compare(reference, optimized, random.nextInt(384));
            comparisons++;
        }
        // One terrain sample and no irrelevant climate/cave samples above the cave band.
        terrain.calls = continents.calls = caves.calls = 0;
        optimized.compute(new DensityFunction.SinglePointContext(0, 100, 0));
        if (terrain.calls != 1 || continents.calls != 0 || caves.calls != 0)
            throw new AssertionError("Unnecessary density evaluation outside cave band");
        System.out.println("Guarded cave density: " + comparisons + " exact comparisons passed");
        verifyTunnels();
        verifyStagedNoise();
    }

    private static void verifyTunnels() {
        var terrain = new Input();
        terrain.value = 20;
        var continents = new Input();
        var tunnels = new Input();
        var density = new GuardedCaveDensity(terrain, continents, DensityFunctions.zero(), DensityFunctions.zero(),
                0, 5, 90, 15, .62, -.32, tunnels, java.util.Optional.empty());
        var inside = new DensityFunction.SinglePointContext(0, 40, 0);
        if (density.compute(inside) != -1) throw new AssertionError("Tunnel did not open through solid rock");
        if (density.compute(new DensityFunction.SinglePointContext(0, 90, 0)) != 20 || tunnels.calls != 1)
            throw new AssertionError("Tunnel crossed the cave height guard");
        continents.value = -.5;
        if (density.compute(inside) != 20 || tunnels.calls != 1) throw new AssertionError("Tunnel reached the seabed");
        continents.value = 0;
        terrain.value = 14;
        if (density.compute(inside) != 14 || tunnels.calls != 1) throw new AssertionError("Tunnel broke the roof cover");
        terrain.value = 20;
        tunnels.value = -.01;
        if (density.compute(inside) != 20) throw new AssertionError("Tunnel stayed open past its end");
    }

    /** The staged cave noise against plain sampling: every value it finishes is bit-identical, it
     *  stops only where no cave can open, and the guarded density built on it matches exactly. */
    private static void verifyStagedNoise() {
        var parameters = new NormalNoise.NoiseParameters(-5, 1.0, 0.7, 0.45, 0.2); // agartha:cave_chambers
        var normal = NormalNoise.create(RandomSource.create(20261208L), parameters);
        var staged = new StagedNoiseDensity(new DensityFunction.NoiseHolder(Holder.direct(parameters), normal), 0.8, 0.8);
        if (!staged.staged()) throw new AssertionError("Staged noise cannot read the octaves");
        var plain = new Plain(staged);
        var terrain = new Input();
        var continents = new Input();
        var boost = new Input();
        var noTunnels = DensityFunctions.constant(-1);
        var bound = new Input();
        var optimized = new GuardedCaveDensity(terrain, continents, staged, boost, 0.5, 5, 90, 15, .62, -.32, noTunnels,
                java.util.Optional.empty());
        var reference = new GuardedCaveDensity(terrain, continents, plain, boost, 0.5, 5, 90, 15, .62, -.32, noTunnels,
                java.util.Optional.empty());
        // With a cheap bound of the boost: the same density as the reference, which uses no bound.
        var bounded = new GuardedCaveDensity(terrain, continents, staged, boost, 0.5, 5, 90, 15, .62, -.32, noTunnels,
                java.util.Optional.of(bound));
        var random = new Random(777);
        long stopped = 0, comparisons = 0;
        for (int i = 0; i < 2_000_000; i++) {
            int x = random.nextInt(2_000_000) - 1_000_000, y = random.nextInt(100), z = random.nextInt(2_000_000) - 1_000_000;
            var context = new DensityFunction.SinglePointContext(x, y, z);
            double exact = normal.getValue(x * 0.8, y * 0.8, z * 0.8);
            if (Double.doubleToLongBits(exact) != Double.doubleToLongBits(staged.compute(context)))
                throw new AssertionError("Staged noise compute differs at " + x + "," + y + "," + z);
            boost.value = random.nextInt(4) == 0 ? 0.0 : random.nextDouble() * 0.5;
            bound.value = Math.min(0.5, boost.value + (random.nextBoolean() ? 0.0 : random.nextDouble() * 0.15));
            double result = staged.valueOrBelow(context, .62, 0.5, boost);
            if (result == Double.NEGATIVE_INFINITY) {
                stopped++;
                if (exact >= .62 || exact + boost.value >= .62)
                    throw new AssertionError("Staged noise stopped where a cave opens at " + x + "," + y + "," + z);
            } else if (Double.doubleToLongBits(result) != Double.doubleToLongBits(exact)) {
                throw new AssertionError("Staged noise value differs at " + x + "," + y + "," + z);
            }
            terrain.value = random.nextDouble() * 120 - 20;
            continents.value = random.nextDouble() * 2 - 1;
            if (Double.doubleToLongBits(reference.compute(context)) != Double.doubleToLongBits(optimized.compute(context)))
                throw new AssertionError("Guarded density with staged noise differs at " + x + "," + y + "," + z);
            if (Double.doubleToLongBits(reference.compute(context)) != Double.doubleToLongBits(bounded.compute(context)))
                throw new AssertionError("Guarded density with a boost bound differs at " + x + "," + y + "," + z);
            comparisons += 4;
        }
        System.out.println("Staged cave noise: " + comparisons + " exact comparisons passed, stopped early at "
                + (100 * stopped / 2_000_000) + "% of samples");
    }

    /** The staged noise seen as a plain function, so the guarded density takes its ordinary path. */
    private record Plain(StagedNoiseDensity noise) implements DensityFunction.SimpleFunction {
        @Override public double compute(FunctionContext context) { return noise.compute(context); }
        @Override public double minValue() { return noise.minValue(); }
        @Override public double maxValue() { return noise.maxValue(); }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            throw new UnsupportedOperationException("Verification input is not serialized");
        }
    }

    private static void compare(DensityFunction reference, DensityFunction optimized, int y) {
        var context = new DensityFunction.SinglePointContext(-17, y, 31);
        double expected = reference.compute(context);
        double actual = optimized.compute(context);
        if (Double.doubleToLongBits(expected) != Double.doubleToLongBits(actual))
            throw new AssertionError("Density mismatch at Y=" + y + ": " + expected + " != " + actual);
    }

    private static final class Input implements DensityFunction.SimpleFunction {
        double value;
        int calls;
        @Override public double compute(FunctionContext context) { calls++; return value; }
        @Override public double minValue() { return -Double.MAX_VALUE; }
        @Override public double maxValue() { return Double.MAX_VALUE; }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            throw new UnsupportedOperationException("Verification input is not serialized");
        }
    }
}
