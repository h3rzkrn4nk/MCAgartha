package dev.agartha.client.compat;

import dev.agartha.client.biome.AgarthaBiomeVisuals;
import dev.agartha.client.biome.FogDensity;
import dev.agartha.config.AgarthaConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;

/**
 * Fog of Agartha's foggy biomes ({@link FogDensity#MIST} and {@link FogDensity#MURK}) under shader
 * packs. Packs draw their own fog and ignore the biome's, so those biomes looked clear. Two channels carry the biome's fog to the pack: the fogColor uniform (packs
 * that tint fog from vanilla) and the vanilla fog distances (packs that read fogStart/fogEnd;
 * kept for these biomes even with Distant Horizons). The Darkness uniform is not used for
 * biome fog: packs fade it to black whatever the biome's colour, which hid the view behind a
 * black wall. Night and the dreams still use it, where black is meant.
 * Strength, distance and colour ease over about a second so borders never pop.
 */
public final class ShaderBiomeFog {
    /** Whether the fog is part of the biome: shader packs must keep it. */
    public static boolean foggy(AgarthaBiomeVisuals visuals) {
        return visuals.density() == FogDensity.MIST || visuals.density() == FogDensity.MURK;
    }

    /** Shader packs thicken fog more than vanilla does: under a pack every biome's fog sits this
     *  much farther out, so it stays a haze without a close wall. */
    private static final float SHADER_DISTANCE_DEFAULT = 1.6F;
    /** Biomes that need their fog farther still under a pack. */
    private static final java.util.Map<String, Float> SHADER_DISTANCE = java.util.Map.of("mistwood", 2.0F);

    private static float strength, red, green, blue;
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
            float goal = target != null ? 1.0F - dev.agartha.client.LeylineClearing.fogLift() : 0.0F;
            // The ash around a rumbling volcano's tip, over whatever the biome has.
            float ash = AgarthaConfig.shaderBiomeFog() ? dev.agartha.client.VolcanoFog.amount() : 0.0F;
            boolean ashen = ash > goal;
            if (ashen) goal = ash;
            strength += (goal - strength) * k;
            if (Math.abs(goal - strength) < 0.002F) strength = goal;
            if (target != null || ashen) {
                int c = ashen ? dev.agartha.client.VolcanoFog.COLOR : target.fog();
                if (strength <= k + 0.002F) { // entering from clear air: take the new biome as is
                    red = ((c >> 16) & 0xFF) / 255.0F; green = ((c >> 8) & 0xFF) / 255.0F; blue = (c & 0xFF) / 255.0F;
                } else {
                    red += (((c >> 16) & 0xFF) / 255.0F - red) * k;
                    green += (((c >> 8) & 0xFF) / 255.0F - green) * k;
                    blue += ((c & 0xFF) / 255.0F - blue) * k;
                }
            }
        }
        return strength;
    }

    /** How much farther a biome's fog sits under a shader pack than in vanilla (1 = same). */
    public static float distanceScale(String biome) {
        return SHADER_DISTANCE.getOrDefault(biome, SHADER_DISTANCE_DEFAULT);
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
        return visuals != null && foggy(visuals) ? visuals : null;
    }
}
