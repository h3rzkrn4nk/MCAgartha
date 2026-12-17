package dev.agartha.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.agartha.world.ColumnCacheDensity;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.junit.jupiter.api.Test;

class C2meTerrainOpenClTest {
    private static final ChunkPos ORIGIN = new ChunkPos(-3, 5);

    private static final class Field implements DensityFunction.SimpleFunction {
        int calls;

        @Override public double compute(FunctionContext context) {
            calls++;
            return value(context.blockX(), context.blockZ());
        }
        @Override public double minValue() { return -Double.MAX_VALUE; }
        @Override public double maxValue() { return Double.MAX_VALUE; }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { throw new UnsupportedOperationException(); }
    }

    private static double value(int x, int z) {
        return x * 1000.0 + z + .25;
    }

    @Test void aquiferHasItsOwnBorderAndSharedInputsAreEvaluatedOnce() {
        var input = new Field();
        var shared = new ColumnCacheDensity(input);
        var terrain = new ColumnCacheDensity(shared);
        var data = C2meTerrainOpenCl.sampleColumns(new DensityFunction[]{shared, terrain}, 1, ORIGIN, 4, 1);
        assertBuffer(data[0], 16, 97, 1);
        assertBuffer(data[1], 0, 65, 1);
        assertEquals(97 * 97, input.calls);
    }

    @Test void flatCacheAndTerrainIncludeTheFarEdge() {
        for (int stride : new int[]{1, 4}) {
            var field = new Field();
            var data = C2meTerrainOpenCl.sampleColumns(new DensityFunction[]{field}, 0, ORIGIN, 2, stride);
            int width = 32 / stride + 1;
            assertBuffer(data[0], 0, width, stride);
            assertEquals(width * width, field.calls);
        }
    }

    private static void assertBuffer(ByteBuffer data, int border, int width, int stride) {
        var buffer = ByteBuffer.wrap(data.array()).order(ByteOrder.nativeOrder());
        int x0 = ORIGIN.getMinBlockX() - border;
        int z0 = ORIGIN.getMinBlockZ() - border;
        assertEquals(x0, buffer.getInt());
        assertEquals(z0, buffer.getInt());
        assertEquals(stride, buffer.getInt());
        assertEquals(width, buffer.getInt());
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                assertEquals(value(x0 + x * stride, z0 + z * stride), buffer.getDouble());
            }
        }
        assertFalse(buffer.hasRemaining());
    }
}
