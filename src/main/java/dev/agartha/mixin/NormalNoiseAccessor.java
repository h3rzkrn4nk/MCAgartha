package dev.agartha.mixin;

import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only access for {@link dev.agartha.world.StagedNoiseDensity}, which sums the octaves itself. */
@Mixin(NormalNoise.class)
public interface NormalNoiseAccessor {
    @Accessor("first") PerlinNoise agartha$first();
    @Accessor("second") PerlinNoise agartha$second();
    @Accessor("valueFactor") double agartha$valueFactor();
}
