package dev.agartha.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Fire-shaped dream hazard with vanilla contact behavior but no spread or burnout ticks. */
public final class DreamFireBlock extends FireBlock {
    public DreamFireBlock(BlockBehaviour.Properties properties) { super(properties); }

    @Override
    protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {}
}