package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import dev.agartha.world.AgarthaTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CelestialUniforms", remap = false)
public abstract class IrisCelestialUniformsMixin {

    @Shadow
    private static Vector4f getUpPosition() {
        throw new AssertionError();
    }

    /**
     * Agartha's sun hangs overhead (the sky renderer draws it there), and a fixed
     * angle made shaders render one light level all day and night (Complementary read the
     * former 0 as a permanent sunrise: too dark by day, too bright at night). The shader sun
     * now follows the world's sky light: overhead by day, setting while the light falls,
     * rising while it returns. The moon stays opposite. Shadows still fall straight down.
     */
    @Inject(method = "getSunAngle()F", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void agartha$shaderSunAngle(CallbackInfoReturnable<Float> callback) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!isAgartha(level)) {
            return;
        }
        float angle = agartha$angle(level);
        // Iris 1.8 exposes turns (0..1), rather than degrees or a sun/moon selector.
        callback.setReturnValue(angle / 360.0F);
    }

    /**
     * sunPosition/moonPosition rotate by the sky angle (Iris: level.getTimeOfDay, times 360
     * degrees). Vanilla's time of day follows the overworld's sun, not Agartha's light, and
     * shaders such as Complementary read sun visibility from it, so it is replaced by the same
     * Agartha angle as above (vanilla degrees: 0 noon, 180 midnight). The moon vector is the
     * same rotation of a downward vector, so it stays opposite.
     */
    @Inject(method = "getSkyAngle()F", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void agartha$skyAngle(CallbackInfoReturnable<Float> callback) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!isAgartha(level)) {
            return;
        }
        callback.setReturnValue((agartha$angle(level) - 90.0F) / 360.0F);
    }

    private static float agartha$angle(ClientLevel level) {
        long dayTime = level.getDayTime();
        return AgarthaSkyboxRenderer.shaderSunAngle(Math.floorMod(dayTime, 24_000L), AgarthaTimeline.skyLightLevel(dayTime));
    }

    /** Shadows come from straight above (Iris shadowAngle 0.25), day and night. */
    @Inject(method = "getShadowAngle()F", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void agartha$fixedShadowAngle(CallbackInfoReturnable<Float> callback) {
        if (isAgartha(Minecraft.getInstance().level)) {
            callback.setReturnValue(0.25F);
        }
    }

    @Inject(
        method = "getShadowLightPosition()Lorg/joml/Vector4f;",
        at = @At("HEAD"),
        cancellable = true,
        remap = false,
        require = 0
    )
    private void agartha$fixedShadowLightPosition(CallbackInfoReturnable<Vector4f> callback) {
        if (isAgartha(Minecraft.getInstance().level)) {
            callback.setReturnValue(getUpPosition());
        }
    }

    @Inject(
        method = "getShadowLightPositionInWorldSpace()Lorg/joml/Vector4f;",
        at = @At("HEAD"),
        cancellable = true,
        remap = false,
        require = 0
    )
    private void agartha$fixedShadowLightPositionInWorldSpace(CallbackInfoReturnable<Vector4f> callback) {
        if (isAgartha(Minecraft.getInstance().level)) {
            callback.setReturnValue(new Vector4f(0.0F, 100.0F, 0.0F, 0.0F));
        }
    }

    private static boolean isAgartha(ClientLevel level) {
        return level != null && level.dimension().location().equals(
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
        );
    }
}
