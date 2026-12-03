package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small pools and occasional elongated spring basins, with a sealed mineral shell.
 * Preflight the complete footprint before any write: no partial coastal pools.
 */
public class HotSpringPoolFeature extends Feature<NoneFeatureConfiguration> {
    public HotSpringPoolFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) { super(codec); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var origin = context.origin();
        if (!level.getBiome(origin).is(Identifier.fromNamespaceAndPath("agartha", "hot_springs"))) return false;
        int cx = origin.getX(), cz = origin.getZ();
        var surfaceMap=level instanceof net.minecraft.server.level.ServerLevel
                ? Heightmap.Types.MOTION_BLOCKING_NO_LEAVES : Heightmap.Types.WORLD_SURFACE_WG;
        int top = level.getHeight(surfaceMap, cx, cz) - 1;
        if (top <= 106 || top >= level.getMaxY() - 3) return false;
        boolean basin = context.random().nextInt(5) == 0;
        int rx = basin ? 6 + context.random().nextInt(2) : 2 + context.random().nextInt(2);
        int rz = basin ? 3 + context.random().nextInt(2) : rx;
        int extra = extraRadius(context.random());
        rx += extra; rz += extra;
        int depth = basin ? 3 : 2;
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -rx - 1; dx <= rx + 1; dx++) {
            for (int dz = -rz - 1; dz <= rz + 1; dz++) {
                if (ellipse(dx, dz, rx + 1, rz + 1) > 1) continue;
                int surface = level.getHeight(surfaceMap, cx + dx, cz + dz) - 1;
                if (surface <= 105 || Math.abs(surface - top) > 2) return false;
                for (int y = top - depth - 1; y <= surface; y++) {
                    pos.set(cx + dx, y, cz + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty() || level.getBlockEntity(pos) != null
                            || !terrain(state)) return false;
                }
            }
        }
        for (int dx = -rx - 1; dx <= rx + 1; dx++) {
            for (int dz = -rz - 1; dz <= rz + 1; dz++) {
                if (ellipse(dx, dz, rx + 1, rz + 1) > 1) continue;
                boolean interior = ellipse(dx, dz, rx, rz) < 1;
                int surface = level.getHeight(surfaceMap, cx + dx, cz + dz) - 1;
                for (int y = top - depth - 1; y <= Math.max(top, surface); y++) {
                    pos.set(cx + dx, y, cz + dz);
                    BlockState state = interior && y >= top - depth && y < top
                            ? Blocks.WATER.defaultBlockState()
                            : interior && y >= top ? Blocks.AIR.defaultBlockState()
                            : y == top && context.random().nextBoolean() ? Blocks.MOSS_BLOCK.defaultBlockState()
                            : y == top ? Blocks.CALCITE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
                    level.setBlock(pos, state, 2);
                }
            }
        }
        finishPool(level, new BlockPos(cx, top-depth-1, cz));
        WorldgenFluids.activate(level, cx-rx, top-depth, cz-rz, cx+rx, top-1, cz+rz);
        return true;
    }
    protected void finishPool(net.minecraft.world.level.WorldGenLevel level, BlockPos floor) {}
    /** Added to both pool radii; geysers sit in wider sinter basins. */
    protected int extraRadius(net.minecraft.util.RandomSource random) { return 0; }
    private static double ellipse(int x, int z, int rx, int rz) {
        return (double)x*x/(rx*rx) + (double)z*z/(rz*rz);
    }
    private static boolean terrain(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.CALCITE) || state.is(Blocks.TUFF)
                || state.is(dev.agartha.registry.AgarthaBlocks.VAEL_STONE);
    }
}
