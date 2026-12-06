package dev.agartha.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** One placeable frame block; its eight artwork states join adjacent mirror tiles. */
public final class MirrorFrameBlock extends Block {
    public static final IntegerProperty SHAPE=IntegerProperty.create("shape",0,7);

    public MirrorFrameBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SHAPE,0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(SHAPE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(SHAPE,shape(context.getLevel(),context.getClickedPos()));
    }

    @Override protected BlockState updateShape(BlockState state,LevelReader level,ScheduledTickAccess ticks,
            BlockPos pos,Direction direction,BlockPos neighborPos,BlockState neighbor,RandomSource random) {
        if(direction.getAxis()!=Direction.Axis.Z)
            return state.setValue(SHAPE,shape(level,pos));
        return state;
    }

    private static boolean panel(LevelReader level,BlockPos pos) {
        Block block=level.getBlockState(pos).getBlock();
        return block instanceof MirrorFrameBlock || block==dev.agartha.registry.AgarthaBlocks.MIRROR.get()
                || block==dev.agartha.registry.AgarthaBlocks.MIRROR_CORRUPTED.get();
    }

    private static int shape(LevelReader level,BlockPos pos) {
        // Seen from the north face, a texture's left edge lies on the east side.
        boolean left=!panel(level,pos.east()),right=!panel(level,pos.west());
        boolean bottom=!panel(level,pos.below()),top=!panel(level,pos.above());
        if(bottom && left) return 4;
        if(bottom && right) return 5;
        if(top && left) return 6;
        if(top && right) return 7;
        if(bottom) return 0;
        if(top) return 1;
        if(left) return 2;
        if(right) return 3;
        return 0;
    }
}
