package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.client.hollow.HollowCurve;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla skips chunk sections it can prove hidden, assuming sight lines are straight. In the bent
 * world a straight look over a hill comes down behind it again, so both proofs follow the bend.
 */
@Mixin(SectionOcclusionGraph.class)
public abstract class HollowCurveOcclusionMixin {
    /** Asked before stepping {@code opposite}'s way back: up, then down again over a hill is allowed. */
    @WrapOperation(method = "runUpdates", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph$Node;hasDirection(Lnet/minecraft/core/Direction;)Z"))
    private boolean agartha$lookOverHills(SectionOcclusionGraph.Node node, Direction opposite, Operation<Boolean> original,
                                          @Local(ordinal = 0) SectionRenderDispatcher.RenderSection section) {
        boolean backwards = original.call(node, opposite);
        if (!backwards || opposite != Direction.UP) return backwards;
        BlockPos origin = section.getRenderOrigin();
        return !HollowCurve.seesOverHills(origin.getX() + 8, origin.getZ() + 8);
    }

    /** The sections on the way to the camera are looked up along the sight line, which runs above the straight one. */
    @WrapOperation(method = "runUpdates", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;containing(DDD)Lnet/minecraft/core/BlockPos;"))
    private BlockPos agartha$followSight(double x, double y, double z, Operation<BlockPos> original,
                                         @Local(ordinal = 0) SectionRenderDispatcher.RenderSection section) {
        if (HollowCurve.active()) {
            BlockPos origin = section.getRenderOrigin();
            double target = Math.hypot(origin.getX() + 8 - HollowCurve.cameraX(), origin.getZ() + 8 - HollowCurve.cameraZ());
            y += HollowCurve.sightRise(Math.hypot(x - HollowCurve.cameraX(), z - HollowCurve.cameraZ()), target);
        }
        return original.call(x, y, z);
    }
}
