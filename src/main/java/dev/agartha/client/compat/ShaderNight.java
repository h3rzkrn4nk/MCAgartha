package dev.agartha.client.compat;

import dev.agartha.Agartha;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.LightLayer;

/**
 * Night values for shader-pack uniforms in Agartha. Packs light and fog the night from
 * their own constants, so Agartha's near-black nights need the Darkness uniforms:
 * {@link #lightFactor()} dims lighting, {@link #fogFactor()} fades distant terrain to
 * black. Both scale with night (from the world's sky light) and with the camera's view
 * of the open sky, so caves and daytime are unchanged.
 */
public final class ShaderNight {
    /** Near-black shader lighting at midnight: (1 - NIGHT_DIM)^2 = 0.0004. */
    private static final float NIGHT_DIM = 0.98F;
    /** Darkness fog (Complementary: exp(-(d * 0.075 * f)^4)) reaches ~95% black here, as a
     *  fraction of the far terrain distance (Distant Horizons or vanilla render distance). */
    private static final float BLACK_AT = 0.45F;
    private static final Identifier AGARTHA = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha");
    private static MethodHandle dhEnabled, dhDistance;
    private static boolean resolved;

    private ShaderNight() {}

    public static float lightFactor() {
        float dim = NIGHT_DIM * nightUnderSky();
        var player = Minecraft.getInstance().player;
        var sight = player == null ? null : player.getEffect(dev.agartha.registry.AgarthaMagic.SHADOWSIGHT);
        if (sight != null) {
            float strength = dev.agartha.vril.SpellLevels.shadowsightIntensity(sight.getAmplifier() + 1);
            if (!sight.isInfiniteDuration()) strength *= Math.clamp(sight.getDuration() / 30F, 0F, 1F);
            // Night dimming must not erase the shader's Shadowsight contribution.
            dim = Math.min(dim, 1F - (float) Math.sqrt(strength));
        }
        return dim;
    }

    public static float fogFactor() {
        float night = nightUnderSky();
        if (night <= 0.0F) return 0.0F;
        // exp(-x^4) = 0.05 at x = 1.316; x = d * 0.075 * f.
        return night * 1.316F / (0.075F * BLACK_AT * farDistance());
    }

    private static float nightUnderSky() {
        Minecraft minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || !level.dimension().identifier().equals(AGARTHA)) return 0.0F;
        var camera = minecraft.gameRenderer.getMainCamera();
        float daylight = camera.attributeProbe().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, 1.0F);
        float night = Math.clamp((1F - daylight) / 0.98F, 0F, 1F);
        if (night <= 0.0F) return 0.0F;
        float block = level.getBrightness(LightLayer.BLOCK, camera.blockPosition()) / 15F;
        return night * (1F - block) * level.getBrightness(LightLayer.SKY, camera.blockPosition()) / 15.0F;
    }

    private static float farDistance() {
        float vanilla = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0F;
        if (!resolved) {
            resolved = true;
            try {
                Class<?> dh = Class.forName("net.irisshaders.iris.compat.dh.DHCompat");
                var lookup = MethodHandles.publicLookup();
                dhEnabled = lookup.unreflect(dh.getMethod("hasRenderingEnabled"));
                dhDistance = lookup.unreflect(dh.getMethod("getRenderDistance"));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                dhEnabled = dhDistance = null;
            }
        }
        if (dhEnabled != null) {
            try {
                if ((boolean) dhEnabled.invoke()) return Math.max(vanilla, (int) dhDistance.invoke());
            } catch (Throwable ignored) {
                // DH not ready: use the vanilla distance.
            }
        }
        return Math.max(64.0F, vanilla);
    }
}
