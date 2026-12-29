package dev.agartha.world;

import dev.agartha.registry.AgarthaSounds;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Intermittent spring jet. Only simulated vents tick, with no block entity or fluid column. */
public final class GeyserVentBlock extends Block {
    public static final MapCodec<GeyserVentBlock> CODEC = simpleCodec(GeyserVentBlock::new);
    public GeyserVentBlock(BlockBehaviour.Properties properties) { super(properties); }
    @Override public MapCodec<GeyserVentBlock> codec() { return CODEC; }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide() && !old.is(this)) level.scheduleTick(pos, this, 20);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Mix the position before deriving phase; neighboring vents otherwise
        // share nearly identical low bits and appear synchronized.
        long offset=pos.asLong() ^ level.getSeed();
        offset=(offset ^ (offset >>> 33))*0xff51afd7ed558ccdL;
        offset=(offset ^ (offset >>> 33))*0xc4ceb9fe1a85ec53L;
        long mixed = offset ^ (offset >>> 33);
        // Every vent has its own size: small spouts to wide 14-block fountains, with
        // longer eruptions and longer rests for the big ones.
        double size = .6 + 1.4 * ((mixed >>> 40) & 0xffff) / 65535.0;
        int period = 200 + (int)(size * 60), burst = 30 + (int)(size * 12), warn = period - 20;
        int phase = (int)Math.floorMod(level.getGameTime() + mixed, (long)period);
        BlockPos surface = pos.above();
        int waterDepth = 0;
        while (waterDepth < 5 && level.getFluidState(surface).is(FluidTags.WATER)) {
            surface = surface.above();
            waterDepth++;
        }
        boolean ready=waterDepth > 0 && waterDepth < 5 && level.getBlockState(surface).isAir();
        dev.agartha.validation.GeyserValidation.observe(pos,phase*240/period,ready);
        if (ready) {
            double x = pos.getX()+.5, y = surface.getY()+.05, z = pos.getZ()+.5;
            if (phase < burst) {
                int clearance = 0;
                int cap = (int)Math.ceil(6 + 7.5 * size);
                while (clearance < cap && level.getBlockState(surface.above(clearance)).isAir()) clearance++;
                double height = Math.max(.5, Math.min(clearance-.25,
                        (2 + 6.5*size) * Math.sin(Math.PI*(phase+5)/(burst+5.0))));
                double w = size;
                // Gaussian-spread batches: one packet per layer instead of one per droplet.
                // Vanilla splash ignores supplied velocity, so the jet is sampled along its height.
                level.sendParticles(ParticleTypes.SPLASH, x, y+height*.5, z, (int)(55*w), .12*w, height*.3, .12*w, 0);
                level.sendParticles(ParticleTypes.SPLASH, x, y+height*.9, z, (int)(25*w), .4*w, .25, .4*w, 0);
                level.sendParticles(ParticleTypes.FALLING_WATER, x, y+height, z, (int)(14*w), .65*w, .2, .65*w, 0);
                level.sendParticles(ParticleTypes.SPLASH, x, y+.1, z, (int)(20*w), .75*w, .05, .75*w, 0);
                for (int i=0; i<(int)(10*w); i++) {
                    level.sendParticles(ParticleTypes.CLOUD, x+(random.nextDouble()-.5)*.3*w, y, z+(random.nextDouble()-.5)*.3*w, 0,
                            (random.nextDouble()-.5)*.06, .16+.06*w+random.nextDouble()*.16,
                            (random.nextDouble()-.5)*.06, 1);
                }
                if (phase < 5) level.playSound(null, pos, AgarthaSounds.cue("block.geyser.burst"),
                        SoundSource.BLOCKS, (float)(.7 + .3*size), (float)(1.1 - .15*size) + random.nextFloat()*.1F);
                if (phase >= 15 && phase < 20) level.playSound(null, pos, AgarthaSounds.cue("block.geyser.fall"),
                        SoundSource.BLOCKS, .6F, .9F + random.nextFloat()*.2F);
            } else if (phase >= warn) {
                // Bubbling and a steam puff warn of the next eruption.
                if (random.nextInt(4) == 0) level.playSound(null, pos, dev.agartha.registry.AgarthaSounds.cue("block.geyser.gurgle"), SoundSource.BLOCKS, .6F, .9F + random.nextFloat()*.2F);
                level.sendParticles(ParticleTypes.BUBBLE_POP, x, y, z, 10, .35, .02, .35, .02);
                level.sendParticles(ParticleTypes.CLOUD, x, y+.2, z, 6, .25, .1, .25, .03);
            } else {
                level.sendParticles(ParticleTypes.CLOUD, x, y, z, 6, .25, .1, .25, .025);
            }
        }
        level.scheduleTick(pos, this, phase < burst ? 5 : phase >= warn ? Math.max(1, Math.min(5, period-phase)) : Math.min(20, warn-phase));
    }
}
