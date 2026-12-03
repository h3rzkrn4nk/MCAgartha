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

/** Irregular hot spring pools (HotSpringShape) and occasional long sinter basins, sealed
 * in a mineral shell. Preflight the complete footprint before any write: no partial coastal
 * pools. Rolling ground rarely offers a flat footprint at one random point, so a few spots
 * in the origin's chunk are tried.
 */
public class HotSpringPoolFeature extends Feature<NoneFeatureConfiguration> {
    public HotSpringPoolFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) { super(codec); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var random = context.random();
        var origin = context.origin();
        if (placeAt(context, origin)) return true;
        for (int i = 0; i < retries(); i++) {
            BlockPos at = new BlockPos((origin.getX() & ~15) + random.nextInt(16), origin.getY(),
                    (origin.getZ() & ~15) + random.nextInt(16));
            if (placeAt(context, at)) return true;
        }
        return false;
    }

    private boolean placeAt(FeaturePlaceContext<NoneFeatureConfiguration> context, BlockPos origin) {
        var level = context.level();
        if (!level.getBiome(origin).is(Identifier.fromNamespaceAndPath("agartha", "hot_springs"))) return false;
        int cx = origin.getX(), cz = origin.getZ();
        var surfaceMap=level instanceof net.minecraft.server.level.ServerLevel
                ? Heightmap.Types.MOTION_BLOCKING_NO_LEAVES : Heightmap.Types.WORLD_SURFACE_WG;
        int top = level.getHeight(surfaceMap, cx, cz) - 1;
        if (top <= 106 || top >= level.getMaxY() - 3) return false;
        boolean basin = context.random().nextInt(5) == 0;
        HotSpringShape shape = HotSpringShape.create(context.random(), basin, extraRadius(context.random()));
        int bottom = top - shape.maxDepth - 1;
        int extent = shape.extent;
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -extent; dx <= extent; dx++) {
            for (int dz = -extent; dz <= extent; dz++) {
                if (!shape.footprint(dx, dz)) continue;
                int surface = level.getHeight(surfaceMap, cx + dx, cz + dz) - 1;
                if (surface <= 105 || Math.abs(surface - top) > 2) return false;
                for (int y = bottom; y <= surface; y++) {
                    pos.set(cx + dx, y, cz + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty() || level.getBlockEntity(pos) != null
                            || !terrain(state)) return false;
                }
            }
        }
        for (int dx = -extent; dx <= extent; dx++) {
            for (int dz = -extent; dz <= extent; dz++) {
                if (!shape.footprint(dx, dz)) continue;
                boolean interior = shape.water(dx, dz);
                int waterBottom = top - shape.depth(dx, dz);
                int surface = level.getHeight(surfaceMap, cx + dx, cz + dz) - 1;
                for (int y = bottom; y <= Math.max(top, surface); y++) {
                    pos.set(cx + dx, y, cz + dz);
                    BlockState state = interior && y >= waterBottom && y < top
                            ? Blocks.WATER.defaultBlockState()
                            : interior && y >= top ? Blocks.AIR.defaultBlockState()
                            : y == top && context.random().nextBoolean() ? Blocks.MOSS_BLOCK.defaultBlockState()
                            : y == top ? Blocks.CALCITE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
                    level.setBlock(pos, state, 2);
                }
            }
        }
        finishPool(level, new BlockPos(cx, top - shape.depth(0, 0) - 1, cz));
        int[] b = shape.waterBounds();
        WorldgenFluids.activate(level, cx + b[0], top - shape.maxDepth, cz + b[1], cx + b[2], top - 1, cz + b[3]);
        return true;
    }
    /** Further spots in the origin's chunk tried when the first one is not flat enough. */
    protected int retries() { return 3; }
    protected void finishPool(net.minecraft.world.level.WorldGenLevel level, BlockPos floor) {}
    /** Added to both pool radii; geysers sit in wider sinter basins. */
    protected int extraRadius(net.minecraft.util.RandomSource random) { return 0; }
    private static boolean terrain(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.CALCITE) || state.is(Blocks.TUFF)
                || state.is(dev.agartha.registry.AgarthaBlocks.VAEL_STONE);
    }
}
