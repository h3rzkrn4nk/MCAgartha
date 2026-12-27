package dev.agartha.client.compat;

import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Agartha's sky is painted over a shader pack's own sky, which also wipes out the clouds the pack drew there.
 * Those in front of a mountain stayed, cut off along its edge, so in Agartha the pack draws none. Works for
 * Complementary Reimagined and Unbound and the packs built on them, which all get their clouds from one function.
 * The programs ask for it every frame, as Iris may use the Overworld's programs for Agartha too.
 */
public final class ShaderPackClouds {
    private static final ResourceKey<Level> AGARTHA = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));
    private static final Pattern CLOUDS = Pattern.compile("\\bvec4\\s+GetClouds\\s*\\([^{;]*\\)\\s*\\{");

    private ShaderPackClouds() {
    }

    /** 1 where the pack's clouds are left out, 0 elsewhere: the shader uniform {@code agarthaHideClouds}. */
    public static double hiding() {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension() == AGARTHA && AgarthaConfig.customSkybox() ? 1.0 : 0.0;
    }

    /** The program with a cloud function that returns nothing while they are hidden; any other program unchanged. */
    public static String hideable(String source) {
        return CLOUDS.matcher(source).replaceFirst(
                "uniform float agarthaHideClouds;\n$0 if (agarthaHideClouds > 0.5) return vec4(0.0);");
    }
}
