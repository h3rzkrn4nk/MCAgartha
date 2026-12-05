package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Wake exposed native sources after a feature has finished its complete shape.
 * Contained pools stay still; exposed outlets receive normal water/lava ticks.
 */
public final class WorldgenFluids {
    private WorldgenFluids() {}

    public static void activate(WorldGenLevel level, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ) {
        var pos = new BlockPos.MutableBlockPos();
        var neighbor = new BlockPos.MutableBlockPos();
        int bottom = Math.max(minY, level.getMinBuildHeight());
        int top = Math.min(maxY, level.getMaxBuildHeight() - 1);
        if (bottom > top) return;
        ChunkAccess chunk = null;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            if (chunk == null || chunk.getPos().x != (x >> 4) || chunk.getPos().z != (z >> 4)) {
                chunk = level.getChunk(x >> 4, z >> 4);
            }
            for (int first = bottom; first <= top; first = (first | 15) + 1) {
                var section = chunk.getSection(chunk.getSectionIndex(first));
                if (section.hasOnlyAir()) continue;
                int last = Math.min(first | 15, top);
                for (int y = first; y <= last; y++) {
                    var fluid = section.getFluidState(x & 15, y & 15, z & 15);
                    if (fluid.isEmpty() || !fluid.isSource()) continue;
                    pos.set(x, y, z);
                    for (Direction direction : OUTLETS) {
                        neighbor.setWithOffset(pos, direction);
                        if (neighbor.getY() < level.getMinBuildHeight()) continue;
                        var target = level.getBlockState(neighbor);
                        if (target.getFluidState().isEmpty() && target.canBeReplaced()) {
                            BlockPos source = pos.immutable();
                            level.scheduleTick(source, fluid.getType(), fluid.getType().getTickDelay(level));
                            chunk.markPosForPostprocessing(source);
                            break;
                        }
                    }
                }
            }
        }
    }

    private static final Direction[] OUTLETS = {
            Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };
}
