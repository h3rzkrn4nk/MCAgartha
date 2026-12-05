package dev.agartha.world;

import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Choose one mutually exclusive family before vanilla tree placement. Biome
 * eligibility comes from the placed-feature matrix; marker checks stay in the
 * originating chunk. No neighbor FEATURES-stage biome queries.
 */
public final class LacedTreeFeature extends Feature<NoneFeatureConfiguration> {
    /** Share of trees that become a laced variant wherever one is allowed, when no
     *  leyline-distance chance is given ({@link LeylineGrowth#lacedChance} in worldgen). */
    static final double LACED_CHANCE = 0.4;
    static final Set<String> VIOLET_BIOMES = Set.of("mistwood","mystic_grove","dreaming_expanse","ominous_woods");
    static final Set<String> AMBER_BIOMES = Set.of("mistwood","lush_forest","woodland_edge","ominous_woods");
    private static final Set<String> SPIRITWOOD_GROVE_BIOMES = Set.of("lush_forest","woodland_edge","mystic_grove");
    private static final Set<String> VIOLET = Set.of("spiritwood","great_tree","pale","dreambloom","duskwood");
    private static final Set<String> AMBER = Set.of("spiritwood","great_tree","pale","duskwood","dreambloom");
    private static final TagKey<Block> MARKERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("agartha","leyline_markers"));
    private final String family;
    public LacedTreeFeature(String family) { super(NoneFeatureConfiguration.CODEC); this.family=family; }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level=context.level(); var origin=context.origin();
        // Grass and fern patches run earlier in the vegetation step; like vanilla trees,
        // a replaceable plant at the origin does not block the tree (the trunk replaces it).
        var at=level.getBlockState(origin);
        if (!level.getFluidState(origin.below()).isEmpty() || !at.getFluidState().isEmpty()
                || !(at.isAir() || at.canBeReplaced())) return false;
        String biome=level.getBiome(origin).unwrapKey().orElseThrow().location().getPath();
        // Laced and larger more often the nearer a leyline; on and near one, always.
        boolean leyline=LeylineGrowth.near(level, origin);
        String selected=select(family, biome, context.random(), () -> nearMarker(level, origin), leyline,
                LeylineGrowth.lacedChance(level, origin));
        boolean big=LeylineGrowth.big(level, origin, context.random());
        var key=ResourceKey.create(Registries.CONFIGURED_FEATURE,
                ResourceLocation.fromNamespaceAndPath("agartha",selected+"_tree"));
        if (big) key=LeylineGrowth.large(level, key);
        return level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(key).value()
                .place(level,context.chunkGenerator(),context.random(),origin);
    }

    /** The configured tree a {@code family} tree becomes in {@code biome}: a laced variant 2
     *  times in 5 where one is allowed (Vael in violet biomes or near a leyline marker, Amber in
     *  amber biomes or for great trees near a marker; an even split where both are), else the
     *  plain or grove tree. The roll comes first, so the marker scan only runs for the 40% of
     *  trees that could become laced and only when the biome alone does not decide it. */
    static String select(String family, String biome, RandomSource random, BooleanSupplier marker) {
        return select(family, biome, random, marker, false, LACED_CHANCE);
    }

    /** As above, laced at {@code chance} instead of 2 in 5; on or near a leyline a family with
     *  a laced form is always laced, in the biome's colour where it leans one way, else either
     *  colour the family has. */
    static String select(String family, String biome, RandomSource random, BooleanSupplier marker, boolean leyline,
            double chance) {
        boolean canVael = VIOLET.contains(family), canAmber = AMBER.contains(family);
        if (leyline && (canVael || canAmber)) {
            boolean violetBiome = VIOLET_BIOMES.contains(biome), amberBiome = AMBER_BIOMES.contains(biome);
            boolean vael = canVael && canAmber
                    ? (violetBiome != amberBiome ? violetBiome : random.nextBoolean())
                    : canVael;
            return (vael ? "vael_laced_" : "amber_laced_") + family;
        }
        boolean laced = (VIOLET.contains(family) || AMBER.contains(family)) && random.nextDouble() < chance;
        if (laced) {
            boolean vael = VIOLET.contains(family) && VIOLET_BIOMES.contains(biome);
            // Dreambloom grows only in violet country; its amber form shares Mystic Grove.
            boolean amber = AMBER.contains(family) && (AMBER_BIOMES.contains(biome)
                    || family.equals("dreambloom") && biome.equals("mystic_grove"));
            boolean needsMarker = (VIOLET.contains(family) && !vael) || (family.equals("great_tree") && !amber);
            if (needsMarker && marker.getAsBoolean()) {
                vael = VIOLET.contains(family);
                amber |= family.equals("great_tree");
            }
            if (vael && amber) return (random.nextBoolean() ? "vael_laced_" : "amber_laced_") + family;
            if (vael) return "vael_laced_" + family;
            if (amber) return "amber_laced_" + family;
        }
        if (family.equals("spiritwood") && SPIRITWOOD_GROVE_BIOMES.contains(biome)) return "spiritwood_grove";
        if (family.equals("dreambloom") && biome.equals("mystic_grove")) return "dreambloom_grove";
        return family;
    }

    /** On a leyline, or a leyline marker within 4 blocks in the origin's own chunk (no neighbour reads). */
    private static boolean nearMarker(WorldGenLevel level, BlockPos origin) {
        if (Leylines.forSeed(level.getSeed()).strength(origin.getX() + 0.5, origin.getZ() + 0.5) > 0.4) return true;
        int bx=origin.getX() & ~15, bz=origin.getZ() & ~15;
        for (int dx=-4; dx<=4; dx++) for (int dz=-4; dz<=4; dz++) {
            int x=origin.getX()+dx,z=origin.getZ()+dz;
            if (x<bx || x>=bx+16 || z<bz || z>=bz+16) continue;
            for (int y=origin.getY()-2;y<=origin.getY();y++)
                if (level.getBlockState(new BlockPos(x,y,z)).is(MARKERS)) return true;
        }
        return false;
    }
}
