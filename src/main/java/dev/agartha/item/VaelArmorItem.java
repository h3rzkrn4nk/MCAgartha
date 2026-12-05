package dev.agartha.item;

import dev.agartha.Agartha;
import dev.agartha.client.VaelGearLook;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/**
 * Vael armour worn with the equipment textures under textures/entity/equipment, which share the
 * old armour-layer UV layout: humanoid for the outer layer, humanoid_leggings for the inner one.
 * Enchanted pieces switch to the glowing _enchanted twin ({@link VaelGearLook#enchantedTexture}).
 */
public class VaelArmorItem extends ArmorItem {
    public VaelArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot,
            ArmorMaterial.Layer layer, boolean innerModel) {
        ResourceLocation base = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID,
                "textures/entity/equipment/" + (innerModel ? "humanoid_leggings" : "humanoid") + "/vael_robes.png");
        ResourceLocation enchanted = VaelGearLook.enchantedTexture(stack.isEnchanted(), base);
        return enchanted != null ? enchanted : base;
    }
}
