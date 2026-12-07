package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import net.minecraft.world.level.BlockAndTintGetter;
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
    // Sodium 0.6 and 0.8 for 1.21.1: fluidHeight(level, fluid, pos, direction) and
    // fluidCornerHeight(level, fluid, center, adjacent1, adjacent2, diagonal).
    @Inject(method = "fluidHeight", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void agartha$fullDreamWater(BlockAndTintGetter level, Fluid fluid, BlockPos pos,
                                        net.minecraft.core.Direction direction, CallbackInfoReturnable<Float> cir) {
        if (fluid.isSame(Fluids.WATER) && DreamClient.flatDreamWater()
                && level.getFluidState(pos).getType().isSame(fluid)) cir.setReturnValue(1.0F);
    }

    @Inject(method = "fluidCornerHeight", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void agartha$flatDreamWaterCorners(BlockAndTintGetter level, Fluid fluid, float center, float adjacent1,
                                               float adjacent2, BlockPos diagonal, CallbackInfoReturnable<Float> cir) {
        if (fluid.isSame(Fluids.WATER) && DreamClient.flatDreamWater()) cir.setReturnValue(1.0F);
    }
}
