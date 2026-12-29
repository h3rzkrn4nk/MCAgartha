package dev.agartha.world;

import java.util.ArrayList;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** An irregular obsidian sheet embedded in volcanic host rock: ~40-200 surface blocks for
 *  obsidian (its centre two deep), a 7-28-block accent for crying obsidian. The sheet follows
 *  the surface and may reach up to 8 blocks into neighbouring chunks (inside the decoration
 *  region); every column is preflighted before any write.
 */
public final class VolcanicObsidianOutcropFeature extends Feature<NoneFeatureConfiguration> {
    private static final Set<String> BIOMES=Set.of("canyon","ember_basin","volcanic_beach","volcanic_cliffs","volcano");
    private final boolean crying;
    public VolcanicObsidianOutcropFeature(boolean crying){super(NoneFeatureConfiguration.CODEC);this.crying=crying;}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c){
        var level=c.level();var random=c.random();var o=c.origin();var positions=new ArrayList<BlockPos>();
        double radius=crying?1.5+random.nextDouble()*1.5:3.5+random.nextDouble()*4.5;
        int reach=(int)Math.ceil(radius);
        int cx=o.getX(), cz=o.getZ();
        int centerY=level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,cx,cz)-1;
        int attempted=0, columns=0;
        var clearAbove=new ArrayList<BlockPos>();
        // Stretch the blob along a random axis so patches are not all round.
        double angle=random.nextDouble()*Math.PI, stretch=1+random.nextDouble()*.8;
        double ca=Math.cos(angle), sa=Math.sin(angle);
        for(int dx=-reach;dx<=reach;dx++)for(int dz=-reach;dz<=reach;dz++){
            double u=(dx*ca+dz*sa)/stretch, v=-dx*sa+dz*ca;
            // Lobed outline: a few angular harmonics plus per-block jitter.
            double a=Math.atan2(v,u);
            double d=Math.sqrt(u*u+v*v)*(1+.18*Math.sin(3*a+angle*7)+.1*Math.sin(5*a+angle*3))+random.nextDouble()*.6-.3;
            if(d>radius)continue;
            attempted++;
            int x=cx+dx,z=cz+dz;
            // Solid ground, ignoring ash flowers and grass tufts; unsuitable columns are skipped.
            var p=new BlockPos(x,level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z)-1,z);
            String biome=level.getBiome(p).unwrapKey().map(k->k.identifier().getPath()).orElse("");
            if(!BIOMES.contains(biome)||Math.abs(p.getY()-centerY)>Math.max(2,(int)d))continue;
            BlockState s=level.getBlockState(p);
            if(!(s.is(Blocks.BLACKSTONE)||s.is(Blocks.BASALT)||s.is(Blocks.SMOOTH_BASALT)||s.is(Blocks.TUFF)
                    ||s.is(Blocks.RED_TERRACOTTA)||s.is(Blocks.ORANGE_TERRACOTTA)))continue;
            var above=level.getBlockState(p.above());
            if(!s.getFluidState().isEmpty()||s.hasBlockEntity()||!above.getFluidState().isEmpty()
                || !(above.isAir()||above.canBeReplaced())
                || !level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP)
                || !level.getFluidState(p.below()).isEmpty())continue;
            positions.add(p);columns++;
            if(!above.isAir())clearAbove.add(p.above());
            if(!crying&&d<radius*.55)positions.add(p.below());
        }
        if(positions.isEmpty()||columns<attempted*.4)return false;
        // Plants cannot stand on obsidian; clear them instead of leaving them floating.
        for(var p:clearAbove)level.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        for(var p:positions)level.setBlock(p,(crying?Blocks.CRYING_OBSIDIAN:Blocks.OBSIDIAN).defaultBlockState(),2);
        for(var p:clearAbove)VegetationGround.clearUnsupported(level,p.getX(),p.getZ(),p.getY()+1,p.getY()+2);
        return true;
    }
}
