package dev.agartha.world;

import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/**
 * Laced forms of the trees that had none: the supplemental families and the vanilla trees
 * that grow in Agartha (tools/generate_laced_variants.py, laced_variants.json). Like the
 * original laced trees, natural trees are laced at a chance that falls with distance from the
 * nearest leyline ({@link LeylineGrowth#lacedChance}); 2 in 5 when no chance is given. The colour follows the biome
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
        return colour(biome, random, LacedTreeFeature.LACED_CHANCE);
    }

    /** As {@link #colour(String, RandomSource)}, laced at {@code chance} (1 on a leyline). */
    static String colour(String biome, RandomSource random, double chance) {
        if (chance < 1 && random.nextDouble() >= chance) return null;
        boolean violet = LacedTreeFeature.VIOLET_BIOMES.contains(biome);
        boolean amber = LacedTreeFeature.AMBER_BIOMES.contains(biome);
        if (violet != amber) return violet ? "vael" : "amber";
        return random.nextBoolean() ? "vael" : "amber";
    }

    /** The configured tree a supplemental family's natural tree becomes: its laced form or the
     *  given one. */
    static ResourceKey<ConfiguredFeature<?, ?>> habitatTree(String family, String biome, RandomSource random,
            ResourceKey<ConfiguredFeature<?, ?>> plain) {
        return habitatTree(family, biome, random, plain, LacedTreeFeature.LACED_CHANCE);
    }

    static ResourceKey<ConfiguredFeature<?, ?>> habitatTree(String family, String biome, RandomSource random,
            ResourceKey<ConfiguredFeature<?, ?>> plain, double chance) {
        if (!FAMILIES.contains(family)) return plain;
        String colour = colour(biome, random, chance);
        return colour == null ? plain : key(colour + "_laced_" + family + "_tree");
    }

    /** The configured tree a vanilla background tree becomes: its laced form or itself. */
    static ResourceKey<ConfiguredFeature<?, ?>> vanillaTree(ResourceKey<ConfiguredFeature<?, ?>> selected, String biome,
            RandomSource random) {
        return vanillaTree(selected, biome, random, false, LacedTreeFeature.LACED_CHANCE);
    }

    /** Small vanilla shapes and the larger shape they grow into near a leyline. */
    private static final Map<String, String> LEYLINE_SHAPES = Map.of("oak", "fancy_oak",
            "jungle_tree", "mega_jungle_tree", "mangrove", "tall_mangrove", "pine", "mega_spruce");

    static ResourceKey<ConfiguredFeature<?, ?>> vanillaTree(ResourceKey<ConfiguredFeature<?, ?>> selected, String biome,
            RandomSource random, boolean big, double chance) {
        ResourceLocation id = selected.location();
        if (!id.getNamespace().equals("minecraft") || !VANILLA_SHAPES.containsKey(id.getPath())) return selected;
        // A big tree takes the larger shape, laced or not (the vanilla big shapes exist too).
        String path = big ? LEYLINE_SHAPES.getOrDefault(id.getPath(), id.getPath()) : id.getPath();
        String colour = colour(biome, random, chance);
        if (colour != null) return key(colour + "_laced_" + path);
        return path.equals(id.getPath()) ? selected
                : ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.withDefaultNamespace(path));
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> key(String path) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath("agartha", path));
    }
}
