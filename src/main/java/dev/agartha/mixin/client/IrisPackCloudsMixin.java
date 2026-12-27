package dev.agartha.mixin.client;

import dev.agartha.client.compat.ShaderPackClouds;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets Agartha leave out the shader pack's own clouds (see {@link ShaderPackClouds}). */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.programs.ProgramSource", remap = false)
public abstract class IrisPackCloudsMixin {
    @Inject(method = "getFragmentSource", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void agartha$hideablePackClouds(CallbackInfoReturnable<Optional<String>> callback) {
        callback.setReturnValue(callback.getReturnValue().map(ShaderPackClouds::hideable));
    }
}
