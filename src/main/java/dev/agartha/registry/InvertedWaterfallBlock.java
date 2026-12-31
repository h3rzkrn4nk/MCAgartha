package dev.agartha.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class InvertedWaterfallBlock extends Block {
    private static final double PLAYER_LIFT_SPEED = 0.7;

    public InvertedWaterfallBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction direction) {
        return adjacentState.is(this) || super.skipRendering(state, adjacentState, direction);
    }

    @Override
    protected void entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isClient
    ) {
        if (entity.isShiftKeyDown()) {
            return;
        }

        Vec3 motion = entity.getDeltaMovement();
        double upwardSpeed = entity instanceof Player
                ? PLAYER_LIFT_SPEED
                : Math.clamp(motion.y + 0.04, 0.08, 0.28);
        entity.setDeltaMovement(motion.x * 0.8, upwardSpeed, motion.z * 0.8);
        entity.resetFallDistance();
    }
}
