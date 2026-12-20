package dev.agartha.mixin.client;

import dev.agartha.climbing.Climbing;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Third person: Paired Ice Axes show an ice axe in each hand, as do worn tools on ice. */
@Mixin(ArmedEntityRenderState.class)
abstract class ThirdPersonClimbingAxesMixin {
    @Inject(method = "extractArmedEntityRenderState", at = @At("TAIL"))
    private static void agartha$picks(LivingEntity entity, ArmedEntityRenderState state, ItemModelResolver resolver,
            float partialTicks, CallbackInfo ci) {
        if (!(entity instanceof Player player)) return;
        for (HumanoidArm arm : HumanoidArm.values()) {
            ItemStack held = entity.getItemHeldByArm(arm);
            ItemStack shown = Climbing.displayedHandItem(player, held);
            if (shown == held) continue;
            boolean right = arm == HumanoidArm.RIGHT;
            resolver.updateForLiving(right ? state.rightHandItemState : state.leftHandItemState, shown,
                    right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity);
            if (right) state.rightHandItemStack = shown.copy();
            else state.leftHandItemStack = shown.copy();
        }
    }
}
