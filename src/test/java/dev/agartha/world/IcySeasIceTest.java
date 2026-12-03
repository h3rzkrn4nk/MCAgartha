package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.junit.jupiter.api.Test;

/** The Icy Seas freeze in floes with open water between, not one sheet: vanilla's frozen
 *  temperature modifier lifts parts of the sea above freezing (0.15). */
class IcySeasIceTest {
    private static final int SIZE = 384;
    /** Biome.warmEnoughToRain: water at or above this temperature does not freeze. */
    private static final float FREEZES_BELOW = 0.15F;

    @Test void seaFreezesInFloesWithOpenWater() {
        JsonObject biome = BiomeTestData.read(BiomeTestData.BIOMES.resolve("icy_seas.json"));
        assertEquals("frozen", biome.get("temperature_modifier").getAsString());
        float base = biome.get("temperature").getAsFloat();
        assertTrue(base < FREEZES_BELOW, "the cold parts must still freeze");
        Biome.TemperatureModifier modifier = Biome.TemperatureModifier.FROZEN;

        boolean[] ice = new boolean[SIZE * SIZE];
        int frozen = 0;
        // Water surface at sea level 105 - 1, below the snow line where height cools it.
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                float t = modifier.modifyTemperature(new BlockPos(x, 104, z), base);
                if (t < FREEZES_BELOW) {
                    ice[z * SIZE + x] = true;
                    frozen++;
                }
            }
        }
        double share = frozen / (double) (SIZE * SIZE);
        assertTrue(share > 0.25 && share < 0.85, "ice covers " + share);
        // No single sheet: the largest floe is a fraction of all ice, and there are many.
        int[] regions = regions(ice);
        assertTrue(regions[0] > 10, "floes " + regions[0]);
        assertTrue(regions[1] < frozen * 0.6, "largest floe " + regions[1] + " of " + frozen);
        boolean[] open = new boolean[ice.length];
        for (int i = 0; i < ice.length; i++) open[i] = !ice[i];
        assertTrue(regions(open)[0] > 5, "open water patches");
    }

    /** {count, largest} of 4-connected true regions. */
    private static int[] regions(boolean[] cells) {
        boolean[] seen = new boolean[cells.length];
        int count = 0, largest = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < cells.length; start++) {
            if (!cells[start] || seen[start]) continue;
            count++;
            int size = 0;
            seen[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int i = queue.poll();
                size++;
                int x = i % SIZE, z = i / SIZE;
                int[] next = {x > 0 ? i - 1 : -1, x < SIZE - 1 ? i + 1 : -1, z > 0 ? i - SIZE : -1, z < SIZE - 1 ? i + SIZE : -1};
                for (int n : next) {
                    if (n >= 0 && cells[n] && !seen[n]) {
                        seen[n] = true;
                        queue.add(n);
                    }
                }
            }
            largest = Math.max(largest, size);
        }
        return new int[]{count, largest};
    }
}
