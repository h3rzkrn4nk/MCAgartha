package dev.agartha.world;

import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/**
 * Laced forms of the trees that had none: the supplemental families and the vanilla trees
 * that grow in Agartha (tools/generate_laced_variants.py, laced_variants.json). Like the
 * original laced trees, 2 in 5 natural trees become laced. The colour follows the biome
 * where it leans one way (LacedTreeFeature's violet and amber biomes), else either.
 */
public final class LacedVariants {
    /** Supplemental families with Violet and Amber laced forms. */
    public static final Set<String> FAMILIES = Set.of("frostpine", "bonewood", "crimsonmaple", "moonbirch", "brinewood",
            "sinterwood", "cloudcedar", "galewood", "cinderthorn");
    /** Vanilla tree shapes (configured features) and the species whose laced blocks they use. */
    public static final Map<String, String> VANILLA_SHAPES = Map.ofEntries(
            Map.entry("oak", "oak"), Map.entry("fancy_oak", "oak"), Map.entry("birch", "birch"),
            Map.entry("spruce", "spruce"), Map.entry("pine", "spruce"), Map.entry("mega_spruce", "spruce"),
            Map.entry("jungle_tree", "jungle"), Map.entry("mega_jungle_tree", "jungle"), Map.entry("jungle_bush", "jungle"),
            Map.entry("acacia", "acacia"), Map.entry("dark_oak", "dark_oak"), Map.entry("mangrove", "mangrove"),
            Map.entry("tall_mangrove", "mangrove"), Map.entry("cherry", "cherry"), Map.entry("pale_oak", "pale_oak"));

    private LacedVariants() {
    }

    /** "vael", "amber", or null for an unlaced tree. */
    static String colour(String biome, RandomSource random) {
        if (random.nextInt(5) >= LacedTreeFeature.LACED_IN_FIVE) return null;
        boolean violet = LacedTreeFeature.VIOLET_BIOMES.contains(biome);
        boolean amber = LacedTreeFeature.AMBER_BIOMES.contains(biome);
        if (violet != amber) return violet ? "vael" : "amber";
        return random.nextBoolean() ? "vael" : "amber";
    }

    /** The configured tree a supplemental family's natural tree becomes: its laced form or the
     *  given one. */
    static ResourceKey<ConfiguredFeature<?, ?>> habitatTree(String family, String biome, RandomSource random,
            ResourceKey<ConfiguredFeature<?, ?>> plain) {
        if (!FAMILIES.contains(family)) return plain;
        String colour = colour(biome, random);
        return colour == null ? plain : key(colour + "_laced_" + family + "_tree");
    }

    /** The configured tree a vanilla background tree becomes: its laced form or itself. */
    static ResourceKey<ConfiguredFeature<?, ?>> vanillaTree(ResourceKey<ConfiguredFeature<?, ?>> selected, String biome,
            RandomSource random) {
        Identifier id = selected.identifier();
        if (!id.getNamespace().equals("minecraft") || !VANILLA_SHAPES.containsKey(id.getPath())) return selected;
        String colour = colour(biome, random);
        return colour == null ? selected : key(colour + "_laced_" + id.getPath());
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> key(String path) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath("agartha", path));
    }
}
