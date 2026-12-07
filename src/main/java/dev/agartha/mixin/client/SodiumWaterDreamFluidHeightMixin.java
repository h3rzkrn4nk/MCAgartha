package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sodium replaces the vanilla fluid renderer, so {@link WaterDreamFluidHeightMixin} never runs
 * there. The same rule for Sodium: in the astral dimension water is drawn as full cubes, so the
 * water dream's air pockets have flat, flush walls instead of lowered, sloped surfaces.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
public abstract class SodiumWaterDreamFluidHeightMixin {
    @Inject(method = "sampleFluidHeight(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/material/Fluid;Lnet/minecraft/core/BlockPos;)F",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void agartha$fullDreamWater(BlockAndTintGetter level, Fluid fluid, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (fluid.isSame(Fluids.WATER) && DreamClient.flatDreamWater()
                && level.getFluidState(pos).getType().isSame(fluid)) cir.setReturnValue(1.0F);
    }

    @Inject(method = "fluidCornerHeight", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void agartha$flatDreamWaterCorners(BlockAndTintGetter level, BlockPos pos, Fluid fluid, float fluidHeight,
                                               net.minecraft.core.Direction first, net.minecraft.core.Direction second,
                                               float firstHeight, float secondHeight, boolean firstExposed,
                                               boolean secondExposed, CallbackInfoReturnable<Float> cir) {
        if (fluid.isSame(Fluids.WATER) && DreamClient.flatDreamWater()) cir.setReturnValue(1.0F);
    }
}
