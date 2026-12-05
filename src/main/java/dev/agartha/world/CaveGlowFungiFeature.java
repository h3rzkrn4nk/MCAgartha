package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class CaveGlowFungiFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<Biome> AZURE_CAVERNS = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "azure_caverns")
    );
    private static final ResourceKey<Biome> UNDERSTORY = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "understory")
    );

    public CaveGlowFungiFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        // The origin column is validated in the same chunk (safe); the +-8 block search stays
        // within the contiguous cave biome, so the per-position getBiome is dropped (it is
        // unsafe for adjacent chunks during the FEATURES step).
        var originBiome = level.getBiome(origin);
        if (!originBiome.is(AZURE_CAVERNS) && !originBiome.is(UNDERSTORY)) {
            return false;
        }
        var random = context.random();
        BlockState fungi = AgarthaBlocks.GLOW_FUNGI.get().defaultBlockState();
        boolean placed = false;

        for (int attempt = 0; attempt < 20; attempt++) {
            int x = origin.getX() + random.nextInt(16) - 8;
            int z = origin.getZ() + random.nextInt(16) - 8;
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            int startY = Math.min(surfaceY - 5, origin.getY() + random.nextInt(25) - 12);

            for (int offset = 0; offset <= 12; offset++) {
                int y = startY - offset;
                if (y <= level.getMinBuildHeight() + 1) {
                    break;
                }

                BlockPos pos = new BlockPos(x, y, z);
                BlockPos floor = pos.below();
                if (!level.isEmptyBlock(pos)
                        || !level.isEmptyBlock(pos.above())
                        || !level.getFluidState(pos).isEmpty()
                        || level.getFluidState(floor).is(FluidTags.WATER)
                        || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                        || !fungi.canSurvive(level, pos)) {
                    continue;
                }

                if (level.setBlock(pos, fungi, 2)) {
                    placed = true;
                }
                break;
            }
        }
        return placed;
    }
}
