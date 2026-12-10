package dev.agartha.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HayBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Deepwheat Bale: the hay bale of the Deep's grain. A vanilla {@link HayBlock} (falls onto it
 * hurt a fifth as much; it stands on any axis) that burns like hay does.
 */
public class DeepwheatBaleBlock extends HayBlock {
    public DeepwheatBaleBlock(Properties properties) {
        super(properties);
    }

    // Vanilla gives the hay bale these in FireBlock's table, which a mod block isn't in.
    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return 20;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return 60;
    }
}
