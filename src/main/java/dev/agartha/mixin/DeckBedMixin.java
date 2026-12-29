package dev.agartha.mixin;

import dev.agartha.entity.WhaleDeckPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever sleeps on a whale lies in their bed on its deck: there is none in the world where they sleep. */
@Mixin(LivingEntity.class)
abstract class DeckBedMixin {
    @Inject(method = "setPosToBed", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(BlockPos bed, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        WhaleDeckPhysics.Lying lying = WhaleDeckPhysics.lying(self, bed);
        if (lying == null) return;
        self.setPos(lying.at().x, lying.at().y, lying.at().z);
        ci.cancel();
    }

    @Inject(method = "getBedOrientation", at = @At("RETURN"), cancellable = true)
    private void agartha$whaleDeck(CallbackInfoReturnable<@Nullable Direction> cir) {
        if (cir.getReturnValue() != null) return;
        LivingEntity self = (LivingEntity) (Object) this;
        // Not isSleeping(): a fox sleeps without a bed.
        BlockPos bed = self.getSleepingPos().orElse(null);
        if (bed == null) return;
        WhaleDeckPhysics.Lying lying = WhaleDeckPhysics.lying(self, bed);
        if (lying != null) cir.setReturnValue(Direction.fromYRot(lying.yaw()));
    }
}
