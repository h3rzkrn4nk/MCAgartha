package dev.agartha.mixin;

import dev.agartha.entity.WhaleDeckPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A block of a whale's deck is as near as it looks, so its screen stays open, though its plot is far away. */
@Mixin(Player.class)
abstract class PlotReachMixin {
    @Inject(method = "isWithinBlockInteractionRange", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(BlockPos pos, double buffer, CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        Vec3 feet = WhaleDeckPhysics.inPlot(self, pos);
        if (feet == null) return;
        double reach = self.blockInteractionRange() + buffer;
        cir.setReturnValue(new AABB(pos).distanceToSqr(feet.add(0, self.getEyeHeight(), 0)) < reach * reach);
    }
}
