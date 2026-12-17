package dev.agartha.world;

import static net.minecraft.world.level.levelgen.DensityFunctions.add;
import static net.minecraft.world.level.levelgen.DensityFunctions.constant;
import static net.minecraft.world.level.levelgen.DensityFunctions.mul;
import static net.minecraft.world.level.levelgen.DensityFunctions.rangeChoice;
import static net.minecraft.world.level.levelgen.DensityFunctions.yClampedGradient;
import static net.minecraft.world.level.levelgen.DensityFunctions.zero;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.Holder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.junit.jupiter.api.Test;

class GuardedCaveCellTest {
    private record Field(ToDoubleFunction<FunctionContext> sample) implements DensityFunction.SimpleFunction {
        @Override public double compute(FunctionContext context) { return sample.applyAsDouble(context); }
        @Override public double minValue() { return -1024; }
        @Override public double maxValue() { return 1024; }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { throw new UnsupportedOperationException(); }
    }

    private record Cell(int width, int top) implements DensityFunction.ContextProvider {
        @Override public DensityFunction.FunctionContext forIndex(int index) {
            return new DensityFunction.SinglePointContext(-18 + index / width % width,
                    top - index / (width * width), 15 + index % width);
        }
        @Override public void fillAllDirectly(double[] output, DensityFunction density) {
            for (int i = 0; i < output.length; i++) output[i] = density.compute(forIndex(i));
        }
    }

    private static GuardedCaveDensity density(DensityFunction terrain) {
        return new GuardedCaveDensity(terrain, new Field(c -> c.blockX() + 16),
                new Field(c -> (c.blockY() ^ c.blockZ()) & 1), zero(), 0, 5, 90, 15, .62, -.32,
                new Field(c -> c.blockZ() - 17), Optional.empty());
    }

    @Test void matchesScalarAcrossCellSizesCaveAndCliffBoundaries() {
        var surface = new ColumnCacheDensity(new Field(c -> 105.25 + c.blockX() + c.blockZ()));
        var y = yClampedGradient(-4064, 4062, -4064, 4062);
        var overhang = rangeChoice(y, 92, 192, new Field(c -> c.blockY() * .1 - c.blockZ()), zero());
        var density = density(add(add(surface, mul(constant(-1), y)), overhang));
        for (int width : new int[]{4, 8}) {
            for (int height : new int[]{4, 8, 16}) {
                for (int top = 0; top <= 400; top += height) {
                    var cell = new Cell(width, top);
                    double[] expected = new double[width * width * height];
                    double[] actual = new double[expected.length];
                    cell.fillAllDirectly(expected, density);
                    assertTrue(density.tryFillCell(actual, cell, width));
                    assertArrayEquals(expected, actual);
                }
            }
        }
    }

    @Test void leavesCustomTerrainOnTheScalarPath() {
        var cell = new Cell(4, 90);
        var density = density(new Field(c -> c.blockY() * 3.0));
        double[] actual = new double[128];
        assertFalse(density.tryFillCell(actual, cell, 4));
        density.fillArray(actual, cell);
        for (int i = 0; i < actual.length; i++) assertEquals(density.compute(cell.forIndex(i)), actual[i]);
    }

    @Test void partialCaveCellsMatchFullNoiseWithChambersAndTunnels() {
        var y = yClampedGradient(-4064, 4062, -4064, 4062);
        var base = add(new ColumnCacheDensity(constant(105)), mul(constant(-1), y));
        var terrain = add(base, rangeChoice(y, 92, 192, constant(4), zero()));
        var parameters = new NormalNoise.NoiseParameters(-5, 1, .7, .45, .2);
        var continents = new Field(c -> c.blockX() + 16);
        var boost = new Field(c -> (c.blockY() & 3) * .1);
        var tunnels = new Field(c -> c.blockZ() - 18);
        for (int seed = 0; seed < 32; seed++) {
            var normal = NormalNoise.create(RandomSource.create(seed), parameters);
            var holder = new DensityFunction.NoiseHolder(Holder.direct(parameters), normal);
            var staged = new StagedNoiseDensity(holder, .8, .8);
            var density = new GuardedCaveDensity(terrain, continents, staged, boost, .43, 5, 90, 15, .62, -.32,
                    tunnels, Optional.of(constant(.31)));
            var reference = new GuardedCaveDensity(terrain, continents, staged.fullNoise(), boost, .43, 5, 90,
                    15, .62, -.32, tunnels, Optional.empty());
            for (int top = 7; top < 96; top += 8) {
                var cell = new Cell(4, top);
                double[] expected = new double[128], actual = new double[128];
                cell.fillAllDirectly(expected, reference);
                assertTrue(density.tryFillCell(actual, cell, 4));
                assertArrayEquals(expected, actual);
            }
        }
    }

    @Test void cubeBoundsContainEveryFullNoiseSample() {
        var random = new Random(1217);
        var bounds = new double[64];
        for (var parameters : new NormalNoise.NoiseParameters[]{
                new NormalNoise.NoiseParameters(-5, 1, .7, .45, .2),
                new NormalNoise.NoiseParameters(-6, .7, 0, -.25),
                new NormalNoise.NoiseParameters(-4, 1, .5)}) {
            var normal = NormalNoise.create(RandomSource.create(random.nextLong()), parameters);
            var holder = new DensityFunction.NoiseHolder(Holder.direct(parameters), normal);
            var staged = new StagedNoiseDensity(holder, .8, .8);
            assertTrue(staged.staged());
            int rejected = 0;
            for (int i = 0; i < 4096; i++) {
                int x = random.nextInt(-30_000_000, 30_000_000);
                int y = random.nextInt(4, 96);
                int z = random.nextInt(-30_000_000, 30_000_000);
                staged.fillCubeBounds(bounds, x, y, z);
                for (int j = 0; j < bounds.length; j++) {
                    var point = new DensityFunction.SinglePointContext(x + j / 4 % 4, y - j / 16, z + j % 4);
                    assertTrue(bounds[j] >= staged.compute(point), () -> "Underestimated noise at " + point);
                    if (bounds[j] < .62) rejected++;
                }
            }
            assertTrue(rejected > 0);
        }
    }
}
