package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CelestialUniforms", remap = false)
public abstract class IrisCelestialUniformsMixin {

    /** Keep shader lighting and shadow projection on the same clock-based orbit.
     * Complementary reconstructs its lighting orbit from sunAngle or worldTime.
     * Agartha's visible sky remains independent of the shader lighting orbit. */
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
     * Iris 1.11.4 uses an upward vector for both bodies, so the moon attribute
     * needs its own opposite angle. Apply this to both view and world space positions.
     */
    @Redirect(
        method = {"getCelestialPosition(ZF)Lorg/joml/Vector4f;",
            "getCelestialPositionInWorldSpace(ZF)Lorg/joml/Vector4f;"},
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
        float angle = agartha$angle(level) - 90.0F;
        return attribute == EnvironmentAttributes.MOON_ANGLE ? (angle + 180.0F) % 360.0F : angle;
    }

    private static float agartha$angle(ClientLevel level) {
        return AgarthaSkyboxRenderer.shaderSunAngle(level.getOverworldClockTime());
    }

    private static boolean isAgartha(ClientLevel level) {
        return level != null && level.dimension().identifier().equals(
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
        );
    }
}
