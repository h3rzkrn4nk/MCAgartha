package dev.agartha.world.fruit;

import dev.agartha.registry.FloraFireBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The upright stem of a banana plant or papaya tree, slimmer than a log. */
public final class FruitStemBlock extends Block implements FloraFireBlocks.FireValues {
    private final VoxelShape shape;

    public FruitStemBlock(int width, Properties properties) {
        super(properties);
        shape = Block.box(8 - width / 2.0, 0, 8 - width / 2.0, 8 + width / 2.0, 16, 8 + width / 2.0);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
