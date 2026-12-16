package dev.agartha.item;

import net.minecraft.world.level.Level;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The carpet for the gale: held, it catches a fall and lets its bearer drift down. */
public final class GaleCarpetItem extends Item {
    public GaleCarpetItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof LivingEntity living && !living.onGround() && living.fallDistance > 3
                && (living.getMainHandItem() == stack || living.getOffhandItem() == stack)) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, false, false));
        }
    }
}
