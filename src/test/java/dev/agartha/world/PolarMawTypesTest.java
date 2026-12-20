package dev.agartha.world;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolarMawTypesTest {
    @Test
    void generatedMawsAreSmallLargeAndGape() {
        var generated = PolarMawFeature.MawType.generatedTypes();
        assertEquals(List.of(PolarMawFeature.MawType.GAPE, PolarMawFeature.MawType.CURRENT,
                PolarMawFeature.MawType.LARGE), generated);
        assertFalse(generated.contains(PolarMawFeature.MawType.TWISTED));
        assertFalse(generated.contains(PolarMawFeature.MawType.INVERSE_LARGE));
        assertEquals(null, PolarMawFeature.MawType.fromCommandName("polar_maw_twisted"));
        assertEquals(null, PolarMawFeature.MawType.fromCommandName("polar_maw_inverse_large"));
        assertEquals(PolarMawFeature.MawType.CURRENT, PolarMawFeature.MawType.fromCommandName("polar_maw_small"));
    }

    @Test
    void shaftsKeepTheSameWidthAtEveryHeightAndInBothDimensions() {
        for (var type : PolarMawFeature.MawType.generatedTypes()) {
            int radius = PolarMawFeature.openingRadius(type, -64, -64, 120, false);
            for (int y : new int[]{-32, 0, 60, 120}) {
                assertEquals(radius, PolarMawFeature.openingRadius(type, y, -64, 120, false));
                assertEquals(radius, PolarMawFeature.openingRadius(type, y, -64, 120, true));
            }
        }
    }

    @Test
    void returnPlatformCoversCircularAndGapeShaftFloors() {
        List<BlockPos> small = PolarMawFeature.returnPlatformPositions(PolarMawFeature.MawType.CURRENT, 0, 0, 0);
        assertEquals(25, small.size());

        List<BlockPos> large = PolarMawFeature.returnPlatformPositions(PolarMawFeature.MawType.LARGE, 0, 0, 0);
        assertEquals(19 * 19, large.size());
        assertEquals(9, large.stream().mapToInt(pos -> Math.max(Math.abs(pos.getX()), Math.abs(pos.getZ()))).max().orElseThrow());

        List<BlockPos> gape = PolarMawFeature.returnPlatformPositions(PolarMawFeature.MawType.GAPE, 16, 0, 0);
        assertEquals(16 * 3, gape.size());
        assertTrue(gape.stream().allMatch(pos -> Math.abs(pos.getZ()) <= 1));
        assertEquals(8, gape.stream().mapToInt(BlockPos::getX).min().orElseThrow());
        assertEquals(23, gape.stream().mapToInt(BlockPos::getX).max().orElseThrow());
    }

    @Test
    void restingLedgeWidthsVaryFromOneToThreeBlocks() {
        var widths = new java.util.HashSet<Integer>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    widths.add(PolarMawFeature.restingLedgeWidth(x, z, 32, direction));
                }
            }
        }
        assertEquals(Set.of(1, 2, 3), widths);
    }
}
