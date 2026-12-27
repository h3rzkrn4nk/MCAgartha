package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurve;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sodium's chunk search may also step down again behind a hill (see {@link HollowCurveOcclusionMixin}). */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.occlusion.OcclusionCuller", remap = false)
public abstract class HollowCurveSodiumOcclusionMixin {
    /** Sodium's GraphDirectionSet bit for DOWN. */
    private static final int DOWN = 1;

    @Inject(method = {"getOutwardDirectionsRegular", "getOutwardDirectionsWide"}, at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void agartha$lookOverHills(SectionPos origin, @Coerce Object section, CallbackInfoReturnable<Integer> cir) {
        if (HollowCurve.active()) cir.setReturnValue(cir.getReturnValueI() | DOWN);
    }
}
