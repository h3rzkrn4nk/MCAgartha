package dev.agartha.item;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/** An armoured elytra using the 1.21.1 flight hooks. */
public final class WingedVaelArmorItem extends VaelArmorItem {
    public WingedVaelArmorItem(Holder<ArmorMaterial> material, Properties properties) {
        super(material, Type.CHESTPLATE, properties);
    }
    @Override public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        return flies(stack);
    }
    @Override public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        return fly(stack, entity, flightTicks);
    }
    /** Like an elytra, it stops one use before breaking. */
    static boolean flies(ItemStack stack) {
        return stack.getDamageValue() < stack.getMaxDamage() - 1;
    }
    static boolean fly(ItemStack stack, LivingEntity entity, int flightTicks) {
        if (!entity.level().isClientSide && (flightTicks + 1) % 20 == 0) {
            stack.hurtAndBreak(1, entity, EquipmentSlot.CHEST);
        }
        return flies(stack);
    }
}
