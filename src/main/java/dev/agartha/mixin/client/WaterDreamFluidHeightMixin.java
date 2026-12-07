package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The water dream's ocean is built from still source blocks with voxel air pockets carved
 * into it. Vanilla lowers a water block's surface to 8/9 when air is above it and slopes the
 * corners towards air neighbors, which turns every pocket's floor into stepped, sloping
 * faces. In the astral dimension water is drawn as full cubes, so pocket walls are flush.
 */
@Mixin(FluidRenderer.class)
public abstract class WaterDreamFluidHeightMixin {
    @Inject(method = "getHeight(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/material/Fluid;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)F",
            at = @At("HEAD"), cancellable = true)
    private void agartha$fullDreamWater(BlockAndTintGetter level, Fluid fluid, BlockPos pos, BlockState state,
                                        FluidState fluidState, CallbackInfoReturnable<Float> cir) {
        if (fluidState.is(FluidTags.WATER) && fluid.isSame(fluidState.getType()) && DreamClient.flatDreamWater()) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "calculateAverageHeight", at = @At("HEAD"), cancellable = true)
    private void agartha$flatDreamWaterCorners(BlockAndTintGetter level, Fluid fluid, float center, float adjacent1,
                                               float adjacent2, BlockPos diagonal, CallbackInfoReturnable<Float> cir) {
        if (fluid.isSame(Fluids.WATER) && DreamClient.flatDreamWater()) cir.setReturnValue(1.0F);
    }
}
