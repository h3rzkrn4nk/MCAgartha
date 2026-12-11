package dev.agartha.client.compat;

import dev.agartha.Agartha;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.LightLayer;

/**
 * Night values for shader-pack uniforms in Agartha. Packs light and fog the night from
 * their own constants, so Agartha's dark nights use the Darkness uniforms:
 * {@link #lightFactor()} dims lighting, {@link #fogFactor()} fades distant terrain to
 * black. Only lighting dimming depends on the camera's local light. The distant fog must
 * still match the custom sky when the player stands under a tree or next to a torch.
 */
public final class ShaderNight {
    /** Near-black night lighting, retaining a faint contribution instead of zero. */
    private static final float NIGHT_DIM = 0.75F;
    private static final Identifier AGARTHA = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha");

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
        Minecraft minecraft = Minecraft.getInstance();
        float night = night(minecraft);
        if (night <= 0.0F) return 0.0F;
        // Match the dark sky before the pack's bright horizon fog dominates the terrain.
        // Scale to the normal view distance even when Distant Horizons extends the view.
        float blackAt = Math.max(72F, minecraft.options.getEffectiveRenderDistance() * 16F * 0.30F);
        // Complementary uses exp(-x^4), with x = distance * 0.075 * darknessFactor.
        return night * 1.316F / (0.075F * blackAt);
    }

    /** Complementary's moon shafts otherwise add a pale band after terrain fog is applied. */
    public static float volumetricDarkness() {
        return night(Minecraft.getInstance());
    }

    private static float nightUnderSky() {
        Minecraft minecraft = Minecraft.getInstance();
        float night = night(minecraft);
        if (night <= 0.0F) return 0.0F;
        var camera = minecraft.gameRenderer.getMainCamera();
        var level = minecraft.level;
        float block = level.getBrightness(LightLayer.BLOCK, camera.blockPosition()) / 15F;
        return night * (1F - block) * level.getBrightness(LightLayer.SKY, camera.blockPosition()) / 15F;
    }

    private static float night(Minecraft minecraft) {
        var level = minecraft.level;
        if (level == null || !level.dimension().identifier().equals(AGARTHA)) return 0.0F;
        var camera = minecraft.gameRenderer.getMainCamera();
        float daylight = camera.attributeProbe().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, 1.0F);
        return Math.clamp((1F - daylight) / 0.98F, 0F, 1F);
    }
}
