package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A Vril crystal: a well of Vril that players close by draw on to regenerate faster (on Hard, it
 * and a kindled shrine are the only sources). Each crystal holds {@link VrilBalance#CRYSTAL_MAX_CHARGE}
 * charge and loses one per {@link VrilBalance#CRYSTAL_VRIL_PER_CHARGE} Vril drawn; a spent crystal
 * goes dark and does not refill. The charge travels with the dropped item, so mining and
 * replacing a crystal does not restore it.
 */
public final class VrilCrystalBlock extends Block {
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, VrilBalance.CRYSTAL_MAX_CHARGE);

    public VrilCrystalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHARGE, VrilBalance.CRYSTAL_MAX_CHARGE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGE);
    }

    /** Light by charge: 12 when full, dimming to a faint glow when spent. */
    public static int light(BlockState state) {
        int charge = state.getValue(CHARGE);
        return charge == 0 ? 2 : 8 + charge;
    }

    public static boolean charged(BlockState state) {
        return state.getBlock() instanceof VrilCrystalBlock && state.getValue(CHARGE) > 0;
    }

    /** Takes one charge from the crystal at {@code pos}, with a sound; going dark gets its own. */
    public static void drain(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!charged(state)) return;
        int charge = state.getValue(CHARGE) - 1;
        level.setBlock(pos, state.setValue(CHARGE, charge), Block.UPDATE_ALL);
        if (charge == 0) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1.0F, 0.5F);
        } else {
            level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_STEP, SoundSource.BLOCKS, 0.8F, 0.6F + 0.1F * charge);
        }
    }

    /** The nearest charged crystal within the draw radius of {@code centre}, or null. */
    public static BlockPos nearestCharged(ServerLevel level, BlockPos centre) {
        int r = VrilBalance.CRYSTAL_DRAW_RADIUS;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r + 1, r))) {
            if (!charged(level.getBlockState(p))) continue;
            double d = p.distSqr(centre);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }
}
