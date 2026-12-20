package dev.agartha.mixin.client;

import dev.agartha.climbing.Climbing;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Third person: Paired Ice Axes show an ice axe in each hand, as do worn tools on ice. */
@Mixin(ItemInHandLayer.class)
abstract class ThirdPersonClimbingAxesMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack agartha$mainHand(LivingEntity entity) {
        ItemStack stack = entity.getMainHandItem();
        return entity instanceof Player player ? Climbing.displayedHandItem(player, stack) : stack;
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack agartha$offHand(LivingEntity entity) {
        ItemStack stack = entity.getOffhandItem();
        return entity instanceof Player player ? Climbing.displayedHandItem(player, stack) : stack;
    }
}
