package dev.agartha.world;

import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class ProfiledWorldgenFeature extends Feature<NoneFeatureConfiguration> {
    private final String name;
    private final Feature<NoneFeatureConfiguration> delegate;

    public ProfiledWorldgenFeature(String name, Feature<NoneFeatureConfiguration> delegate) {
        super(NoneFeatureConfiguration.CODEC);
        this.name = name;
        this.delegate = delegate;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!WorldgenProfiler.isEnabled()) {
            boolean result=delegate.place(context);
            dev.agartha.validation.FeatureEvidence.record(name,result);
            return result;
        }
        return WorldgenProfiler.measure(name, () -> delegate.place(context));
    }

    @Override
    public boolean place(
            NoneFeatureConfiguration config,
            WorldGenLevel level,
            ChunkGenerator chunkGenerator,
            net.minecraft.util.RandomSource random,
            net.minecraft.core.BlockPos origin
    ) {
        if (!WorldgenProfiler.isEnabled()) {
            boolean result=delegate.place(config, level, chunkGenerator, random, origin);
            dev.agartha.validation.FeatureEvidence.record(name,result);
            return result;
        }
        return WorldgenProfiler.measure(
            name,
            () -> delegate.place(config, level, chunkGenerator, random, origin));
    }
}