package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class ShallowOceanFillFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SHALLOW_SEA_LEVEL = 105;
    private static final int DEEP_OCEAN_SEA_LEVEL = 105;
    private static final int ICY_SEA_LEVEL = 105;
    private static final ResourceKey<Biome> DREAMING_OCEAN = ResourceKey.create(
            Registries.BIOME, ResourceLocation.fromNamespaceAndPath("agartha", "dreaming_ocean"));
    private static final ResourceKey<Biome> SUNLIT_SHALLOWS = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "sunlit_shallows")
    );
    private static final ResourceKey<Biome> REEFSTRAND = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "reefstrand")
    );
    private static final ResourceKey<Biome> DEEP_OCEAN = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "deep_ocean")
    );
    private static final ResourceKey<Biome> WARM_OCEAN = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "warm_ocean")
    );
    private static final ResourceKey<Biome> KELP_FOREST = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "kelp_forest")
    );
    private static final ResourceKey<Biome> OCEAN_SHELF = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "ocean_shelf")
    );
    private static final ResourceKey<Biome> CORAL_REEF = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "coral_reef")
    );
    private static final ResourceKey<Biome> ICY_SEAS = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "icy_seas")
    );
    private static final ResourceKey<Biome> STONY_SHORE = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "stony_shore")
    );

    /** Coastal land biomes whose sea side lies below sea level: cliff feet are dug to
     *  ~Y99, and the aquifer only floods with sea water where the surface is well below
     *  sea level, so without this the foot of a cliff was a dry pit beside the sea. */
    private static final java.util.Set<String> COAST_LAND = java.util.Set.of(
            "cliffs", "snowy_cliffs", "volcanic_cliffs", "tropics_cliffs", "snowy_beach", "tropics_beach", "volcanic_beach");

    public ShallowOceanFillFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int chunkMinX = origin.getX() & ~15;
        int chunkMinZ = origin.getZ() & ~15;
        boolean filled = false;

        for (int x = chunkMinX; x < chunkMinX + 16; x++) {
            for (int z = chunkMinZ; z < chunkMinZ + 16; z++) {
                BlockPos biomePos = new BlockPos(x, Math.min(DEEP_OCEAN_SEA_LEVEL, level.getMaxBuildHeight() - 1), z);
                var biome = level.getBiome(biomePos);
                int seaLevel;
                if (biome.is(DEEP_OCEAN) || biome.is(WARM_OCEAN) || biome.is(KELP_FOREST) || biome.is(OCEAN_SHELF) || biome.is(DREAMING_OCEAN)) {
                    seaLevel = DEEP_OCEAN_SEA_LEVEL;
                } else if (biome.is(SUNLIT_SHALLOWS) || biome.is(REEFSTRAND) || biome.is(CORAL_REEF) || biome.is(STONY_SHORE)) {
                    seaLevel = SHALLOW_SEA_LEVEL;
                } else if (biome.is(ICY_SEAS)) {
                    seaLevel = ICY_SEA_LEVEL;
                } else {
                    // Every other biome: shore flats and dips whose ground lies below sea level
                    // (the coastal shelf sits at Y 103-104 over wide areas) stay dry otherwise,
                    // because the aquifer only floods well below sea level. Coast land also
                    // scans under the cliff overhang lip, which roofs the foot; elsewhere only
                    // columns open to the sky are filled. Caves need 15 blocks of cover, so open
                    // air at sea level is surface air.
                    boolean coastLand = biome.unwrapKey().map(k -> k.location().getNamespace().equals("agartha")
                            && COAST_LAND.contains(k.location().getPath())).orElse(false);
                    if (!coastLand && level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) > SHALLOW_SEA_LEVEL - 1) continue;
                    BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos(x, SHALLOW_SEA_LEVEL - 1, z);
                    while (scan.getY() > level.getMinBuildHeight() + 1 && level.isEmptyBlock(scan)) {
                        level.setBlock(scan, Blocks.WATER.defaultBlockState(), 2);
                        filled = true;
                        scan.move(0, -1, 0);
                    }
                    continue;
                }

                int oceanFloorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                if (oceanFloorY <= level.getMinBuildHeight() + 1 || oceanFloorY > seaLevel) {
                    continue;
                }

                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, oceanFloorY, z);
                if (biome.is(DEEP_OCEAN) || biome.is(WARM_OCEAN) || biome.is(KELP_FOREST) || biome.is(OCEAN_SHELF) || biome.is(DREAMING_OCEAN)) {
                    var seabed = AgarthaBlocks.VAEL_STONE.get().defaultBlockState();
                    for (int y = level.getMinBuildHeight() + 1; y < oceanFloorY; y++) {
                        pos.setY(y);
                        if (level.isEmptyBlock(pos) || !level.getFluidState(pos).isEmpty()) {
                            level.setBlock(pos, seabed, 2);
                            filled = true;
                        }
                    }
                }

                for (int y = oceanFloorY; y < seaLevel; y++) {
                    pos.setY(y);
                    if (level.isEmptyBlock(pos)) {
                        level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                        filled = true;
                    }
                }
            }
        }
        WorldgenFluids.activate(level, chunkMinX, level.getMinBuildHeight()+1, chunkMinZ,
                chunkMinX+15, SHALLOW_SEA_LEVEL-1, chunkMinZ+15);
        return filled;
    }
}
