package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Fill density-carved surface channels before vegetation. Own chunk only; never
 * carve here, touch caves, or raise water above the shared ocean waterline.
 */
public final class LowlandWaterFeature extends Feature<NoneFeatureConfiguration> {
    private static final int WATERLINE = 105; // first air block; vanilla water occupies Y <= 104
    private static final TagKey<Biome> COMPATIBLE = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "has_surface_water"));

    public LowlandWaterFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        int startX = context.origin().getX() & ~15;
        int startZ = context.origin().getZ() & ~15;
        boolean placed = false;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
                pos.set(x, WATERLINE, z);
                if (!level.getBiome(pos).is(COMPATIBLE)) continue;
                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                if (floor < WATERLINE - 6 || floor >= WATERLINE) continue;
                pos.setY(floor - 1);
                if (!level.getBlockState(pos).isFaceSturdy(level,pos,net.minecraft.core.Direction.UP)) continue;
                boolean wetland = level.getBiome(pos).is(ResourceLocation.fromNamespaceAndPath("agartha", "sadistic_swamp"));
                // Seal the river bed; the density roof guard keeps cave chambers below it.
                boolean sandy = level.getBiome(pos).is(ResourceLocation.fromNamespaceAndPath("agartha", "tropics"));
                level.setBlock(pos, wetland ? Blocks.MUD.defaultBlockState()
                        : sandy ? Blocks.SAND.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                for (int y = floor; y < WATERLINE; y++) {
                    pos.setY(y);
                    if (level.isEmptyBlock(pos)) {
                        level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                        placed = true;
                    }
                }
            }
        }
        if (placed) WorldgenFluids.activate(level, startX, WATERLINE-6, startZ,
                startX+15, WATERLINE-1, startZ+15);
        return placed;
    }
}
