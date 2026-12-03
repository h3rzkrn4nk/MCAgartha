package dev.agartha.validation;

import dev.agartha.world.GuardedCaveDensity;
import java.util.Random;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/** Dev benchmark preflight: compares against the original vanilla range-choice graph. */
public final class GuardedCaveDensityVerification {
    private static final double LIMIT = 1_000_000.0;

    public static void verify() {
        var terrain = new Input();
        var continents = new Input();
        var caves = new Input();
        var optimized = new GuardedCaveDensity(terrain, continents, caves, DensityFunctions.zero(), 0.0, 5, 90, 15, .62, -.32);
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
