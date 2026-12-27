package dev.agartha.mixin;

import dev.agartha.entity.WhaleDeckPhysics;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Someone on a whale's deck stands on something, though no block is under them: no flying kick. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerDeckFloatingMixin {
    @Inject(method = "noBlocksAround", at = @At("RETURN"), cancellable = true)
    private void agartha$whaleDeck(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && WhaleDeckPhysics.standing(entity)) cir.setReturnValue(false);
    }
}
