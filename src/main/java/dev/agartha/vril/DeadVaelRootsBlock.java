package dev.agartha.vril;

import com.mojang.serialization.MapCodec;
import dev.agartha.registry.AgarthaSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Dead Vael Roots: the Hollow's rot in the ground. A survival player standing in them gains
 * {@link VrilBalance#ROOT_CORRUPTION} corruption on contact, then every {@link VrilBalance#ROOT_INTERVAL}
 * ticks, and each time the roots give up one point of {@link #TAINT}. When the last is drawn they
 * crumble away (no drop).
 */
public final class DeadVaelRootsBlock extends BushBlock {
    public static final MapCodec<DeadVaelRootsBlock> CODEC = simpleCodec(DeadVaelRootsBlock::new);
    public static final IntegerProperty TAINT = IntegerProperty.create("taint", 1, VrilBalance.ROOT_TAINT);

    public DeadVaelRootsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TAINT, VrilBalance.ROOT_TAINT));
    }

    @Override
    protected MapCodec<DeadVaelRootsBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TAINT);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel serverLevel) || !(entity instanceof ServerPlayer player)) return;
        if (player.isSpectator() || player.getAbilities().instabuild) return;
        // The scheduled tick expires the cooldown shared by players touching this root.
        if (serverLevel.getBlockTicks().hasScheduledTick(pos, this)) return;
        VrilData data = Spells.data(player);
        data.addCorruption(VrilBalance.ROOT_CORRUPTION);
        Spells.sync(player);
        double x = pos.getX() + 0.5, y = pos.getY() + 0.3, z = pos.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.SQUID_INK, x, y, z, 4, 0.25, 0.15, 0.25, 0.01);
        int taint = state.getValue(TAINT);
        if (taint <= 1) {
            serverLevel.sendParticles(ParticleTypes.SOUL, x, y, z, 6, 0.25, 0.2, 0.25, 0.02);
            serverLevel.playSound(null, pos, AgarthaSounds.cue("block.dead_vael_roots.tear"), SoundSource.BLOCKS, 0.9F, 1F);
            serverLevel.removeBlock(pos, false);
        } else {
            serverLevel.setBlock(pos, state.setValue(TAINT, taint - 1), Block.UPDATE_CLIENTS);
            serverLevel.scheduleTick(pos, this, VrilBalance.ROOT_INTERVAL);
            serverLevel.playSound(null, pos, AgarthaSounds.cue("block.dead_vael_roots.settle"), SoundSource.BLOCKS, 0.5F, 1F);
        }
    }
}
