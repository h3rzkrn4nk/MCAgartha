package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.world.structure.VaelSiteStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.biome.Biome;

public final class EmberSurfaceVentFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SEA_LEVEL = 105;
    private static final TagKey<Biome> VOLCANIC_TAG = TagKey.create(
            Registries.BIOME,
            Identifier.fromNamespaceAndPath("agartha", "volcanic")
    );

    public EmberSurfaceVentFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int centerX = origin.getX();
        int centerZ = origin.getZ();
        int centerY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, centerX, centerZ) - 1;
        if (centerY <= SEA_LEVEL + 6
                || !level.getFluidState(new BlockPos(centerX,centerY,centerZ)).isEmpty()
                || level.getBlockEntity(new BlockPos(centerX,centerY,centerZ)) != null
                || !level.getBiome(new BlockPos(centerX, centerY, centerZ)).is(VOLCANIC_TAG)) {
            return false;
        }
        // A vent can reach ten blocks into a neighbouring chunk that has already placed its settlement.
        if (level instanceof WorldGenRegion region && VaelSiteStructure.touchesClearing(
                region.getLevel().structureManager().forWorldGenRegion(region), region.getCenter(), origin)) {
            return false;
        }
        Agartha.LOGGER.debug("[AgarthaDebug] ember_surface_vent at ({}, {}, {}) surfaceY={}",
                centerX, centerY, centerZ, centerY + 1);

        return context.random().nextInt(3) == 0
                ? placeLavaLake(level, context.random(), centerX, centerZ, centerY)
                : placeLavaRiver(level, context.random(), centerX, centerZ, centerY);
    }

    private static boolean placeLavaLake(
            WorldGenLevel level,
            RandomSource random,
            int centerX,
            int centerZ,
            int centerY
    ) {
        int radius = 5 + random.nextInt(4);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placedLava = false;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int distanceSquared = dx * dx + dz * dz;
                if (distanceSquared > radius * radius) {
                    continue;
                }
                int x = centerX + dx;
                int z = centerZ + dz;
                int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                if (!isValidEmberSurface(level, x, z, surfaceY, centerY)) {
                    continue;
                }

                int depth = distanceSquared <= radius * radius / 2 ? 3 : 2;
                int lavaY = surfaceY - depth + 1;
                for (int y = surfaceY; y > lavaY; y--) {
                    pos.set(x, y, z);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
                pos.set(x, lavaY, z);
                level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2);
                level.scheduleTick(pos.immutable(), net.minecraft.world.level.material.Fluids.LAVA, 1);
                // Bushes and flowers already stand here: they go with their ground.
                VegetationGround.clearUnsupported(level, x, z, surfaceY + 1, surfaceY + 3);
                placedLava = true;
            }
        }
        return placedLava;
    }

    private static boolean placeLavaRiver(
            WorldGenLevel level,
            RandomSource random,
            int centerX,
            int centerZ,
            int centerY
    ) {
        boolean alongX = random.nextBoolean();
        int halfLength = 8 + random.nextInt(3);
        int halfWidth = 1 + random.nextInt(2);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placedLava = false;

        for (int step = -halfLength; step <= halfLength; step++) {
            int drift = (int) Math.round(Math.sin(step * 0.4) * 2.0);
            for (int lateral = -halfWidth; lateral <= halfWidth; lateral++) {
                if (Math.abs(lateral) == halfWidth && random.nextBoolean()) {
                    continue;
                }
                int x = alongX ? centerX + step : centerX + drift + lateral;
                int z = alongX ? centerZ + drift + lateral : centerZ + step;
                int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                if (!isValidEmberSurface(level, x, z, surfaceY, centerY)) {
                    continue;
                }

                int depth = lateral == 0 ? 2 : 1;
                int lavaY = surfaceY - depth + 1;
                for (int y = surfaceY; y > lavaY; y--) {
                    pos.set(x, y, z);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
                pos.set(x, lavaY, z);
                level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2);
                level.scheduleTick(pos.immutable(), net.minecraft.world.level.material.Fluids.LAVA, 1);
                // Bushes and flowers already stand here: they go with their ground.
                VegetationGround.clearUnsupported(level, x, z, surfaceY + 1, surfaceY + 3);
                placedLava = true;
            }
        }
        return placedLava;
    }

    private static boolean isValidEmberSurface(
            WorldGenLevel level,
            int x,
            int z,
            int surfaceY,
            int centerY
    ) {
        // Surface-height continuity replaces the cross-column getBiome, which is unsafe for a
        // footprint that reaches adjacent chunks during the FEATURES step. The origin column is
        // already validated as volcanic in the same chunk.
        // The worldgen heightmap keeps the original ground, so an earlier vent's pit or a tree
        // standing here only shows in the blocks themselves: dig neither again.
        BlockPos ground = new BlockPos(x, surfaceY, z);
        return surfaceY > SEA_LEVEL + 6
                && level.getBlockState(ground).isFaceSturdy(level, ground, net.minecraft.core.Direction.UP)
                && !VegetationGround.isCanopy(level.getBlockState(ground.above()))
                && level.getFluidState(new BlockPos(x,surfaceY,z)).isEmpty()
                && level.getBlockEntity(new BlockPos(x,surfaceY,z)) == null
                && Math.abs(surfaceY - centerY) <= 4;
    }
}
