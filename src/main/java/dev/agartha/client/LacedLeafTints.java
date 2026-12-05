package dev.agartha.client;

import dev.agartha.registry.AgarthaFlora;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.FoliageColor;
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

    public static void register(RegisterColorHandlersEvent.Block event) {
        for (String[] variant : AgarthaFlora.LACED_VARIANTS) {
            String base = variant[1];
            var leaves = AgarthaFlora.block(variant[0] + "_laced_" + base + "_leaves");
            if (FOLIAGE.contains(base)) {
                event.register((state, level, pos, tint) -> level != null && pos != null
                        ? BiomeColors.getAverageFoliageColor(level, pos) : FoliageColor.getDefaultColor(), leaves);
            } else if (CONSTANT.containsKey(base)) {
                int color = CONSTANT.get(base);
                event.register((state, level, pos, tint) -> color, leaves);
            }
        }
    }

    /** Leaf items carry the same tint in the inventory: the default foliage colour or the fixed one. */
    public static void registerItems(RegisterColorHandlersEvent.Item event) {
        for (String[] variant : AgarthaFlora.LACED_VARIANTS) {
            String base = variant[1];
            var leaves = AgarthaFlora.block(variant[0] + "_laced_" + base + "_leaves");
            if (FOLIAGE.contains(base)) {
                event.register((stack, tint) -> tint == 0 ? FoliageColor.getDefaultColor() : -1, leaves);
            } else if (CONSTANT.containsKey(base)) {
                int color = CONSTANT.get(base);
                event.register((stack, tint) -> tint == 0 ? color : -1, leaves);
            }
        }
    }
}
