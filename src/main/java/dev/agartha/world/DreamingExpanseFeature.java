package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class DreamingExpanseFeature extends Feature<NoneFeatureConfiguration> {
    private record IslandProfile(
            int minRadius,
            int maxRadius,
            int minUnderside,
            int maxUnderside,
            int minCenterOffset,
            int maxCenterOffset,
            double topRelief,
            int terraceSteps
    ) {}

    private static final IslandProfile SMALL_ISLAND =
            new IslandProfile(5, 9, 5, 10, 8, 17, 2.5, 1);
    private static final IslandProfile MEDIUM_ISLAND =
            new IslandProfile(9, 15, 8, 15, 12, 25, 4.0, 2);
    private static final IslandProfile LANDMARK_ISLAND =
            new IslandProfile(16, 24, 12, 22, 18, 35, 6.0, 3);
    /** Columns looked at past the radius, for the uneven edge. */
    private static final int EDGE = 2;
    /** A feature may only build in its own chunk and the eight around it: 23 blocks each way from the middle. */
    private static final int MAX_ISLAND_RADIUS = 23 - EDGE;
    private static final ResourceKey<Biome> DREAMING_EXPANSE = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "dreaming_expanse")
    );

    public DreamingExpanseFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (!level.getBiome(origin).is(DREAMING_EXPANSE)) {
            return false;
        }

        IslandProfile profile = chooseProfile(context.random().nextInt(100));
        int radius = randomBetween(context.random(), profile.minRadius(), profile.maxRadius());
        int radiusX = Math.clamp(radius + context.random().nextInt(7) - 3, 5, MAX_ISLAND_RADIUS);
        int radiusZ = Math.clamp(radius + context.random().nextInt(7) - 3, 5, MAX_ISLAND_RADIUS);
        // A wide island moves toward the middle of its chunk, just far enough to fit.
        origin = new BlockPos(fitCentre(origin.getX(), radiusX), origin.getY(), fitCentre(origin.getZ(), radiusZ));
        int groundY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
        int undersideDepth = randomBetween(context.random(), profile.minUnderside(), profile.maxUnderside());
        int centerY = groundY + undersideDepth
                + randomBetween(context.random(), profile.minCenterOffset(), profile.maxCenterOffset());
        if (centerY + (int) Math.ceil(profile.topRelief()) + 2 >= level.getMaxBuildHeight()
                || centerY - undersideDepth <= level.getMinBuildHeight() + 1) {
            return false;
        }

        long shapeSeed = context.random().nextLong();
        BlockState floatingStone = AgarthaBlocks.FLOATING_STONE.get().defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState purpur = Blocks.PURPUR_BLOCK.defaultBlockState();
        boolean placed = false;
        int centerBottomY = centerY - undersideDepth
                - (int) Math.round(noise2D(origin.getX() * 0.34, origin.getZ() * 0.34, shapeSeed + 17L) * 2.0);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int originTopY = -1;
        int originBottomY = -1;
        for (int dx = -radiusX - EDGE; dx <= radiusX + EDGE; dx++) {
            for (int dz = -radiusZ - EDGE; dz <= radiusZ + EDGE; dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                double radial = Math.sqrt(
                        (double) dx * dx / (radiusX * radiusX)
                                + (double) dz * dz / (radiusZ * radiusZ)
                );
                double broadNoise = noise2D(x * 0.19, z * 0.19, shapeSeed);
                double detailNoise = noise2D(x * 0.43, z * 0.43, shapeSeed + 1L);
                double edgeRadius = 1.0 + broadNoise * 0.14 + detailNoise * 0.05;
                double shapeRadius = radial / edgeRadius;
                if (shapeRadius > 1.0) {
                    continue;
                }

                double surfaceNoise = broadNoise * 1.8 + detailNoise * 0.8;
                int terrace = profile.terraceSteps() == 0 ? 0
                        : (int) Math.round((1.0 - shapeRadius) * profile.terraceSteps());
                int topY = centerY + (int) Math.round(
                        profile.topRelief() * (1.0 - shapeRadius * shapeRadius) + surfaceNoise + terrace
                );
                double undersideNoise = noise2D(x * 0.34, z * 0.34, shapeSeed + 17L) * 2.0;
                int depth = Math.max(
                        1,
                        (int) Math.round(
                                (undersideDepth + undersideNoise)
                                        * Math.pow(1.0 - shapeRadius, 0.72)
                        )
                );
                int bottomY = centerY - depth;
                if (dx == 0 && dz == 0) {
                    originTopY = topY;
                    originBottomY = bottomY;
                }
                double materialNoise = noise2D(x * 0.25, z * 0.25, shapeSeed + 31L);
                for (int y = bottomY; y <= topY; y++) {
                    pos.set(x, y, z);
                    if (!isOpenExpanseAir(level, pos)) {
                        continue;
                    }
                    BlockState state = y == topY && materialNoise > 0.52
                            ? amethyst
                            : y == topY && materialNoise < -0.7
                                    ? purpur
                                    : floatingStone;
                    level.setBlock(pos, state, 2);
                    placed = true;
                }
            }
        }

        if (placed) {
            int waterfallTop = originTopY >= 0 ? originTopY : centerBottomY - 1;
            int islandBottom = originBottomY >= 0 ? originBottomY : centerBottomY;
            boolean clearColumn = true;
            for (int y = groundY; y < islandBottom; y++) {
                if (!isOpenExpanseAir(level, new BlockPos(origin.getX(), y, origin.getZ()))) {
                    clearColumn = false;
                    break;
                }
            }
            if (clearColumn) {
                BlockState waterfall = AgarthaBlocks.INVERTED_WATERFALL.get().defaultBlockState();
                for (int y = groundY; y <= waterfallTop; y++) {
                    level.setBlock(new BlockPos(origin.getX(), y, origin.getZ()), waterfall, 3);
                }
            }
        }
        Agartha.LOGGER.debug("[AgarthaDebug] dreaming_expanse at ({}, {}, {}) groundY={} centerY={} placed={}",
                origin.getX(), origin.getY(), origin.getZ(), groundY, centerY, placed);
        return placed;
    }

    /** The nearest centre in the same chunk from which the whole island stays in the 3×3 chunks around it. */
    static int fitCentre(int centre, int radius) {
        int chunkStart = centre & ~15;
        int reach = radius + EDGE;
        return Math.clamp(centre, chunkStart - 16 + reach, chunkStart + 31 - reach);
    }

    private static IslandProfile chooseProfile(int roll) {
        return roll < 62 ? SMALL_ISLAND : roll < 94 ? MEDIUM_ISLAND : LANDMARK_ISLAND;
    }

    private static int randomBetween(net.minecraft.util.RandomSource random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    private static double noise2D(double x, double z, long seed) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double xFade = smooth(x - x0);
        double zFade = smooth(z - z0);
        double near = lerp(hashNoise(x0, z0, seed), hashNoise(x0 + 1, z0, seed), xFade);
        double far = lerp(hashNoise(x0, z0 + 1, seed), hashNoise(x0 + 1, z0 + 1, seed), xFade);
        return lerp(near, far, zFade);
    }

    private static double hashNoise(int x, int z, long seed) {
        long value = seed ^ (long) x * 0x9E3779B97F4A7C15L ^ (long) z * 0xC2B2AE3D27D4EB4FL;
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        value ^= value >>> 31;
        return (value >>> 11) * (1.0 / (1L << 53)) * 2.0 - 1.0;
    }

    private static double smooth(double value) {
        return value * value * (3.0 - 2.0 * value);
    }

    private static double lerp(double from, double to, double amount) {
        return from + (to - from) * amount;
    }

    private static boolean isOpenExpanseAir(WorldGenLevel level, BlockPos pos) {
        // The origin column is already validated as dreaming_expanse in the same chunk; the
        // floating island only fills air within the footprint, so the per-position getBiome is
        // dropped (it is unsafe for adjacent chunks during the FEATURES step).
        return level.isEmptyBlock(pos)
                && level.getFluidState(pos).isEmpty();
    }
}
