package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CelestialUniforms", remap = false)
public abstract class IrisCelestialUniformsMixin {

    @Shadow
    private static Vector4f getUpPosition() {
        throw new AssertionError();
    }

    /**
     * The dimension's timeline pins the vanilla sun overhead (Iris 90 degrees), and a fixed
     * angle made shaders render one light level all day and night (Complementary read the
     * former 0 as a permanent sunrise: too dark by day, too bright at night). The shader sun
     * now follows the world's sky light: overhead by day, setting while the light falls,
     * rising while it returns. The moon stays opposite. Shadows still fall straight down.
     */
    @Inject(method = "getSunAngle(Z)F", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void agartha$shaderSunAngle(boolean sun, CallbackInfoReturnable<Float> callback) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!isAgartha(level)) {
            return;
        }
        float angle = agartha$angle(level);
        callback.setReturnValue(sun ? angle : (angle + 180.0F) % 360.0F);
    }

    /**
     * sunPosition/moonPosition rotate by the vanilla SUN_ANGLE/MOON_ANGLE, which the timeline
     * holds at 0 (overhead): shaders such as Complementary read sun visibility from it, so
     * night stayed lit. Use the same Agartha angle (vanilla degrees: 0 noon, 180 midnight);
     * the moon vector is the same rotation of a downward vector, so it stays opposite.
     */
    @Redirect(
        method = "getCelestialPosition(ZF)Lorg/joml/Vector4f;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/attribute/EnvironmentAttributeProbe;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;F)Ljava/lang/Object;"),
        remap = false,
        require = 0
    )
    @SuppressWarnings({"rawtypes", "unchecked"})
    private Object agartha$celestialAngle(EnvironmentAttributeProbe probe, EnvironmentAttribute attribute, float tickDelta) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!isAgartha(level)) {
            return probe.getValue(attribute, tickDelta);
        }
        return agartha$angle(level) - 90.0F;
    }

    private static float agartha$angle(ClientLevel level) {
        float skyLight = Minecraft.getInstance().gameRenderer.getMainCamera().attributeProbe()
            .getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_LEVEL, 1.0F) / 15.0F;
        return AgarthaSkyboxRenderer.shaderSunAngle(Math.floorMod(level.getOverworldClockTime(), 24_000L), skyLight);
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
        return level != null && level.dimension().identifier().equals(
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
        );
    }
}
