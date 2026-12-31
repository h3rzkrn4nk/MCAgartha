package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.client.hollow.HollowCurve;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Vanilla skips chunk sections it can prove hidden, assuming sight lines are straight. In the bent
 * world a straight look over a hill comes down behind it again, so both proofs follow the bend.
 */
@Mixin(SectionOcclusionGraph.class)
public abstract class HollowCurveOcclusionMixin {
    // Both are asked thousands of times a frame, so neither may create objects: @WrapOperation would box every number.

    /** Asked before stepping {@code direction}'s way: up, then down again over a hill is allowed. */
    @ModifyExpressionValue(method = "runUpdates", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph$Node;hasDirection(Lnet/minecraft/core/Direction;)Z"))
    private boolean agartha$lookOverHills(boolean backwards, @Local(ordinal = 0) Direction direction,
                                          @Local(ordinal = 0) SectionRenderDispatcher.RenderSection section) {
        if (!backwards || direction != Direction.DOWN) return backwards;
        BlockPos origin = section.getRenderOrigin();
        return !HollowCurve.seesOverHills(origin.getX() + 8, origin.getZ() + 8);
    }

    /** The sections on the way to the camera are looked up along the sight line, which runs above the straight one. */
    @ModifyArg(method = "runUpdates", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;containing(DDD)Lnet/minecraft/core/BlockPos;"))
    private double agartha$followSight(double x, double y, double z, @Local(ordinal = 0) SectionRenderDispatcher.RenderSection section) {
        if (!HollowCurve.active()) return y;
        BlockPos origin = section.getRenderOrigin();
        double target = agartha$length(origin.getX() + 8 - HollowCurve.cameraX(), origin.getZ() + 8 - HollowCurve.cameraZ());
        return y + HollowCurve.sightRise(agartha$length(x - HollowCurve.cameraX(), z - HollowCurve.cameraZ()), target);
    }

    @Unique
    private static double agartha$length(double x, double z) {
        return Math.sqrt(x * x + z * z);
    }
}
