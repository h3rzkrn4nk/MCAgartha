package dev.agartha.mill;

import dev.agartha.world.structure.MillWheelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * How a waterwheel's turning reaches a mill's machines: along one straight line of {@link MillShaftBlock shafts}, through
 * whatever else is fixed on that line. Nothing is stored. Each part looks along its axis for a turning wheel when a
 * neighbour on that axis changes, and its own change makes the next part look ({@link #tellPast} where a machine that
 * isn't a part stands between).
 */
public final class MillPower {
    /** Whether this part turns. */
    public static final BooleanProperty TURNING = BooleanProperty.create("turning");
    /** The longest line one wheel drives, in blocks to each side. */
    public static final int REACH = 24;
    /** One turn of the wheel, and so of everything on its line, in ticks. */
    public static final int TICKS_PER_TURN = 200;

    private MillPower() {
    }

    /** Whether a turning wheel drives a part at {@code pos} lying along {@code axis}; {@code now} if part of the line isn't loaded. */
    public static boolean driven(LevelReader level, BlockPos pos, Direction.Axis axis, boolean now) {
        if (axis.isVertical()) return false;
        boolean unknown = false;
        for (Direction.AxisDirection way : Direction.AxisDirection.values()) {
            Direction direction = Direction.get(way, axis);
            BlockPos.MutableBlockPos at = pos.mutable();
            for (int i = 0; i < REACH; i++) {
                at.move(direction);
                if (!level.hasChunkAt(at)) {
                    unknown = true;
                    break;
                }
                BlockState state = level.getBlockState(at);
                if (state.getBlock() instanceof MillWheelBlock && state.getValue(MillWheelBlock.FACING).getAxis() == axis) {
                    if (state.getValue(TURNING)) return true;
                } else if (!carries(state, axis)) {
                    break;
                }
            }
        }
        return unknown && now;
    }

    /** Whether the line runs on through this block. The mill's saw, a stonecutter, sits on the shaft. */
    public static boolean carries(BlockState state, Direction.Axis axis) {
        if (state.getBlock() instanceof MillShaftBlock || state.getBlock() instanceof MillGrindstoneBlock) {
            return state.getValue(BlockStateProperties.AXIS) == axis;
        }
        return state.is(Blocks.STONECUTTER);
    }

    /**
     * Makes the next part look, on either side, where something stands between that isn't a part itself: a stonecutter on
     * the line doesn't change when the line does, so what lies past it would never hear of it.
     */
    public static void tellPast(ServerLevel level, BlockPos pos, Direction.Axis axis) {
        if (axis.isVertical()) return;
        for (Direction.AxisDirection way : Direction.AxisDirection.values()) {
            Direction direction = Direction.get(way, axis);
            BlockPos.MutableBlockPos at = pos.mutable().move(direction);
            int passed = 0;
            while (passed < REACH && level.hasChunkAt(at) && level.getBlockState(at).is(Blocks.STONECUTTER)) {
                at.move(direction);
                passed++;
            }
            if (passed == 0 || !level.hasChunkAt(at)) continue;
            BlockState part = level.getBlockState(at);
            if (carries(part, axis)) level.scheduleTick(at.immutable(), part.getBlock(), 1);
        }
    }

    /** The angle, in degrees, of everything that turns. The whole line shares it, so its parts stay in step. */
    public static float angle(long gameTime, float partialTick) {
        return -(Math.floorMod(gameTime, TICKS_PER_TURN) + partialTick) * 360F / TICKS_PER_TURN;
    }
}
