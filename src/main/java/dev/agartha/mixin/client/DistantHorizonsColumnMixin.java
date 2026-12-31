package dev.agartha.mixin.client;

import dev.agartha.client.compat.DistantColumns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the air below the Castle in the Sky and other floating places open in Distant Horizons. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.util.RenderDataPointReducingList", remap = false)
public abstract class DistantHorizonsColumnMixin {
    @Inject(method = "reduce(I)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void agartha$keepOpenAir(int target, CallbackInfo ci) {
        if (DistantColumns.reduce(this, target)) ci.cancel();
    }
}
