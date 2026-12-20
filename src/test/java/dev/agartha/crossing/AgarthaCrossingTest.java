package dev.agartha.crossing;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgarthaCrossingTest {
    @Test
    void returnPlatformChecksRecognizeGlassAndLegacyPads() {
        var glass = AgarthaBlocks.MAW_RETURN_GLASS.get().defaultBlockState();
        var legacyPad = AgarthaBlocks.SEAM_RING_RIM.get().defaultBlockState()
                .setValue(AgarthaBlocks.SEAM_RING_RIM_IS_PAD, true);
        var legacyWall = AgarthaBlocks.SEAM_RING_RIM.get().defaultBlockState();

        assertTrue(AgarthaCrossing.isReturnPlatform(glass));
        assertTrue(AgarthaCrossing.isReturnPlatform(legacyPad));
        assertFalse(AgarthaCrossing.isReturnPlatform(legacyWall));
        assertFalse(AgarthaCrossing.isReturnPlatform(Blocks.GLASS.defaultBlockState()));
    }
}
