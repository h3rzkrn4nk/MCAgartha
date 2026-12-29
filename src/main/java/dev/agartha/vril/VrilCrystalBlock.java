package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

    /** Spent and part-spent crystals regrow on a leyline (Focuses and Items.md, "Vril crystal"). */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(CHARGE) < VrilBalance.CRYSTAL_MAX_CHARGE;
    }

    /** About one charge an in-game day on a leyline (field 0.3 or more), two at a node; none under
     *  a corruption field of 0.3. The chunk must be loaded, as random ticks need. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!level.dimension().equals(VrilField.AGARTHA)) return;
        float field = (float) dev.agartha.world.Leylines.forSeed(level.getSeed()).strength(pos.getX() + 0.5, pos.getZ() + 0.5);
        float chance = VrilBalance.crystalRegrowChance(field, VrilField.corruptionField(level, pos));
        if (chance <= 0F || random.nextFloat() >= chance) return;
        level.setBlock(pos, state.setValue(CHARGE, state.getValue(CHARGE) + 1), Block.UPDATE_ALL);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.8,
                pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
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
            level.playSound(null, pos, AgarthaSounds.cue("block.vril_crystal.empty"), SoundSource.BLOCKS, 1.0F, 1F);
        } else {
            level.playSound(null, pos, AgarthaSounds.cue("block.vril_crystal.drain"), SoundSource.BLOCKS, 0.8F, 0.85F + 0.05F * charge);
        }
    }

    /** The nearest charged crystal within the draw radius of {@code centre}, or null. */
    public static BlockPos nearestCharged(ServerLevel level, BlockPos centre) {
        int r = VrilBalance.CRYSTAL_DRAW_RADIUS;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r + 1, r))) {
            if (!charged(level.getBlockState(p)) || level.getBlockState(p.below()).is(dev.agartha.world.structure.AtlantisCity.SOCKET)) continue;
            double d = p.distSqr(centre);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }
}
