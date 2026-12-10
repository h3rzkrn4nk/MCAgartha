package dev.agartha.mixin;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only access for {@link dev.agartha.world.StagedNoiseDensity}, which sums the octaves itself. */
@Mixin(PerlinNoise.class)
public interface PerlinNoiseAccessor {
    @Accessor("noiseLevels") ImprovedNoise[] agartha$noiseLevels();
    @Accessor("amplitudes") DoubleList agartha$amplitudes();
    @Accessor("lowestFreqInputFactor") double agartha$lowestFreqInputFactor();
    @Accessor("lowestFreqValueFactor") double agartha$lowestFreqValueFactor();
}
