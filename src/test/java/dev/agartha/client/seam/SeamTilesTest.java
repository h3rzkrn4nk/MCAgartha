package dev.agartha.client.seam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.MawSkyViewBlock;
import dev.agartha.world.PolarMawFeature;
import java.util.BitSet;
import java.util.List;
import java.util.Random;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

class SeamTilesTest {
    @Test void runsCoverExactlyTheTilesWithMaximalQuads() {
        Random random = new Random(11);
        for (int trial = 0; trial < 2_000; trial++) {
            BitSet tiles = new BitSet(256);
            double density = random.nextDouble();
            for (int i = 0; i < 256; i++) if (random.nextDouble() < density) tiles.set(i);
            BitSet covered = new BitSet(256);
            for (int[] run : SeamTiles.runs(tiles)) {
                int x0 = run[0], z = run[1], x1 = run[2];
                assertTrue(0 <= x0 && x0 < x1 && x1 <= 16 && 0 <= z && z < 16);
                for (int x = x0; x < x1; x++) {
                    assertFalse(covered.get(z * 16 + x), "runs overlap");
                    covered.set(z * 16 + x);
                }
                assertFalse(x0 > 0 && tiles.get(z * 16 + x0 - 1), "run could extend west");
                assertFalse(x1 < 16 && tiles.get(z * 16 + x1), "run could extend east");
            }
            assertEquals(tiles, covered);
        }
        assertEquals(List.of(), SeamTiles.runs(new BitSet()));
        BitSet full = new BitSet();
        full.set(0, 256);
        assertEquals(16, SeamTiles.runs(full).size(), "a full chunk is one quad per row");
    }

    @Test void classifiesSeamBlocksBySky() {
        var agartha = List.of(AgarthaBlocks.MAW_SKY_AGARTHA_NARROW, AgarthaBlocks.MAW_SKY_AGARTHA_WIDE);
        var overworld = List.of(AgarthaBlocks.MAW_SKY_OVERWORLD_NARROW, AgarthaBlocks.MAW_SKY_OVERWORLD_WIDE);
        for (var block : agartha) {
            var state = block.get().defaultBlockState();
            assertTrue(SeamTiles.showsAgartha(state) && !SeamTiles.showsOverworld(state) && SeamTiles.isSeam(state));
        }
        for (var block : overworld) {
            var state = block.get().defaultBlockState();
            assertTrue(SeamTiles.showsOverworld(state) && !SeamTiles.showsAgartha(state) && SeamTiles.isSeam(state));
        }
        assertFalse(SeamTiles.isSeam(Blocks.STONE.defaultBlockState()));
        assertFalse(SeamTiles.isSeam(Blocks.BEDROCK.defaultBlockState()));
    }

    /** PolarMawFeature lays a seam's tiles out from the corner of its square, TILE_X/TILE_Z
     *  counting from there; every tile must lead back to the same Maw centre. */
    @Test void everyTileFindsItsMawCentre() {
        record Kind(net.neoforged.neoforge.registries.DeferredBlock<?> block, int radius) {
        }
        for (Kind kind : List.of(
                new Kind(AgarthaBlocks.MAW_SKY_AGARTHA_NARROW, PolarMawFeature.SMALL_OPENING_RADIUS),
                new Kind(AgarthaBlocks.MAW_SKY_OVERWORLD_NARROW, PolarMawFeature.SMALL_OPENING_RADIUS),
                new Kind(AgarthaBlocks.MAW_SKY_AGARTHA_WIDE, PolarMawFeature.LARGE_OPENING_RADIUS),
                new Kind(AgarthaBlocks.MAW_SKY_OVERWORLD_WIDE, PolarMawFeature.LARGE_OPENING_RADIUS))) {
            int centreX = -1_000_003, centreZ = 77;
            int r = kind.radius();
            assertTrue(2 * r <= MawSkyViewBlock.TILE_X.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElseThrow(),
                    "tile index range covers the square");
            for (int tileX = 0; tileX <= 2 * r; tileX++) {
                for (int tileZ = 0; tileZ <= 2 * r; tileZ++) {
                    var state = kind.block().get().defaultBlockState()
                            .setValue(MawSkyViewBlock.TILE_X, tileX).setValue(MawSkyViewBlock.TILE_Z, tileZ);
                    // As PolarMawFeature.buildMaw places it.
                    int x = centreX + tileX - r, z = centreZ + tileZ - r;
                    assertEquals(new SeamTiles.Shaft(centreX, centreZ, r), SeamTiles.shaft(state, x, z));
                    assertEquals(tileX == r && tileZ == r ? r : 0, PolarMawFeature.mawViewCentreRadius(state));
                }
            }
        }
    }
}
