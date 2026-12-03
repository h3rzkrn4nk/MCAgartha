package dev.agartha.client;

import dev.agartha.registry.AgarthaFlora;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.color.block.BlockTintSources;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Laced leaves of vanilla trees whose leaves are tinted keep that tint on their leaf layer,
 * so they match the plain leaves they share a canopy with; the glowing veins are a separate,
 * untinted layer (tools/generate_laced_variants.py). The colours are vanilla's BlockColors.
 */
public final class LacedLeafTints {
    /** Bases whose leaves take the biome's foliage colour. */
    static final Set<String> FOLIAGE = Set.of("oak", "jungle", "acacia", "dark_oak", "mangrove");
    /** Bases whose leaves have a fixed colour (BlockColors: spruce, birch). */
    static final Map<String, Integer> CONSTANT = Map.of("spruce", -10380959, "birch", -8345771);

    private LacedLeafTints() {
    }

    public static void register(RegisterColorHandlersEvent.BlockTintSources event) {
        for (String[] variant : AgarthaFlora.LACED_VARIANTS) {
            String base = variant[1];
            var leaves = AgarthaFlora.block(variant[0] + "_laced_" + base + "_leaves");
            if (FOLIAGE.contains(base)) {
                event.register(List.of(BlockTintSources.foliage()), leaves);
            } else if (CONSTANT.containsKey(base)) {
                event.register(List.of(BlockTintSources.constant(CONSTANT.get(base))), leaves);
            }
        }
    }
}
