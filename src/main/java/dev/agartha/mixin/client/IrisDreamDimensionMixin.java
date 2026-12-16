package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Packs draw the Astral realm (End skybox) with their End program, whose ambient light is a
 * constant that no lightmap reaches, so the dark lesson labyrinths stayed visible without Light.
 * While the client is in a dark lesson, Iris is told the level is the Overworld: there a roofed,
 * unlit block is black and block light (the Light spell) works as usual. Iris re-reads this
 * whenever the client changes level, which is how a lesson is entered and left.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
public abstract class IrisDreamDimensionMixin {
    private static Object agartha$overworld;

    @Inject(method = "getCurrentDimension", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void agartha$darkLessonDimension(CallbackInfoReturnable<Object> callback) {
        if (!DreamClient.darkLessonLevel()) return;
        try {
            if (agartha$overworld == null) {
                agartha$overworld = Class.forName("net.irisshaders.iris.shaderpack.DimensionId")
                        .getField("OVERWORLD").get(null);
            }
            callback.setReturnValue(agartha$overworld);
        } catch (ReflectiveOperationException ignored) {
            // A different Iris: keep its own choice.
        }
    }
}
