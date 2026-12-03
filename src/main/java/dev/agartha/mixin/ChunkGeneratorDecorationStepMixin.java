package dev.agartha.mixin;

import dev.agartha.world.VegetationGround;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tracks which decoration step is running so features can tell vegetation apart. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorDecorationStepMixin {
    @ModifyArg(method = "applyBiomeDecoration",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/WorldgenRandom;setFeatureSeed(JII)V"),
            index = 2)
    private int agartha$trackStep(int step) {
        VegetationGround.setStep(step);
        return step;
    }

    @Inject(method = "applyBiomeDecoration", at = @At("RETURN"))
    private void agartha$clearStep(CallbackInfo ci) {
        VegetationGround.setStep(-1);
    }
}
