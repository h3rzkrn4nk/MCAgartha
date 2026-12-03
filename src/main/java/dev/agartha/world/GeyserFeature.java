package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Reuses the spring's complete inland footprint preflight and sealed pool shell. */
public final class GeyserFeature extends HotSpringPoolFeature {
    public GeyserFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) { super(codec); }

    /** The pool preflight needs near-flat ground for the whole basin, which rolling
     *  Hot Springs terrain rarely offers at one random point: try a few spots nearby. */
    @Override public boolean place(net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (super.place(context)) return true;
        var random = context.random();
        var origin = context.origin();
        for (int i = 0; i < 5; i++) {
            int x = (origin.getX() & ~15) + random.nextInt(16), z = (origin.getZ() & ~15) + random.nextInt(16);
            BlockPos at = new BlockPos(x, origin.getY(), z);
            if (super.place(new net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<>(context.topFeature(),
                    context.level(), context.chunkGenerator(), random, at, context.config()))) return true;
        }
        return false;
    }

    @Override protected int extraRadius(net.minecraft.util.RandomSource random) { return random.nextInt(3); }

    @Override protected void finishPool(WorldGenLevel level, BlockPos floor) {
        var vent = AgarthaBlocks.GEYSER_VENT.get();
        level.setBlock(floor, vent.defaultBlockState(), 2);
        // WorldGenRegion does not invoke Block.onPlace; persist the first tick explicitly.
        level.scheduleTick(floor, vent, 20);
    }
}
