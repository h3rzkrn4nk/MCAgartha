package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small exposed mineral spires, entirely inside their generating chunk. */
public final class CrystalOutcropFeature extends Feature<NoneFeatureConfiguration> {
    public CrystalOutcropFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) { super(codec); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        int x = context.origin().getX(), z = context.origin().getZ();
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        BlockPos base = new BlockPos(x, y, z);
        int height = 1+context.random().nextInt(3);
        if (y < 140 || y+height >= level.getMaxBuildHeight()) return false;
        if (!level.getBlockState(base.below()).isFaceSturdy(level,base.below(),Direction.UP)) return false;
        for (int dy=0; dy<=height; dy++) if (!level.getBlockState(base.above(dy)).isAir()) return false;
        level.setBlock(base, Blocks.CALCITE.defaultBlockState(), 2);
        for (int dy=1; dy<height; dy++) level.setBlock(base.above(dy), Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.above(height), Blocks.AMETHYST_CLUSTER.defaultBlockState()
                .setValue(AmethystClusterBlock.FACING, Direction.UP), 2);
        return true;
    }
}
