package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;

/** Wake exposed native sources after a feature has finished its complete shape.
 * Contained pools stay still; exposed outlets receive normal water/lava ticks.
 */
public final class WorldgenFluids {
    private WorldgenFluids() {}

    public static void activate(WorldGenLevel level, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ) {
        var pos = new BlockPos.MutableBlockPos();
        var neighbor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            for (int y = Math.max(minY, level.getMinY()); y <= Math.min(maxY, level.getMaxY()-1); y++) {
                pos.set(x,y,z);
                var fluid = level.getFluidState(pos);
                if (fluid.isEmpty() || !fluid.isSource()) continue;
                for (Direction direction : Direction.values()) {
                    if (direction == Direction.UP) continue;
                    neighbor.setWithOffset(pos, direction);
                    if (neighbor.getY() < level.getMinY()) continue;
                    var target = level.getBlockState(neighbor);
                    if (target.getFluidState().isEmpty() && target.canBeReplaced()) {
                        BlockPos source = pos.immutable();
                        level.scheduleTick(source, fluid.getType(), fluid.getType().getTickDelay(level));
                        level.getChunk(source).markPosForPostprocessing(source);
                        break;
                    }
                }
            }
        }
    }
}
