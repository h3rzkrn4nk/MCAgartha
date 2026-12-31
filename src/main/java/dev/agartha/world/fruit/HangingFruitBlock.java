package dev.agartha.world.fruit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A fruit that hangs under leaves: mangoes. A climber, the passionfruit, hangs from any sturdy ceiling as well. */
public final class HangingFruitBlock extends FruitBlock {
    private static final VoxelShape FRUIT = Block.box(3, 2, 3, 13, 16, 13), VINE = Block.box(2, 0, 2, 14, 16, 14);

    private final boolean climber;

    public HangingFruitBlock(String fruit, boolean climber, Properties properties) {
        super(fruit, properties);
        this.climber = climber;
    }

    @Override
    public IntegerProperty age() {
        return BlockStateProperties.AGE_2;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        BlockState support = level.getBlockState(above);
        return support.is(BlockTags.LEAVES) || climber && support.isFaceSturdy(level, above, Direction.DOWN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return climber ? VINE : FRUIT;
    }
}
