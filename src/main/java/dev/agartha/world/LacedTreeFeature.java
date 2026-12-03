package dev.agartha.world;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Choose one mutually exclusive family before vanilla tree placement. Biome
 * eligibility comes from the placed-feature matrix; marker checks stay in the
 * originating chunk. No neighbor FEATURES-stage biome queries.
 */
public final class LacedTreeFeature extends Feature<NoneFeatureConfiguration> {
    private static final Set<String> VIOLET = Set.of("spiritwood","great_tree","pale","dreambloom","duskwood");
    private static final Set<String> AMBER = Set.of("spiritwood","great_tree","pale","duskwood");
    private static final TagKey<Block> MARKERS = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("agartha","leyline_markers"));
    private final String family;
    public LacedTreeFeature(String family) { super(NoneFeatureConfiguration.CODEC); this.family=family; }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level=context.level(); var origin=context.origin();
        // Grass and fern patches run earlier in the vegetation step; like vanilla trees,
        // a replaceable plant at the origin does not block the tree (the trunk replaces it).
        var at=level.getBlockState(origin);
        if (!level.getFluidState(origin.below()).isEmpty() || !at.getFluidState().isEmpty()
                || !(at.isAir() || at.canBeReplaced())) return false;
        String biome=level.getBiome(origin).unwrapKey().orElseThrow().identifier().getPath();
        boolean marker=false;
        int bx=origin.getX() & ~15, bz=origin.getZ() & ~15;
        for (int dx=-4; dx<=4 && !marker; dx++) for (int dz=-4; dz<=4 && !marker; dz++) {
            int x=origin.getX()+dx,z=origin.getZ()+dz;
            if (x<bx || x>=bx+16 || z<bz || z>=bz+16) continue;
            for (int y=origin.getY()-2;y<=origin.getY();y++)
                if (level.getBlockState(new BlockPos(x,y,z)).is(MARKERS)) { marker=true; break; }
        }
        boolean violetBiome=Set.of("mistwood","mystic_grove","dreaming_expanse","ominous_woods").contains(biome);
        boolean amberBiome=Set.of("mistwood","lush_forest","woodland_edge","ominous_woods").contains(biome)
                || (family.equals("great_tree") && marker);
        String selected=family;
        int roll=context.random().nextInt(marker ? 10 : 50);
        if (VIOLET.contains(family) && (marker || violetBiome) && roll==0) selected="vael_laced_"+family;
        else if (AMBER.contains(family) && amberBiome && roll==1) selected="amber_laced_"+family;
        else if (family.equals("spiritwood") && Set.of("lush_forest","woodland_edge","mystic_grove").contains(biome)) selected="spiritwood_grove";
        else if (family.equals("dreambloom") && biome.equals("mystic_grove")) selected="dreambloom_grove";
        var key=ResourceKey.create(Registries.CONFIGURED_FEATURE,
                Identifier.fromNamespaceAndPath("agartha",selected+"_tree"));
        return level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(key).value()
                .place(level,context.chunkGenerator(),context.random(),origin);
    }
}
