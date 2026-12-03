package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Reuses the spring's complete inland footprint preflight and sealed pool shell. */
public final class GeyserFeature extends HotSpringPoolFeature {
    public GeyserFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) { super(codec); }

    /** The basin preflight needs near-flat ground, which rolling Hot Springs terrain
     *  rarely offers at one random point: geysers try more spots than plain pools. */
    @Override protected int retries() { return 5; }

    @Override protected int extraRadius(net.minecraft.util.RandomSource random) { return random.nextInt(3); }

    @Override protected void finishPool(WorldGenLevel level, BlockPos floor) {
        var vent = AgarthaBlocks.GEYSER_VENT.get();
        level.setBlock(floor, vent.defaultBlockState(), 2);
        // WorldGenRegion does not invoke Block.onPlace; persist the first tick explicitly.
        level.scheduleTick(floor, vent, 20);
    }
}
