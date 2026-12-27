package dev.agartha.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.entity.WhaleDeckPhysics;
import dev.agartha.entity.WhalePlots;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A sign on a whale's deck knows its writer, who is on the whale and not in the sign's plot. */
@Mixin(SignBlockEntity.class)
abstract class PlotSignMixin {
    @Inject(method = "playerIsTooFarAwayToEdit", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(UUID id, CallbackInfoReturnable<Boolean> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel level) || !WhalePlots.is(level)) return;
        Player writer = level.getServer().getPlayerList().getPlayer(id);
        cir.setReturnValue(writer == null || !writer.isWithinBlockInteractionRange(self.getBlockPos(), 4.0));
    }

    @ModifyExpressionValue(method = "isFacingFrontText",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getX()D"))
    private double agartha$x(double x, @Local(argsOnly = true) Player player) {
        Vec3 at = WhaleDeckPhysics.inPlot(player, ((BlockEntity) (Object) this).getBlockPos());
        return at == null ? x : at.x;
    }

    @ModifyExpressionValue(method = "isFacingFrontText",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getZ()D"))
    private double agartha$z(double z, @Local(argsOnly = true) Player player) {
        Vec3 at = WhaleDeckPhysics.inPlot(player, ((BlockEntity) (Object) this).getBlockPos());
        return at == null ? z : at.z;
    }
}
