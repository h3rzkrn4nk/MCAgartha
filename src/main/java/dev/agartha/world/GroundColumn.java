package dev.agartha.world;

import dev.agartha.mixin.NoiseColumnInvoker;
import java.util.function.Predicate;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.apache.commons.lang3.mutable.MutableObject;

/**
 * Both worldgen heights of one column ({@code WORLD_SURFACE_WG} and {@code OCEAN_FLOOR_WG}) from a
 * single noise scan. Asking {@link ChunkGenerator#getBaseHeight} twice builds the whole density graph
 * for the column twice; here the scan runs top-down once, keeps the states it passes, and stops at the
 * ocean floor, so the surface is read from what it kept. The answers equal the two separate calls.
 */
public final class GroundColumn {
    private static final Predicate<BlockState> FLOOR = BlockState::blocksMotion;

    private GroundColumn() {}

    /** Packs {@code surface} (high 32 bits) and {@code floor} (low 32 bits); read with {@link #surface}/{@link #floor}. */
    public static long heights(ChunkGenerator generator, int x, int z, LevelHeightAccessor heights, RandomState random) {
        if (!(generator instanceof NoiseBasedChunkGenerator noise)) {
            return pack(generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random),
                    generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random));
        }
        MutableObject<NoiseColumn> column = new MutableObject<>();
        int floor = ((NoiseColumnInvoker) noise).agartha$iterateNoiseColumn(heights, random, x, z, column, FLOOR)
                .orElse(heights.getMinBuildHeight());
        int surface = floor;
        NoiseColumn states = column.getValue();
        if (states != null) {
            // Everything above the floor was kept; the first block that is not air is the surface.
            for (int y = (heights.getMaxBuildHeight() - 1); y >= floor; y--) {
                BlockState state = states.getBlock(y);
                if (state == null) break;
                if (!state.isAir()) { surface = y + 1; break; }
            }
        }
        return pack(surface, floor);
    }

    public static int surface(long packed) { return (int) (packed >> 32); }
    public static int floor(long packed) { return (int) packed; }
    private static long pack(int surface, int floor) { return ((long) surface << 32) | (floor & 0xffffffffL); }
}
