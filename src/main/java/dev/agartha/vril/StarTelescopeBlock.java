package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Optical instrument supported by a ritual crystal and linked to the closest Star Lens altar. */
public final class StarTelescopeBlock extends Block {
    public static final EnumProperty<Direction> FACING = StarLensBlock.FACING;

    public StarTelescopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        BlockPos altar = findAltar(context.getLevel(), context.getClickedPos());
        Direction facing = altar == null ? context.getHorizontalDirection().getOpposite()
                : context.getLevel().getBlockState(altar).getValue(StarLensBlock.FACING);
        return defaultBlockState().setValue(FACING, facing);
    }

    /** Nearest altar in the ritual circle. Resolving both ways prevents cross-linking close shrines. */
    public static @org.jspecify.annotations.Nullable BlockPos findAltar(net.minecraft.world.level.LevelReader level,
            BlockPos telescope) {
        BlockPos best = null;
        double distance = Double.MAX_VALUE;
        for (BlockPos candidate : BlockPos.betweenClosed(telescope.offset(-3, -3, -3), telescope.offset(3, 1, 3))) {
            if (!(level.getBlockState(candidate).getBlock() instanceof StarLensBlock)) continue;
            double d = candidate.distSqr(telescope);
            if (d < distance) {
                best = candidate.immutable();
                distance = d;
            }
        }
        return best;
    }

    @Override
    protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).getBlock() instanceof VrilCrystalBlock;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return canSurvive(state, level, pos) ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        BlockPos altar = findAltar(level, pos);
        if (altar == null) return InteractionResult.PASS;
        BlockState shrine = level.getBlockState(altar);
        if (shrine.getBlock() instanceof StarLensBlock lens) {
            return lens.useWithoutItem(shrine, level, altar, player, hit);
        }
        return InteractionResult.PASS;
    }
}
