package dev.agartha.mixin;

import dev.agartha.world.SurfaceBiomeDispatch;
import java.util.List;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hands long runs of biome tests to {@link SurfaceBiomeDispatch}; the blocks placed are unchanged. */
@Mixin(SurfaceRules.SequenceRuleSource.class)
public abstract class SurfaceSequenceDispatchMixin {
    @Shadow @Final private List<SurfaceRules.RuleSource> sequence;

    @Inject(method = "apply(Lnet/minecraft/world/level/levelgen/SurfaceRules$Context;)Lnet/minecraft/world/level/levelgen/SurfaceRules$SurfaceRule;",
            at = @At("HEAD"), cancellable = true)
    private void agartha$dispatchBiomes(SurfaceRules.Context context, CallbackInfoReturnable<SurfaceRules.SurfaceRule> cir) {
        SurfaceRules.SurfaceRule rule = SurfaceBiomeDispatch.apply(sequence, context);
        if (rule != null) cir.setReturnValue(rule);
    }
}
