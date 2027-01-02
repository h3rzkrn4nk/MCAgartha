package dev.agartha.world.structure;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/** The submerged lever on the front of the stage wall. The backdrop itself stores the current scene. */
public final class AtlantisStageLeverBlock extends LeverBlock implements SimpleWaterloggedBlock {
    public static final BlockPos LEVER = new BlockPos(147, 33, 242);
    /** Where it hung, behind the wall, up to 3.2.0.0: cities built until then keep a working lever. */
    private static final BlockPos OLD_LEVER = new BlockPos(150, 35, 238);
    private static final BlockPos TOP_LEFT = new BlockPos(148, 45, 224);
    private static final int WIDTH = 29;
    private static final int HEIGHT = 7;
    private static final int FIRST_PART = 1165;
    private static final int SCENE_COUNT = 4;
    private static final int SCENE_SIZE = WIDTH * HEIGHT;

    public AtlantisStageLeverBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.WATERLOGGED);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(BlockStateProperties.WATERLOGGED)
                ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos otherPos, BlockState other, RandomSource random) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, level, ticks, pos, direction, otherPos, other, random);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && !advance(server, pos)) return InteractionResult.FAIL;
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    /** Advance an intact backdrop in a generated theatre. Skips unloaded or player-edited walls. */
    public static boolean advance(ServerLevel level, BlockPos lever) {
        BlockPos corner = AtlantisCity.siteAt(level, lever);
        if (corner == null || !lever.equals(corner.offset(LEVER)) && !lever.equals(corner.offset(OLD_LEVER))
                || !level.getBlockState(lever).is(AgarthaBlocks.ATLANTIS_STAGE_LEVER.get())) return false;
        BlockPos topLeft = corner.offset(TOP_LEFT);
        BlockState first = level.getBlockState(topLeft);
        if (!first.is(AgarthaBlocks.ATLANTIS_MURAL.get())) return false;
        int offset = first.getValue(AtlantisMuralBlock.PART) - FIRST_PART;
        if (offset < 0 || offset >= SCENE_COUNT * SCENE_SIZE || offset % SCENE_SIZE != 0) return false;
        int nextOffset = (offset + SCENE_SIZE) % (SCENE_COUNT * SCENE_SIZE);

        // Validate the full wall before swapping any tiles, so repairs never produce mixed scenes.
        for (int row = 0; row < HEIGHT; row++) {
            for (int col = 0; col < WIDTH; col++) {
                BlockPos pos = topLeft.offset(0, -row, col);
                if (!level.isLoaded(pos)) return false;
                BlockState state = level.getBlockState(pos);
                if (!state.is(AgarthaBlocks.ATLANTIS_MURAL.get())
                        || state.getValue(AtlantisMuralBlock.FACING) != Direction.WEST
                        || state.getValue(AtlantisMuralBlock.PART) != FIRST_PART + offset + row * WIDTH + col) {
                    return false;
                }
            }
        }
        BlockState next = first.setValue(AtlantisMuralBlock.PART, FIRST_PART + nextOffset);
        for (int row = 0; row < HEIGHT; row++) {
            for (int col = 0; col < WIDTH; col++) {
                BlockPos pos = topLeft.offset(0, -row, col);
                level.setBlock(pos, next.setValue(AtlantisMuralBlock.PART,
                        FIRST_PART + nextOffset + row * WIDTH + col), Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }
}
