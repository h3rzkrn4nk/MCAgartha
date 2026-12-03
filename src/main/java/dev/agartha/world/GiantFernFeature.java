package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class GiantFernFeature extends Feature<NoneFeatureConfiguration> {
    public GiantFernFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
        int height = 1 + context.random().nextInt(4);
        for (int i = 0; i < height; i++) {
            if (!level.isEmptyBlock(new BlockPos(origin.getX(), surfaceY + i, origin.getZ()))) {
                return false;
            }
        }
        BlockState lower = AgarthaBlocks.GIANT_FERN.get().defaultBlockState();
        // The WG heightmap ignores later lava/water; the fern must stand on soil it survives on.
        BlockPos base = new BlockPos(origin.getX(), surfaceY, origin.getZ());
        if (!level.getFluidState(base.below()).isEmpty() || !lower.canSurvive(level, base)) return false;
        BlockState upper = lower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
        for (int i = 0; i < height; i++) {
            BlockState state = i == height - 1 ? upper : lower;
            level.setBlock(new BlockPos(origin.getX(), surfaceY + i, origin.getZ()), state, 2);
        }
        if (context.random().nextInt(16) == 0) {
            Agartha.LOGGER.debug("[AgarthaDebug] giant_fern at ({}, {}, {}) surfaceY={}",
                    origin.getX(), surfaceY, origin.getZ(), surfaceY);
        }
        return true;
    }
}
