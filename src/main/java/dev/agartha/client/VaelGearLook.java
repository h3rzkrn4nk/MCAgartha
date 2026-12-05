package dev.agartha.client;

import dev.agartha.Agartha;
import net.minecraft.resources.ResourceLocation;
import javax.annotation.Nullable;

/**
 * Enchanted Vael armour is worn in its glowing laced look, as enchanted Vael items show it in
 * the inventory: each Vael equipment texture has an _enchanted twin
 * (dev/generators/generate_vael_gear_textures.py). Used by {@link dev.agartha.item.VaelArmorItem};
 * pure, so it is safe to load on a dedicated server.
 */
public final class VaelGearLook {
    private VaelGearLook() {
    }

    /** The enchanted twin of a Vael equipment texture (…/vael_robes.png → …/vael_robes_enchanted.png),
     *  or null (the default) for other textures and unenchanted stacks. */
    public static @Nullable ResourceLocation enchantedTexture(boolean enchanted, ResourceLocation texture) {
        if (!enchanted || !texture.getNamespace().equals(Agartha.MOD_ID)) return null;
        String path = texture.getPath();
        if (!path.endsWith(".png") || !(path.contains("/vael_robes") || path.contains("/vael_wings")) || path.endsWith("_enchanted.png")) return null;
        return texture.withPath(path.substring(0, path.length() - 4) + "_enchanted.png");
    }
}
