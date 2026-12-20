package dev.agartha.mixin.client;

import dev.agartha.climbing.Climbing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** First person: Paired Ice Axes show an ice axe in each hand, as do worn tools on ice. */
@Mixin(ItemInHandRenderer.class)
abstract class WornClimbingAxesMixin {
    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack agartha$wornPick(ItemStack stack) {
        var player = Minecraft.getInstance().player;
        return player == null ? stack : Climbing.displayedHandItem(player, stack);
    }
}
