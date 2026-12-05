package dev.agartha.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.BlobFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Vanilla blob crown with one block-state read per candidate leaf. */
public final class DuskwoodFoliagePlacer extends BlobFoliagePlacer {
    public static final DeferredRegister<FoliagePlacerType<?>> PLACERS =
            DeferredRegister.create(Registries.FOLIAGE_PLACER_TYPE, "agartha");
    private static final MapCodec<DuskwoodFoliagePlacer> CODEC = RecordCodecBuilder.mapCodec(
            instance -> blobParts(instance).apply(instance, DuskwoodFoliagePlacer::new));
    private static final DeferredHolder<FoliagePlacerType<?>, FoliagePlacerType<DuskwoodFoliagePlacer>> TYPE =
            PLACERS.register("duskwood_blob", () -> new FoliagePlacerType<>(CODEC));

    private DuskwoodFoliagePlacer(IntProvider radius, IntProvider offset, int height) {
        super(radius, offset, height);
    }

    @Override
    protected FoliagePlacerType<?> type() {
        return TYPE.get();
    }

    @Override
    protected void placeLeavesRow(LevelSimulatedReader level, FoliageSetter setter, RandomSource random,
            TreeConfiguration config, BlockPos origin, int radius, int y, boolean doubleTrunk) {
        if (!(level instanceof WorldGenRegion region)) {
            super.placeLeavesRow(level, setter, random, config, origin, radius, y, doubleTrunk);
            return;
        }

        int end = radius + (doubleTrunk ? 1 : 0);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        ChunkAccess chunk = null;
        for (int dx = -radius; dx <= end; dx++) {
            for (int dz = -radius; dz <= end; dz++) {
                if (shouldSkipLocationSigned(random, dx, y, dz, radius, doubleTrunk)) continue;
                pos.setWithOffset(origin, dx, y, dz);
                int cx = pos.getX() >> 4;
                int cz = pos.getZ() >> 4;
                if (chunk == null || chunk.getPos().x != cx || chunk.getPos().z != cz) {
                    chunk = region.getChunk(cx, cz);
                }
                BlockState previous = chunk.getBlockState(pos);
                if ((previous.hasProperty(BlockStateProperties.PERSISTENT)
                    && previous.getValue(BlockStateProperties.PERSISTENT))
                        || !(previous.isAir() || previous.is(BlockTags.REPLACEABLE_BY_TREES))) continue;

                BlockState leaf = config.foliageProvider.getState(random, pos);
                if (leaf.hasProperty(BlockStateProperties.WATERLOGGED)) {
                    leaf = leaf.setValue(BlockStateProperties.WATERLOGGED,
                            previous.getFluidState().isSourceOfType(Fluids.WATER));
                }
                setter.set(pos, leaf);
            }
        }
    }
}
