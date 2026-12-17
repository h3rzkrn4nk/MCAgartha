package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.IdMapper;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainer.Strategy;
import org.junit.jupiter.api.Test;

class UniformPaletteTest {
    @Test void blockAndBiomeSectionsStillPackAfterEdits() {
        var ids = new IdMapper<String>();
        ids.add("first");
        ids.add("second");
        for (Strategy strategy : List.of(Strategy.SECTION_STATES, Strategy.SECTION_BIOMES)) {
            var container = new PalettedContainer<>(ids, "first", strategy);
            var uniform = container.pack(ids, strategy);
            assertEquals(List.of("first"), uniform.paletteEntries());
            assertTrue(uniform.storage().isEmpty());

            container.set(1, 0, 0, "second");
            var mixed = container.pack(ids, strategy);
            assertEquals(List.of("first", "second"), mixed.paletteEntries());
            int bits = strategy == Strategy.SECTION_STATES ? 4 : 1;
            assertEquals(1L << bits, mixed.storage().orElseThrow().findFirst().orElseThrow());

            // The palette still knows about the second value, but no indices use it.
            container.set(1, 0, 0, "first");
            var compacted = container.pack(ids, strategy);
            assertEquals(uniform.paletteEntries(), compacted.paletteEntries());
            assertTrue(compacted.storage().isEmpty());
        }
    }
}
