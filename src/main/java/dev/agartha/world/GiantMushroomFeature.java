package dev.agartha.world;

import dev.agartha.registry.AgarthaFlora;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/** Shared Azurecap/Dreamcap shape retaining the configurable 26.1 soil predicate on 1.21.1. */
public final class GiantMushroomFeature extends Feature<GiantMushroomFeature.Config> {
    public record Config(BlockStateProvider capProvider, BlockStateProvider stemProvider,
            int foliageRadius, BlockPredicate canPlaceOn) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("cap_provider").forGetter(Config::capProvider),
                BlockStateProvider.CODEC.fieldOf("stem_provider").forGetter(Config::stemProvider),
                Codec.INT.optionalFieldOf("foliage_radius", 2).forGetter(Config::foliageRadius),
                BlockPredicate.CODEC.optionalFieldOf("can_place_on",
                        BlockPredicate.matchesTag(net.minecraft.tags.BlockTags.MUSHROOM_GROW_BLOCK))
                        .forGetter(Config::canPlaceOn)).apply(instance, Config::new));
    }
    public GiantMushroomFeature(){super(Config.CODEC);}
    @Override public boolean place(FeaturePlaceContext<Config> c){
        return WorldgenProfiler.isEnabled()?WorldgenProfiler.measure("giant_mushroom",()->placeMushroom(c)):placeMushroom(c);
    }
    private boolean placeMushroom(FeaturePlaceContext<Config> c){
        var l=c.level();var o=c.origin();var config=c.config();
        // foliage_radius <= 2 selects the small variant: a single stem under a domed cap.
        if(config.foliageRadius<=2)return placeSmall(c);
        int h=8+c.random().nextInt(7),r=Math.max(3,Math.min(4,config.foliageRadius));
        if(o.getY()+h>=l.getMaxBuildHeight())return false;
        for(int x=0;x<2;x++)for(int z=0;z<2;z++)if(!config.canPlaceOn().test(l,o.offset(x,-1,z)))return false;
        for(int y=0;y<=h;y++)for(int x=-(y==h?r:0);x<=(y==h?r:1);x++)for(int z=-(y==h?r:0);z<=(y==h?r:1);z++){
            var p=o.offset(x,y,z);
            if(!(l.isEmptyBlock(p)||l.getBlockState(p).is(net.minecraft.tags.BlockTags.REPLACEABLE_BY_TREES)) || !l.getFluidState(p).isEmpty() || l.getBlockState(p).hasBlockEntity())return false;
        }
        for(int y=0;y<h;y++)for(int x=0;x<2;x++)for(int z=0;z<2;z++){
            var p=o.offset(x,y,z);l.setBlock(p,config.stemProvider.getState(c.random(),p),2);
        }
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.abs(x)==r && Math.abs(z)==r)continue;
            var p=o.offset(x,h,z);l.setBlock(p,config.capProvider.getState(c.random(),p),2);
        }
        String name=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(o).getBlock()).getPath();
        String family=name.startsWith("dreamcap")?"dreamcap":"azurecap";
        for(int y=2;y<h-1;y+=2){
            Direction d=Direction.Plane.HORIZONTAL.getRandomDirection(c.random());
            var p=o.above(y).relative(d,d==Direction.EAST||d==Direction.SOUTH?2:1);
            if(l.isEmptyBlock(p))l.setBlock(p,AgarthaFlora.block(family+"_shelf").defaultBlockState(),2);
        }
        return true;
    }

    /** Small cap: 1x1 stem of 3-5 blocks, a radius-2 cap with its rim one block lower, and a shelf. */
    private boolean placeSmall(FeaturePlaceContext<Config> c){
        var l=c.level();var o=c.origin();var config=c.config();var random=c.random();
        int h=3+random.nextInt(3);
        if(o.getY()+h+1>=l.getMaxBuildHeight() || !config.canPlaceOn().test(l,o.below()))return false;
        java.util.List<net.minecraft.core.BlockPos> stem=new java.util.ArrayList<>(),cap=new java.util.ArrayList<>();
        for(int y=0;y<h;y++)stem.add(o.above(y));
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            int ring=Math.max(Math.abs(x),Math.abs(z));
            if(ring==2 && Math.abs(x)==2 && Math.abs(z)==2)continue;
            cap.add(o.offset(x,ring==2?h-1:h,z));
        }
        for(var lists:java.util.List.of(stem,cap))for(var p:lists){
            if(!(l.isEmptyBlock(p)||l.getBlockState(p).is(net.minecraft.tags.BlockTags.REPLACEABLE_BY_TREES)) || !l.getFluidState(p).isEmpty())return false;
        }
        for(var p:stem)l.setBlock(p,config.stemProvider.getState(random,p),2);
        for(var p:cap)l.setBlock(p,config.capProvider.getState(random,p),2);
        String name=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(o).getBlock()).getPath();
        String family=name.startsWith("dreamcap")?"dreamcap":"azurecap";
        if(h>3){
            var shelf=o.above(1+random.nextInt(h-3)).relative(Direction.Plane.HORIZONTAL.getRandomDirection(random));
            if(l.isEmptyBlock(shelf))l.setBlock(shelf,AgarthaFlora.block(family+"_shelf").defaultBlockState(),2);
        }
        return true;
    }
}
