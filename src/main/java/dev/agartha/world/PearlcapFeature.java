package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import dev.agartha.registry.AgarthaFlora;

/** A bounded, preflighted cave mushroom; never uses a surface heightmap. */
public final class PearlcapFeature extends Feature<NoneFeatureConfiguration> {
    public PearlcapFeature() { super(NoneFeatureConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level=context.level(); var origin=context.origin();
        int height=3+context.random().nextInt(3), radius=2;
        if (origin.getY()+height>=level.getMaxBuildHeight() || origin.getY()<5 || origin.getY()>92
                || !level.getBlockState(origin.below()).isFaceSturdy(level,origin.below(),net.minecraft.core.Direction.UP)) return false;
        for (int dy=0;dy<=height;dy++) for (int dx=-radius;dx<=radius;dx++) for (int dz=-radius;dz<=radius;dz++) {
            if (dy<height-1 && (dx!=0 || dz!=0)) continue;
            BlockPos pos=origin.offset(dx,dy,dz);
            if (!level.isEmptyBlock(pos)) return false;
        }
        BlockState stem=AgarthaFlora.block("pearlcap_stem").defaultBlockState();
        for (int y=0;y<height;y++) level.setBlock(origin.above(y),stem,2);
        for (int dx=-radius;dx<=radius;dx++) for (int dz=-radius;dz<=radius;dz++) {
            if (dx*dx+dz*dz>5) continue;
            level.setBlock(origin.offset(dx,height,dz),AgarthaFlora.block("pearlcap_cap").defaultBlockState(),2);
        }
        level.setBlock(origin.above(height),AgarthaFlora.block("pearlescent_froglight_cap").defaultBlockState(),2);
        return true;
    }
}
