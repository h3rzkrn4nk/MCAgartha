package dev.agartha.mixin;

import dev.agartha.entity.WhalePlots;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a sign, campfire or the like in the plot of a whale's deck shows is sent to those who see the whale. */
@Mixin(ServerChunkCache.class)
abstract class PlotChangesMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Inject(method = "blockChanged", at = @At("HEAD"))
    private void agartha$whaleDeck(BlockPos pos, CallbackInfo ci) {
        if (WhalePlots.is(level)) WhalePlots.touched(pos);
    }
}
