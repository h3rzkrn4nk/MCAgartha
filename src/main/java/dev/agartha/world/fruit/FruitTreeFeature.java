package dev.agartha.world.fruit;

import dev.agartha.registry.AgarthaFlora;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Banana plants and papaya trees: a slim stem, a crown of great leaves and fruit on the stem. */
public final class FruitTreeFeature extends Feature<NoneFeatureConfiguration> {
    public enum Shape {
        /** One plant, as a planted banana grows. */
        BANANA,
        /** A mother plant and the young ones round its foot, as they stand in the wild. */
        BANANA_CLUMP,
        PAPAYA
    }

    private final Shape shape;

    public FruitTreeFeature(Shape shape) {
        super(NoneFeatureConfiguration.CODEC);
        this.shape = shape;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos base = context.origin();
        if (shape == Shape.PAPAYA) return grow(level, random, base, "papaya", 4 + random.nextInt(4), 3 + random.nextInt(3));
        if (!grow(level, random, base, "banana", 3 + random.nextInt(2), random.nextInt(6) == 0 ? 0 : 1)) return false;
        if (shape == Shape.BANANA_CLUMP) {
            for (int young = 1 + random.nextInt(3); young > 0; young--) {
                BlockPos beside = base.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                // The ground may rise or fall a block.
                for (int up = 1; up >= -1; up--) {
                    int height = 1 + random.nextInt(3);
                    if (grow(level, random, beside.above(up), "banana", height, height == 3 ? 1 : 0)) break;
                }
            }
        }
        return true;
    }

    private static boolean grow(WorldGenLevel level, RandomSource random, BlockPos base, String fruit, int height, int fruits) {
        if (!level.getBlockState(base.below()).is(FruitSaplingBlock.GROUND) || base.getY() + height >= level.getMaxBuildHeight() - 1) return false;
        for (int up = 0; up <= height; up++) {
            BlockState there = level.getBlockState(base.above(up));
            if (!there.getFluidState().isEmpty() || !(there.isAir() || up == 0 && there.is(BlockTags.REPLACEABLE_BY_TREES))) return false;
        }
        BlockState stem = AgarthaFlora.block(fruit + "_stem").defaultBlockState();
        for (int up = 0; up < height; up++) level.setBlock(base.above(up), stem, Block.UPDATE_CLIENTS);
        FruitCrownBlock crown = (FruitCrownBlock) AgarthaFlora.block(fruit + "_crown");
        BlockPos top = base.above(height);
        level.setBlock(top, crown.defaultBlockState(), Block.UPDATE_CLIENTS);
        // A few more tries than fruits: two may choose the same place.
        for (int tries = 0, borne = 0; tries < fruits * 3 && borne < fruits; tries++) {
            if (crown.sprout(level, top, random, random.nextInt(3))) borne++;
        }
        return true;
    }
}
