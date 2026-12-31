package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SharedLightMapTest {
    private static long key(int x, int y, int z) {
        return ((long) x & 0x3FFFFF) << 42 | ((long) z & 0x3FFFFF) << 20 | (long) y & 0xFFFFF;
    }

    private static long any(Random random) {
        return key(random.nextInt(40) - 20, random.nextInt(50) - 1, random.nextInt(40) - 20);
    }

    /** Random writes and copies, in step with the plain map: neither side of a copy ever sees what the other writes. */
    @Test
    void copiesAreIndependent() {
        var random = new Random(1);
        List<Long2ObjectOpenHashMap<Integer>> plain = new ArrayList<>(List.of(new Long2ObjectOpenHashMap<>()));
        List<Long2ObjectOpenHashMap<Integer>> shared = new ArrayList<>(List.of(new SharedLightMap<>()));
        for (int step = 0; step < 200_000; step++) {
            int i = random.nextInt(plain.size());
            long key = any(random);
            Integer value = step;
            if (random.nextInt(3) > 0) assertEquals(plain.get(i).put(key, value), shared.get(i).put(key, value));
            else assertEquals(plain.get(i).remove(key), shared.get(i).remove(key));
            if (step % 5_000 == 0 && plain.size() < 12) {
                plain.add(plain.get(i).clone());
                shared.add(shared.get(i).clone());
            }
            int j = random.nextInt(plain.size());
            long other = any(random);
            assertEquals(plain.get(j).get(other), shared.get(j).get(other));
            assertEquals(plain.get(j).containsKey(other), shared.get(j).containsKey(other));
            assertEquals(plain.get(j).size(), shared.get(j).size());
        }
        for (int i = 0; i < plain.size(); i++) {
            assertEquals(plain.get(i), new Long2ObjectOpenHashMap<>(shared.get(i)));
            assertEquals(plain.get(i), new Long2ObjectOpenHashMap<>(new SharedLightMap<>(plain.get(i))));
        }
    }
}
