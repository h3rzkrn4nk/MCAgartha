package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Waystone (Shrines.md): the lantern niche of a Wayfarer cairn. Woken by the Waymarking (lit
 * lanterns, a Feather or Spirit Hide, and the road travelled since the last one); marked, a pale
 * blue spirit flame burns in its niche and everyone within 16 blocks regains Vril faster. Its rest
 * is Respite, which can also set the player's respawn point here.
 */
public final class WaystoneBlock extends WayshrineBlock {
    public WaystoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public ShrineType shrineType() {
        return ShrineType.WAYSTONE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || random.nextInt(2) != 0) return;
        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
                pos.getY() + 0.6, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4, 0, 0.01, 0);
    }
}
