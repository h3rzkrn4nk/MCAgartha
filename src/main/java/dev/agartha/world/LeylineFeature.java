package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Leylines on the surface (see {@link Leylines}): along a line, glowing flora grows thicker,
 * sun-inlay markers surface (they also promote Vael-laced trees and roots) and Vril crystal
 * breaks through; at a node, a standing-stone ring rises around a Vril well. Runs once per
 * chunk; writes stay within one block of the chunk except the ring, which stays within 8.
 */
public final class LeylineFeature extends Feature<NoneFeatureConfiguration> {
    private static final int RING_RADIUS = 7;

    public LeylineFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        Leylines lines = Leylines.forSeed(level.getSeed());
        RandomSource random = context.random();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        boolean placed = false;

        Leylines.Node node = lines.nodeNear(x0 + 8, z0 + 8, 11.3);
        if (node != null && Math.floor(node.x()) >= x0 && Math.floor(node.x()) < x0 + 16
                && Math.floor(node.z()) >= z0 && Math.floor(node.z()) < z0 + 16) {
            placed |= ring(level, random, (int) Math.floor(node.x()), (int) Math.floor(node.z()));
        }

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz;
                double s = lines.strength(x + 0.5, z + 0.5);
                if (s < 0.3) continue;
                BlockPos top = surface(level, x, z);
                if (top == null) continue;
                BlockPos ground = top.below();
                double roll = random.nextDouble();
                if (s > 0.6 && roll < 0.035 * s) {
                    level.setBlock(ground, AgarthaBlocks.SUN_INLAY.get().defaultBlockState(), 2);
                    placed = true;
                } else if (roll < 0.045 * s) {
                    crystal(level, random, top);
                    placed = true;
                } else if (roll < 0.20 * s && level.getBlockState(ground).is(BlockTags.DIRT)) {
                    BlockState flora = random.nextInt(3) == 0
                            ? AgarthaBlocks.GLOW_FUNGI.get().defaultBlockState()
                            : AgarthaBlocks.HEALING_HERBS.get().defaultBlockState();
                    if (flora.canSurvive(level, top)) {
                        level.setBlock(top, flora, 2);
                        placed = true;
                    }
                }
            }
        }
        return placed;
    }

    /** First air block above solid, dry ground; null on water or an unsuitable top. */
    private static BlockPos surface(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        BlockPos top = new BlockPos(x, y, z);
        if (y <= level.getMinY() + 1 || y >= level.getMaxY() - 8) return null;
        BlockState below = level.getBlockState(top.below());
        if (!below.getFluidState().isEmpty() || !below.isSolidRender()) return null;
        return level.getBlockState(top).isAir() ? top : null;
    }

    private static void crystal(WorldGenLevel level, RandomSource random, BlockPos top) {
        int h = 1 + random.nextInt(2);
        for (int i = 0; i < h; i++) {
            if (!level.getBlockState(top.above(i)).isAir()) return;
            level.setBlock(top.above(i), AgarthaBlocks.VRIL_CRYSTAL.get().defaultBlockState(), 2);
        }
    }

    /** Standing stones in a ring around a small Vril well: a crystal spire in a shallow pool. */
    private static boolean ring(WorldGenLevel level, RandomSource random, int cx, int cz) {
        BlockPos centre = surface(level, cx, cz);
        if (centre == null) return false;
        int stones = 8;
        double phase = random.nextDouble() * Math.PI;
        for (int i = 0; i < stones; i++) {
            double a = phase + i * Math.PI * 2 / stones;
            BlockPos base = surface(level, cx + (int) Math.round(Math.cos(a) * RING_RADIUS),
                    cz + (int) Math.round(Math.sin(a) * RING_RADIUS));
            if (base == null) continue;
            int h = 2 + random.nextInt(2);
            for (int y = -1; y < h; y++) {
                level.setBlock(base.above(y), AgarthaBlocks.MAW_STANDING_STONE.get().defaultBlockState(), 2);
            }
        }
        // The well: inlay rim, water ring, crystal spire.
        BlockPos floor = centre.below();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int d2 = dx * dx + dz * dz;
            if (d2 > 5) continue;
            BlockPos p = floor.offset(dx, 0, dz);
            if (d2 >= 4) level.setBlock(p, AgarthaBlocks.SUN_INLAY.get().defaultBlockState(), 2);
            else if (d2 > 0) {
                level.setBlock(p.below(), Blocks.CALCITE.defaultBlockState(), 2);
                level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
                for (int y = 1; y <= 3; y++) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        level.setBlock(floor, Blocks.CALCITE.defaultBlockState(), 2);
        for (int y = 0; y < 4; y++) level.setBlock(centre.above(y), AgarthaBlocks.VRIL_CRYSTAL.get().defaultBlockState(), 2);
        return true;
    }
}
