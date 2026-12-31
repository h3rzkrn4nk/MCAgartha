package dev.agartha.world.feature;

import dev.agartha.validation.FeatureEvidence;
import dev.agartha.world.HotSpringShape;
import dev.agartha.world.VegetationGround;
import dev.agartha.world.WorldgenFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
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
 * A small lake in the Tropics, at the height of the land around it: an irregular outline ({@link HotSpringShape}), beaches, a
 * sandy floor, and banks that rise or fall by a block a step. The ground is looked over first: a lake is dug whole or not at all.
 */
public final class TropicalLakeFeature extends Feature<NoneFeatureConfiguration> {
    /** Spots of the chunk that are tried until one is level enough. */
    private static final int TRIES = 8;
    /** The water's farthest reach from the middle and the width of the graded banks. The middle keeps 4 blocks from the chunk's edge, and a
     * feature may write one chunk beyond its own: 20 blocks at most. */
    private static final int REACH = 13, BANK = 4;
    /** How far the ground at the water's edge may lie above and below the shore. */
    private static final int CUT = 4, FILL = 2, SIZE = REACH + BANK + 2;
    /** Lowest shore: beaches and river mouths have water enough. */
    private static final int LOWEST = 108;

    public TropicalLakeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        int chunkX = context.origin().getX() & ~15, chunkZ = context.origin().getZ() & ~15;
        RandomSource random = context.random();
        HotSpringShape shape = HotSpringShape.create(random, random.nextInt(3) > 0, 2 + random.nextInt(3), REACH);
        int[][] away = distances(shape, SIZE);
        for (int i = 0; i < TRIES; i++) {
            if (dig(context.level(), random, shape, away, chunkX + 4 + random.nextInt(8), chunkZ + 4 + random.nextInt(8))) {
                FeatureEvidence.record("tropical_lake", true);
                return true;
            }
        }
        FeatureEvidence.record("tropical_lake", false);
        return false;
    }

    private static boolean dig(WorldGenLevel level, RandomSource random, HotSpringShape shape, int[][] away, int cx, int cz) {
        if (!level.getBiome(new BlockPos(cx, ground(level, cx, cz), cz)).is(ResourceLocation.fromNamespaceAndPath("agartha", "tropics"))) return reject("biome");
        int size = SIZE;
        // The shore lies as low as the lower ground round the water, so that little has to be built up.
        int[] rim = new int[4 * size * size + 4 * size + 1];
        int count = 0, lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        for (int dx = -size; dx <= size; dx++) for (int dz = -size; dz <= size; dz++) {
            int far = away[dx + size][dz + size];
            if (far > 1) continue;
            int y = ground(level, cx + dx, cz + dz);
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
            if (far == 1) rim[count++] = y;
        }
        java.util.Arrays.sort(rim, 0, count);
        int shore = rim[count / 4];
        if (shore < LOWEST) return reject("low");
        if (highest - shore > CUT || shore - lowest > FILL) return reject("uneven");
        for (int dx = -size; dx <= size; dx += size) for (int dz = -size; dz <= size; dz += size)
            if (!level.getChunk(cx + dx >> 4, cz + dz >> 4).getAllReferences().isEmpty()) return reject("site");
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -size; dx <= size; dx++) for (int dz = -size; dz <= size; dz++) {
            int far = away[dx + size][dz + size];
            if (far > BANK + 1) continue;
            int y = ground(level, cx + dx, cz + dz), bottom = far <= 1 ? shore - shape.maxDepth - 2 : Math.min(y, shore) - 1;
            for (int at = bottom; at <= Math.max(y, shore) + 1; at++) {
                BlockState state = level.getBlockState(pos.set(cx + dx, at, cz + dz));
                // Trees, sites, water and caves of a neighbouring chunk.
                if (!state.getFluidState().isEmpty() || at <= y && !soil(state) || at > y && !state.canBeReplaced() && !plant(level, pos, state))
                    return reject(!state.getFluidState().isEmpty() ? "water" : at > y ? "tree" : "ground");
            }
        }

        double turn = random.nextDouble() * Math.PI * 2;
        for (int dx = -size; dx <= size; dx++) for (int dz = -size; dz <= size; dz++) {
            int far = away[dx + size][dz + size], x = cx + dx, z = cz + dz;
            if (far > BANK) continue;
            int old = ground(level, x, z);
            if (far == 0) {
                int floor = shore - 1 - shape.depth(dx, dz);
                for (int y = Math.max(old, shore); y >= shore; y--) level.setBlock(pos.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                for (int y = shore - 1; y > floor; y--) level.setBlock(pos.set(x, y, z), Blocks.WATER.defaultBlockState(), 2);
                level.setBlock(pos.set(x, floor, z), floor(random, shape.depth(dx, dz)), 2);
                level.setBlock(pos.set(x, floor - 1, z), Blocks.SANDSTONE.defaultBlockState(), 2);
                decorate(level, random, pos.set(x, shore - 1, z), shape.depth(dx, dz));
            } else {
                // The shore itself lies level round the water; behind it the bank may climb or fall a block a step.
                int top = Math.clamp(old, shore - (far - 1), shore + (far - 1));
                boolean sand = far <= beach(Math.atan2(dz, dx), turn) + random.nextDouble() * 0.6;
                BlockState cover = level.getBlockState(pos.set(x, old, z));
                if (top == old && !sand) continue;
                for (int y = old; y > top; y--) level.setBlock(pos.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                for (int y = old; y < top; y++) level.setBlock(pos.set(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
                // Sand stands on something that holds it.
                level.setBlock(pos.set(x, top - 1, z), sand ? Blocks.SANDSTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(pos.set(x, top, z), sand ? Blocks.SAND.defaultBlockState() : cover, 2);
            }
            VegetationGround.clearUnsupported(level, x, z, Math.min(old, shore) + 1, Math.max(old, shore + BANK) + 3);
        }
        int[] water = shape.waterBounds();
        WorldgenFluids.activate(level, cx + water[0], shore - 1 - shape.maxDepth, cz + water[1], cx + water[2], shore - 1, cz + water[3]);
        return true;
    }

    private static boolean reject(String reason) {
        FeatureEvidence.record("tropical_lake_reject/" + reason, false);
        return false;
    }

    /** Every column's steps from the water, counted round corners as well: 0 in it, 1 at its edge. */
    private static int[][] distances(HotSpringShape shape, int size) {
        int[][] away = new int[2 * size + 1][2 * size + 1];
        for (int dx = -size; dx <= size; dx++) for (int dz = -size; dz <= size; dz++) {
            int best = shape.water(dx, dz) ? 0 : BANK + 2;
            for (int ox = -BANK - 1; ox <= BANK + 1 && best > 0; ox++) for (int oz = -BANK - 1; oz <= BANK + 1; oz++) {
                if (!shape.water(dx + ox, dz + oz)) continue;
                int near = Math.max(Math.abs(ox), Math.abs(oz));
                best = Math.min(best, near == 1 ? 1 : (int) Math.ceil(Math.hypot(ox, oz)));
            }
            away[dx + size][dz + size] = best;
        }
        return away;
    }

    /** How many blocks wide the sand lies in a direction: a beach on one or two sides, and grass down to the water elsewhere. */
    private static double beach(double angle, double turn) {
        return 1.1 + 1.4 * Math.sin(angle + turn) + 0.8 * Math.sin(2 * angle + 3 * turn);
    }

    /** The highest block of the ground as the terrain left it. */
    private static int ground(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
    }

    /** Earth, stone or ore: whatever fills its block and is no tree. Built things are ruled out by the sites' own chunks. */
    private static boolean soil(BlockState state) {
        return state.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES);
    }

    private static boolean plant(WorldGenLevel level, BlockPos pos, BlockState state) {
        return state.getCollisionShape(level, pos).isEmpty();
    }

    private static BlockState floor(RandomSource random, int depth) {
        int roll = random.nextInt(10);
        return (depth > 1 && roll == 0 ? Blocks.CLAY : roll == 1 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState();
    }

    /** Lily pads near the shore, seagrass farther in. */
    private static void decorate(WorldGenLevel level, RandomSource random, BlockPos.MutableBlockPos surface, int depth) {
        if (depth <= 2 && random.nextInt(9) == 0) level.setBlock(surface.above(), Blocks.LILY_PAD.defaultBlockState(), 2);
        else if (depth >= 2 && random.nextInt(4) == 0) level.setBlock(surface.below(depth - 1), Blocks.SEAGRASS.defaultBlockState(), 2);
    }
}
