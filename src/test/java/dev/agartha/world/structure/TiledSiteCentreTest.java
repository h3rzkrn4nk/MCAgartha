package dev.agartha.world.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.HolderSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.junit.jupiter.api.Test;

class TiledSiteCentreTest {
    @Test void matchesSeededPlacementAfterRegionCollisionsAndSeedChanges() {
        var settings = new Structure.StructureSettings(HolderSet.direct());
        var tiles = ResourceLocation.parse("agartha:test");
        var site = new TiledSiteStructure(settings, tiles, 64, 32, 64, 97, 13, 427,
                0, 0, true, 0, 8, 0, Integer.MIN_VALUE);
        for (long seed : new long[]{12345, -1, 12345}) {
            for (int x : new int[]{-3, -3, -1, -3, 0, 2, -3}) {
                for (int z : new int[]{-2, -1, -2, 0, -2}) {
                    var random = new WorldgenRandom(new LegacyRandomSource(0L));
                    random.setLargeFeatureWithSalt(seed, x, z, 427);
                    var expected = new ChunkPos(x * 97 + random.nextInt(84), z * 97 + random.nextInt(84));
                    assertEquals(expected, site.centre(seed, x, z));
                }
            }
        }
    }
}
