package dev.agartha.entity.wildlife;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;

/**
 * One colouring of a small animal and the biomes where it is worn. The first of a kind is also its texture's plain name; the
 * others are {@code <kind>_<name>}. Painted by {@code dev/generators/generate_small_wildlife.py}.
 */
public record Plumage(String name, Set<String> biomes) {
    private static final Map<WildlifeKind, List<Plumage>> ALL = new EnumMap<>(WildlifeKind.class);

    static {
        ALL.put(WildlifeKind.DAWN_FINCH, List.of(
                at("dawn", "forest", "birch_forest", "woodland_edge", "lush_forest"),
                at("gold", "plains", "windward_steppe", "savanna"),
                at("azure", "alpine_meadows", "cloudbreak_highlands", "windswept_hills"),
                at("snow", "taiga", "snowy_taiga", "grove", "frost_heath"),
                at("ember", "sunscorch_scrub", "canyon", "wooded_badlands"),
                at("dream", "mystic_grove", "dreaming_expanse")));
        ALL.put(WildlifeKind.SUNMOTE_HUMMINGBIRD, List.of(
                at("ruby", "tropics"), at("emerald", "verdant_canopy", "sparse_jungle"),
                at("amethyst", "mystic_grove", "dreaming_expanse"), at("sun", "tropics_cliffs", "hot_springs")));
        ALL.put(WildlifeKind.FRUIT_TOUCAN, List.of(
                at("toco", "verdant_canopy"), at("rainbow", "tropics"), at("aracari", "sparse_jungle")));
        ALL.put(WildlifeKind.REEF_GULL, List.of(
                at("silver", "stony_shore", "cliffs", "razor_cliffs"), at("lagoon", "tropics_beach", "tropics_cliffs", "reefstrand", "sunlit_shallows"),
                at("soot", "volcanic_beach"), at("ice", "snowy_beach", "snowy_cliffs")));
        ALL.put(WildlifeKind.MIRE_HERON, List.of(
                at("slate", "sadistic_swamp", "sadistic_swamp_hills"), at("rose", "mangrove_swamp", "sunlit_shallows", "reefstrand"),
                at("white", "lush_forest", "hot_springs")));
        ALL.put(WildlifeKind.PALE_OWL, List.of(
                at("tawny", "forest", "birch_forest", "woodland_edge", "taiga", "old_growth_spruce_taiga"),
                at("snow", "snowy_taiga", "frost_heath", "grove", "auroral_den"), at("dusk", "ominous_woods")));
        ALL.put(WildlifeKind.CINDER_CROW, List.of(
                at("ember", "ember_basin", "volcanic_cliffs", "volcanic_beach", "volcano"),
                at("ash", "canyon", "wooded_badlands", "ominous_woods", "sadistic_swamp")));
        ALL.put(WildlifeKind.FROST_PENGUIN, List.of(
                at("crested", "snowy_beach", "snowy_cliffs", "frostspire_ranges"), at("aurora", "auroral_den"), at("little", "frost_heath", "icy_seas")));
        ALL.put(WildlifeKind.GLIMMERWING, List.of(
                at("monarch", "plains", "windward_steppe", "savanna", "sunscorch_scrub"), at("morpho", "verdant_canopy", "tropics", "sparse_jungle"),
                at("meadow", "alpine_meadows", "birch_forest", "cloudbreak_highlands"), at("rose", "lush_forest", "forest"),
                at("dream", "dreaming_expanse", "mystic_grove", "crystal_highlands"), at("moon", "woodland_edge", "hot_springs"), at("ember", "ember_basin")));
        ALL.put(WildlifeKind.COCONUT_CRAB, List.of(
                at("indigo", "tropics", "tropics_beach", "tropics_cliffs"), at("coral", "reefstrand", "sunlit_shallows"), at("ashen", "volcanic_beach")));
    }

    private static Plumage at(String name, String... biomes) {
        return new Plumage(name, Set.of(biomes));
    }

    /** Every plumage of a kind; empty for the larger wildlife. */
    public static List<Plumage> of(WildlifeKind kind) {
        return ALL.getOrDefault(kind, List.of());
    }

    /** The texture's name below {@code textures/entity/wildlife}, without its ending. */
    public static String texture(WildlifeKind kind, int index) {
        return index <= 0 ? kind.id() : kind.id() + "_" + of(kind).get(index).name();
    }

    /** The plumage worn in this biome; any of them away from home. */
    static int pick(WildlifeKind kind, Holder<Biome> biome, RandomSource random) {
        List<Plumage> all = of(kind);
        String here = biome.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        for (int i = 0; i < all.size(); i++) if (all.get(i).biomes.contains(here)) return i;
        return random.nextInt(all.size());
    }
}
