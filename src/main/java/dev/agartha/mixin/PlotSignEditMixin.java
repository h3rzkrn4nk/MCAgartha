package dev.agartha.mixin;

import dev.agartha.entity.WhalePlots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Writing on a sign of a whale's deck opens the sign the player sees on the whale. */
@Mixin(ServerPlayer.class)
abstract class PlotSignEditMixin {
    @Inject(method = "openTextEdit", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(SignBlockEntity sign, boolean front, CallbackInfo ci) {
        if (sign.getLevel() == null || !WhalePlots.is(sign.getLevel())) return;
        WhalePlots.writeOn((ServerPlayer) (Object) this, sign, front);
        ci.cancel();
    }
}
