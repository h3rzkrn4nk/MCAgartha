package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The Overworld's floor is Crustglass, as Agartha's is: every bedrock block in the bottom
 * {@link #DEPTH} layers of the feature's chunk becomes Crustglass, so a player with a diamond
 * pickaxe can mine through the world floor and fall into Agartha. Runs once per chunk.
 */
public final class CrustglassFloorFeature extends Feature<NoneFeatureConfiguration> {
    /** Layers above the world floor that vanilla's bedrock gradient reaches. */
    static final int DEPTH = 5;

    public CrustglassFloorFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int minX = context.origin().getX() & ~15, minZ = context.origin().getZ() & ~15;
        int floor = level.getMinBuildHeight();
        BlockState crustglass = AgarthaBlocks.CRUSTGLASS.get().defaultBlockState();
        var pos = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                for (int y = floor; y < floor + DEPTH; y++) {
                    if (level.getBlockState(pos.set(x, y, z)).is(Blocks.BEDROCK)) {
                        level.setBlock(pos, crustglass, 2);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }
}
