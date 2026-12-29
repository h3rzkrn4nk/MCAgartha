package dev.agartha.world;

import dev.agartha.Agartha;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Lava for terrain volcano cones ({@link VolcanoConeDensity}): a crater lake and the lava
 *  flows that spill from it down every breach channel.
 *
 * <p>The cone, its rim notches and the channels are terrain, so they are continuous across
 * chunks. This feature runs once per chunk (lakes step, before vegetation) and writes only
 * its own chunk's columns, so flows are seamless without cross-chunk writes: every channel
 * column gets lava in its bed and a blackstone/magma levee on its banks. The chunk holding
 * the cone centre also fills the crater: the lake surface sits at the lowest bounding
 * column, which is the notch at the head of a channel, so the lake visibly drains into it.
 * Lava is still (no scheduled ticks): flows are static stepped streams, not spreading fluid.
 */
public final class VolcanoCalderaFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<NormalNoise.NoiseParameters> JITTER = ResourceKey.create(
            Registries.NOISE, ResourceLocation.fromNamespaceAndPath("agartha", "volcano_jitter"));
    /** Channel depth that gets lava; shallower parts of the channel become levees. */
    private static final double LAVA_DEPTH = 1.2, LEVEE_DEPTH = 0.35;

    public VolcanoCalderaFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** The volcano cones of {@code level}'s terrain, or null if it has none. */
    public static VolcanoConeDensity cones(net.minecraft.server.level.ServerLevel level) {
        return VolcanoConeDensity.forNoise(level.getChunkSource().randomState().getOrCreateNoise(JITTER));
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        NormalNoise noise = level.getLevel().getChunkSource().randomState().getOrCreateNoise(JITTER);
        VolcanoConeDensity cones = VolcanoConeDensity.forNoise(noise);
        if (cones == null) return false;
        int minX = origin.getX() & ~15, minZ = origin.getZ() & ~15;
        if (cones.coneNear(minX + 8, minZ + 8) == null && cones.conesAround(minX + 8, minZ + 8, 1).stream()
                .noneMatch(c -> Math.hypot(c.x() - minX - 8, c.z() - minZ - 8) < c.radius() + 12)) {
            return false;
        }
        boolean placed = placeFlows(level, cones, minX, minZ, context.random());
        placed |= placeFlowEnds(level, cones, minX, minZ, context.random());
        VolcanoConeDensity.Cone cone = cones.coneNear(minX + 8, minZ + 8);
        for (var c : cones.conesAround(minX + 8, minZ + 8, 1)) {
            if (((int) Math.floor(c.x()) & ~15) == minX && ((int) Math.floor(c.z()) & ~15) == minZ) cone = c;
        }
        if (cone != null && ((int) Math.floor(cone.x()) & ~15) == minX && ((int) Math.floor(cone.z()) & ~15) == minZ) {
            placed |= placeCrater(level, cone, context.random());
        }
        return placed;
    }

    /** Lava along breach channels in this chunk's columns (outside the crater lake). */
    private static boolean placeFlows(WorldGenLevel level, VolcanoConeDensity cones, int minX, int minZ, RandomSource random) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int x = minX; x < minX + 16; x++) for (int z = minZ; z < minZ + 16; z++) {
            VolcanoConeDensity.Cone c = cones.coneNear(x, z);
            if (c == null) continue;
            double depth = cones.lavaDepth(c, x, z);
            if (depth < LEVEE_DEPTH) continue;
            double d = Math.hypot(x - c.x(), z - c.z());
            // Same disc as the lake, so the first channel column (the notch) joins the lake.
            int ox = x - (int) Math.floor(c.x()), oz = z - (int) Math.floor(c.z()), inner = lakeRadius(c);
            if (ox * ox + oz * oz <= inner * inner || d > VolcanoConeDensity.FLOW_END * c.radius()) continue;
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            pos.set(x, top, z);
            BlockState host = level.getBlockState(pos);
            if (host.isAir() || !host.getFluidState().isEmpty() || host.hasBlockEntity()) continue;
            if (depth < LAVA_DEPTH) {
                // Levee: a dark crust lining the stream.
                level.setBlock(pos, random.nextInt(5) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState()
                        : Blocks.BLACKSTONE.defaultBlockState(), 2);
                VegetationGround.clearUnsupported(level, x, z, top + 1, top + 3);
                continue;
            }
            level.setBlock(pos.set(x, top - 1, z), random.nextInt(3) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState()
                    : Blocks.BASALT.defaultBlockState(), 2);
            level.setBlock(pos.set(x, top, z), Blocks.LAVA.defaultBlockState(), 2);
            pos.set(x, top + 1, z);
            if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            VegetationGround.clearUnsupported(level, x, z, top + 2, top + 4);
            placed = true;
        }
        return placed;
    }

    /** A small lava pool where each flow ends, ringed by a blackstone and magma crust, so
     *  a stream spreads into a pool instead of stopping dead at the end of its channel. */
    private static boolean placeFlowEnds(WorldGenLevel level, VolcanoConeDensity cones, int minX, int minZ, RandomSource random) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (var c : cones.conesAround(minX + 8, minZ + 8, 1)) {
            for (int i = 0; i < c.breaches().length; i++) {
                double[] end = cones.breachPoint(c, i, c.flowEnds()[i] - 1.5);
                double r = 2.2 + 1.3 * ((i * 0.37 + c.phase()) % 1.0), ring = r + 1.2;
                if (end[0] + ring < minX || end[0] - ring >= minX + 16 || end[1] + ring < minZ || end[1] - ring >= minZ + 16) continue;
                for (int x = minX; x < minX + 16; x++) for (int z = minZ; z < minZ + 16; z++) {
                    double d = Math.hypot(x + 0.5 - end[0], z + 0.5 - end[1]);
                    if (d > ring) continue;
                    int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                    pos.set(x, top, z);
                    BlockState host = level.getBlockState(pos);
                    if (host.isAir() || !host.getFluidState().isEmpty() || host.hasBlockEntity()) continue;
                    if (!level.getFluidState(pos.above()).isEmpty()) continue;
                    if (d > r) {
                        level.setBlock(pos, random.nextInt(4) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                : Blocks.BLACKSTONE.defaultBlockState(), 2);
                        VegetationGround.clearUnsupported(level, x, z, top + 1, top + 3);
                        continue;
                    }
                    // Only where the pool is contained: every horizontal neighbour is at least as high.
                    boolean sealed = true;
                    for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        if (level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x + dir.getStepX(), z + dir.getStepZ()) - 1 < top) sealed = false;
                    }
                    if (!sealed) {
                        level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
                        VegetationGround.clearUnsupported(level, x, z, top + 1, top + 3);
                        continue;
                    }
                    level.setBlock(pos.set(x, top - 1, z), Blocks.BASALT.defaultBlockState(), 2);
                    level.setBlock(pos.set(x, top, z), Blocks.LAVA.defaultBlockState(), 2);
                    pos.set(x, top + 1, z);
                    if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    VegetationGround.clearUnsupported(level, x, z, top + 2, top + 4);
                    placed = true;
                }
            }
        }
        return placed;
    }

    private static int lakeRadius(VolcanoConeDensity.Cone c) {
        return Math.max(2, (int) Math.floor(c.craterRadius()) - 1);
    }

    /** Crater lake; its surface is the lowest bounding column (a breach notch). */
    private static boolean placeCrater(WorldGenLevel level, VolcanoConeDensity.Cone cone, RandomSource random) {
        int centerX = (int) Math.floor(cone.x()), centerZ = (int) Math.floor(cone.z());
        int centerTop = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, centerX, centerZ) - 1;
        int inner = lakeRadius(cone);
        Set<Long> lake = new HashSet<>();
        for (int dx = -inner; dx <= inner; dx++) for (int dz = -inner; dz <= inner; dz++) {
            if (dx * dx + dz * dz <= inner * inner) lake.add(BlockPos.asLong(centerX + dx, 0, centerZ + dz));
        }
        // Every bounding column top is at or above the lava surface, so the lake is sealed
        // except where it meets the lava already lying in a channel head at the same level.
        int seal = Integer.MAX_VALUE;
        for (long packed : lake) {
            int x = BlockPos.getX(packed), z = BlockPos.getZ(packed);
            for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
                if (lake.contains(BlockPos.asLong(x + ox, 0, z + oz))) continue;
                seal = Math.min(seal, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x + ox, z + oz) - 1);
            }
        }
        int lavaY = seal;
        if (lavaY <= centerTop || lavaY >= level.getMaxBuildHeight() - 2) return false;
        Agartha.LOGGER.debug("[AgarthaDebug] volcano crater at ({}, {}) floor={} lava={} breaches={}",
                centerX, centerZ, centerTop, lavaY, cone.breaches().length);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (long packed : lake) {
            int x = BlockPos.getX(packed), z = BlockPos.getZ(packed);
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            if (floor >= lavaY) continue;
            level.setBlock(pos.set(x, floor, z), random.nextInt(4) == 0
                    ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState(), 2);
            for (int y = floor + 1; y <= lavaY; y++) {
                pos.set(x, y, z);
                // Lava also replaces plants a neighbouring chunk already grew into the crater.
                BlockState there = level.getBlockState(pos);
                if (!there.isAir() && !there.canBeReplaced() && !(there.getBlock() instanceof BushBlock)) continue;
                level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2);
                placed = true;
            }
            VegetationGround.clearUnsupported(level, x, z, lavaY + 1, lavaY + 3);
        }
        // Scorched crater walls: a ring of blackstone, basalt and magma above the lake.
        int wall = (int) Math.ceil(cone.craterRadius()) + 3;
        for (int dx = -wall; dx <= wall; dx++) for (int dz = -wall; dz <= wall; dz++) {
            int d2 = dx * dx + dz * dz;
            if (d2 > wall * wall || lake.contains(BlockPos.asLong(centerX + dx, 0, centerZ + dz))) continue;
            int x = centerX + dx, z = centerZ + dz;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
            pos.set(x, top, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) continue;
            int roll = random.nextInt(10);
            level.setBlock(pos, roll < 4 ? Blocks.BLACKSTONE.defaultBlockState()
                    : roll < 8 ? Blocks.BASALT.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
            VegetationGround.clearUnsupported(level, x, z, top + 1, top + 3);
        }
        return placed;
    }
}
