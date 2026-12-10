package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Hollow Altar (Shrines.md): a low altar of fused bone and dead Vael root, the Hollowed's
 * shrine. Woken by the Feeding (unlit candles, Dead Vael Roots, blood); fed, a violet flame burns
 * in it, it holds a corruption field and refills only Hollow casters. Its rest is Communion.
 */
public final class HollowAltarBlock extends WayshrineBlock {
    public HollowAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public ShrineType shrineType() {
        return ShrineType.HOLLOW_ALTAR;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x + (random.nextDouble() - 0.5) * 0.3, y,
                z + (random.nextDouble() - 0.5) * 0.3, 0, 0.02, 0);
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.WITCH, x, y + 0.2, z, 0, 0.05, 0);
    }
}
