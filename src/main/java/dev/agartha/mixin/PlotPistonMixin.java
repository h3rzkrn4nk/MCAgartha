package dev.agartha.mixin;

import dev.agartha.entity.WhalePlots;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pistons on a whale's deck push blocks, not people: those on the deck stand elsewhere than the plot, and
 * would be shoved by where they are in the world.
 */
@Mixin(PistonMovingBlockEntity.class)
abstract class PlotPistonMixin {
    @Inject(method = {"moveCollidedEntities", "moveStuckEntities"}, at = @At("HEAD"), cancellable = true)
    private static void agartha$whaleDeck(Level level, BlockPos pos, float progress, PistonMovingBlockEntity self, CallbackInfo ci) {
        if (WhalePlots.is(level)) ci.cancel();
    }
}
