package dev.agartha.client.compat;

import dev.agartha.client.biome.AgarthaBiomeVisuals;
import dev.agartha.config.AgarthaConfig;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;

/**
 * Fog of Agartha's hazy biomes under shader packs. Packs draw their own fog and ignore the
 * biome's, so the Dreaming Deep, Dreaming Expanse, Azure Caverns, Mistwood and Foggy Hills
 * looked clear. Three channels cover the common packs: the Darkness fog uniform
 * (Complementary and most modern packs fade terrain by it), the fogColor uniform (packs
 * that tint fog from vanilla), and the vanilla fog distances (packs that read
 * fogStart/fogEnd; kept for these biomes even with Distant Horizons).
 * Strength, distance and colour ease over about a second so borders never pop.
 */
public final class ShaderBiomeFog {
    /** Biomes whose haze is part of the biome: shader packs must keep it. */
    public static final Set<String> FOGGY = Set.of(
            "dreaming_deep", "dreaming_expanse", "azure_caverns", "mistwood", "foggy_hills");
    /** Shader packs thicken fog more than vanilla does: these biomes push it farther out
     *  under a pack (all three channels), so they stay hazy without a close wall. */
    private static final java.util.Map<String, Float> SHADER_DISTANCE = java.util.Map.of("mistwood", 2.0F);
    /** The biomes' vanilla fog range (AgarthaClient's MAX_BIOME_FOG_DISTANCE). */
    private static final float FOG_RANGE = 192.0F;

    private static float strength, opaqueAt = 64.0F, red, green, blue;
    private static long lastFrame = -1L;

    private ShaderBiomeFog() {}

    /** 0 outside the foggy biomes, 1 inside one; eased per frame. */
    public static float strength() {
        long now = System.nanoTime();
        if (lastFrame < 0L) lastFrame = now;
        float dt = Math.min((now - lastFrame) / 1.0E9F, 0.25F);
        if (dt > 0.0F) {
            lastFrame = now;
            float k = Math.min(1.0F, dt * 3.0F);
            AgarthaBiomeVisuals target = foggyBiome(Minecraft.getInstance());
            float goal = target != null ? 1.0F - dev.agartha.client.LeylineClearing.amount() : 0.0F;
            strength += (goal - strength) * k;
            if (Math.abs(goal - strength) < 0.002F) strength = goal;
            if (target != null) {
                // Near-opaque a little past the biome's vanilla fog end.
                float far = Math.max(24.0F, target.fogFar() * FOG_RANGE * 1.1F * distanceScale(target.id()));
                int c = target.fog();
                if (strength <= k + 0.002F) { // entering from clear air: take the new biome as is
                    opaqueAt = far; red = ((c >> 16) & 0xFF) / 255.0F; green = ((c >> 8) & 0xFF) / 255.0F; blue = (c & 0xFF) / 255.0F;
                } else {
                    opaqueAt += (far - opaqueAt) * k;
                    red += (((c >> 16) & 0xFF) / 255.0F - red) * k;
                    green += (((c >> 8) & 0xFF) / 255.0F - green) * k;
                    blue += ((c & 0xFF) / 255.0F - blue) * k;
                }
            }
        }
        return strength;
    }

    /** Darkness fog value (Complementary: exp(-(d * 0.075 * f)^4)), ~95% opaque at the biome's distance. */
    public static float darknessFog() {
        float s = strength();
        return s <= 0.0F ? 0.0F : s * 1.316F / (0.075F * opaqueAt);
    }

    /** How much farther a biome's fog sits under a shader pack than in vanilla (1 = same). */
    public static float distanceScale(String biome) {
        return SHADER_DISTANCE.getOrDefault(biome, 1.0F);
    }

    /** The current biome fog colour as 0..1 RGB. */
    public static float[] color() {
        return new float[] {red, green, blue};
    }

    private static AgarthaBiomeVisuals foggyBiome(Minecraft minecraft) {
        var level = minecraft.level;
        if (level == null || !AgarthaConfig.biomeFog() || !AgarthaConfig.shaderBiomeFog()) return null;
        var camera = minecraft.gameRenderer.getMainCamera();
        if (camera.getFluidInCamera() != FogType.NONE) return null;
        AgarthaBiomeVisuals visuals = AgarthaBiomeVisuals.forPosition(level, camera.getBlockPosition());
        return visuals != null && FOGGY.contains(visuals.id()) ? visuals : null;
    }
}
