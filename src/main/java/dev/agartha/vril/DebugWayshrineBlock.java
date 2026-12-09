package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Wayshrine for testing, found only in the creative menu: it works like any Wayshrine but is
 * always lit (no Kindling needed), never goes out, never runs out of Kindlings and never rolls a
 * limit. It has no recipe and drops nothing.
 */
public final class DebugWayshrineBlock extends WayshrineBlock {
    public DebugWayshrineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, true));
    }

    @Override
    public boolean unlimited() {
        return true;
    }

    /** Placed lit, whatever state a command or the old item gave it. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        super.onPlace(state, level, pos, old, movedByPiston);
        if (!state.getValue(LIT) && !level.isClientSide()) level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL);
    }

    /** A Debug Wayshrine placed dormant before it was always lit lights itself when used. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!state.getValue(LIT) && !level.isClientSide()) {
            state = state.setValue(LIT, true);
            level.setBlock(pos, state, Block.UPDATE_ALL);
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }
}
