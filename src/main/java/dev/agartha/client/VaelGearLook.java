package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jspecify.annotations.Nullable;

/**
 * Enchanted Vael armour is worn in its glowing laced look, as enchanted Vael items show it in
 * the inventory (items/*.json switch on the enchantments component): each Vael equipment
 * texture has an _enchanted twin (dev/generators/generate_vael_gear_textures.py).
 */
public final class VaelGearLook implements IClientItemExtensions {
    private static final VaelGearLook INSTANCE = new VaelGearLook();

    private VaelGearLook() {
    }

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(INSTANCE, AgarthaItems.VAEL_HELMET.get(), AgarthaItems.VAEL_CHESTPLATE.get(),
                AgarthaItems.VAEL_WINGED_CHESTPLATE.get(), AgarthaItems.VAEL_LEGGINGS.get(), AgarthaItems.VAEL_BOOTS.get());
    }

    @Override
    public @Nullable Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type,
            EquipmentClientInfo.Layer layer, Identifier defaultTexture) {
        return enchantedTexture(stack.isEnchanted(), defaultTexture);
    }

    /** The enchanted twin of a Vael equipment texture (…/vael_robes.png → …/vael_robes_enchanted.png),
     *  or null (the default) for other textures and unenchanted stacks. */
    static @Nullable Identifier enchantedTexture(boolean enchanted, Identifier texture) {
        if (!enchanted || !texture.getNamespace().equals(Agartha.MOD_ID)) return null;
        String path = texture.getPath();
        if (!path.endsWith(".png") || !(path.contains("/vael_robes") || path.contains("/vael_wings")) || path.endsWith("_enchanted.png")) return null;
        return texture.withPath(path.substring(0, path.length() - 4) + "_enchanted.png");
    }
}
