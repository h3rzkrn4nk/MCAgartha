package dev.agartha.world;

import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A visible, partly buried amethyst deposit: an irregular amethyst core in the ground,
 *  a calcite rim, and crystal buds on top. Chunk-local; every column is checked before any write.
 */
public final class CrystalDepositFeature extends Feature<NoneFeatureConfiguration> {
    public CrystalDepositFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c){
        var level=c.level();var random=c.random();var o=c.origin();
        double radius=1.4+random.nextDouble()*1.3;
        int reach=(int)Math.ceil(radius)+1;
        // Clamp the centre so the whole footprint (with rim) stays in the origin chunk.
        int cx=Math.clamp(o.getX()&15,reach,15-reach)+(o.getX()&~15);
        int cz=Math.clamp(o.getZ()&15,reach,15-reach)+(o.getZ()&~15);
        int top=level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,cx,cz)-1;
        if(top<125)return false;
        var crystal=ResourceLocation.fromNamespaceAndPath("agartha","crystal_highlands");
        if(!level.getBiome(new BlockPos(cx,top,cz)).is(crystal))return false;
        var writes=new LinkedHashMap<BlockPos,BlockState>();
        int cores=0;
        for(int dx=-reach;dx<=reach;dx++)for(int dz=-reach;dz<=reach;dz++){
            double d=Math.sqrt(dx*dx+dz*dz)+random.nextDouble()*.6-.3;
            boolean core=d<=radius, rim=!core&&d<=radius+1;
            if(!core&&!rim)continue;
            int x=cx+dx,z=cz+dz;
            int y=level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z)-1;
            if(Math.abs(y-top)>3)continue;
            var p=new BlockPos(x,y,z);var host=level.getBlockState(p);
            if(!host.getFluidState().isEmpty()||host.hasBlockEntity()||!level.getFluidState(p.above()).isEmpty())continue;
            if(!(host.is(BlockTags.BASE_STONE_OVERWORLD)||host.is(Blocks.CALCITE)||host.is(Blocks.TUFF)
                    ||host.is(Blocks.SMOOTH_BASALT)||host.is(BlockTags.DIRT)||host.is(Blocks.SNOW_BLOCK)))continue;
            if(!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP))continue;
            var cover=level.getBlockState(p.above());
            if(!cover.isAir()){
                // Grass/snow layers cannot stay on amethyst or calcite; anything sturdier vetoes.
                if(!cover.canBeReplaced())continue;
                writes.put(p.above(),Blocks.AIR.defaultBlockState());
            }
            if(rim){
                if(random.nextInt(3)!=0)writes.put(p,Blocks.CALCITE.defaultBlockState());
                continue;
            }
            writes.put(p,Blocks.AMETHYST_BLOCK.defaultBlockState());cores++;
            // The centre is embedded one block deeper so the deposit reads as ground, not a plate.
            if(d<radius*.5)writes.put(p.below(),Blocks.AMETHYST_BLOCK.defaultBlockState());
            var above=p.above();
            if(random.nextInt(d<radius*.6?2:4)==0){
                var bud=switch(random.nextInt(4)){
                    case 0->Blocks.AMETHYST_CLUSTER;case 1->Blocks.LARGE_AMETHYST_BUD;default->Blocks.MEDIUM_AMETHYST_BUD;};
                writes.put(above,bud.defaultBlockState().setValue(AmethystClusterBlock.FACING,Direction.UP));
            }
        }
        // Columns follow the slope; unusable ones are skipped. Too few core columns: no deposit.
        if(cores<3)return false;
        writes.forEach((p,s)->level.setBlock(p,s,2));
        // The upper half of a tall plant goes with the lower one.
        writes.keySet().forEach(p->VegetationGround.clearUnsupported(level,p.getX(),p.getZ(),p.getY()+1,p.getY()+3));
        return true;
    }
}
