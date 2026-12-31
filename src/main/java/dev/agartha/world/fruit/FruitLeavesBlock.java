package dev.agartha.world.fruit;

import dev.agartha.registry.AgarthaFlora;
import dev.agartha.registry.FloraFireBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The leaves of a fruit tree. New fruit sprouts under those that grew there, never under leaves someone placed. */
public final class FruitLeavesBlock extends FloraFireBlocks.Leaves {
    /** One random tick in this many tries to sprout a fruit, and how far apart they hang. */
    public static final int PATIENCE = 40, SPACING = 2;

    private final String fruit;

    public FruitLeavesBlock(String fruit, Properties properties) {
        super(properties);
        this.fruit = fruit;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(PERSISTENT);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (decaying(state)) {
            super.randomTick(state, level, pos, random);
            return;
        }
        BlockPos under = pos.below();
        if (random.nextInt(PATIENCE) != 0 || !level.isEmptyBlock(under)) return;
        Block bearing = AgarthaFlora.block(fruit);
        for (BlockPos near : BlockPos.betweenClosed(under.offset(-SPACING, -1, -SPACING), under.offset(SPACING, 1, SPACING))) {
            if (level.getBlockState(near).is(bearing)) return;
        }
        level.setBlock(under, bearing.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
