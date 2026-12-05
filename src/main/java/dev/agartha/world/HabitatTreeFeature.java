package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;

/** Natural-only habitat guards; saplings reference the unrestricted configured shape. */
public final class HabitatTreeFeature extends Feature<HabitatTreeFeature.Config> {
    public record Config(String family, ResourceKey<ConfiguredFeature<?,?>> feature) implements FeatureConfiguration {
        public static final Codec<Config> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.STRING.fieldOf("family").forGetter(Config::family),
            ResourceKey.codec(Registries.CONFIGURED_FEATURE).fieldOf("feature").forGetter(Config::feature)
        ).apply(i,Config::new));
    }
    public HabitatTreeFeature(){super(Config.CODEC);}
    @Override public boolean place(FeaturePlaceContext<Config> c){
        String name="tree/"+c.config().family();
        boolean result=WorldgenProfiler.isEnabled()?WorldgenProfiler.measure(name,()->placeTree(c)):placeTree(c);
        dev.agartha.validation.FeatureEvidence.record(name,result);return result;
    }
    private boolean placeTree(FeaturePlaceContext<Config> c){
        var level=c.level(); var p=c.origin(); String family=c.config().family();
        if(java.util.Set.of("azurecap","dreamcap","hollowwood").contains(family) && p.getY()>90)return false;
        if(!level.getFluidState(p.below()).isEmpty() || !level.isEmptyBlock(p))return false;
        if(!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP))return false;
        String biome=level.getBiome(p).unwrapKey().map(k->k.location().getPath()).orElse("");
        if(family.equals("cinderthorn") && biome.equals("ember_basin") && p.getY()<125)return false;
        if(family.equals("glassroot") && biome.equals("volcano") && p.getY()>155)return false;
        // Windward edge population is limited to climate transitions to Woodland Edge.
        if(family.equals("goldenash") && biome.equals("windward_steppe")){
            boolean edge=false;
            for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL) if(level.getBiome(p.relative(d,8)).is(ResourceLocation.fromNamespaceAndPath("agartha","woodland_edge")))edge=true;
            if(!edge)return false;
        }
        if(family.equals("cragpine") || family.equals("brinewood") || family.equals("sinterwood")){
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                int y=level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,p.getX()+x,p.getZ()+z);
                if(y<=105 || Math.abs(y-p.getY())>2)return false;
                if(family.equals("sinterwood") && !level.getFluidState(new net.minecraft.core.BlockPos(p.getX()+x,y,p.getZ()+z)).isEmpty())return false;
            }
        }
        var key=c.config().feature();
        if(family.equals("frostpine") && java.util.Set.of("snowy_beach","snowy_cliffs","frostspire_ranges","auroral_den","snowy_taiga","grove").contains(biome))
            key=ResourceKey.create(Registries.CONFIGURED_FEATURE,ResourceLocation.fromNamespaceAndPath("agartha","frostpine_snowy_tree"));
        // Natural trees of the laced families become Violet or Amber laced, and grow in their
        // larger shape, more often the nearer a leyline; on and near one, always.
        key=LacedVariants.habitatTree(family,biome,c.random(),key,LeylineGrowth.lacedChance(level,p));
        if(LeylineGrowth.big(level,p,c.random()))key=LeylineGrowth.large(level,key);
        return level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(key).value().place(level,c.chunkGenerator(),c.random(),p);
    }
}
