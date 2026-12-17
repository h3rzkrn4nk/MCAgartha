package dev.agartha.mixin;

import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.material.MaterialRuleList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NoiseChunk.class)
abstract class NoiseChunkMaterialMixin {
    @Shadow @Final @Mutable private NoiseChunk.BlockStateFiller blockStateRule;

    // Without ore veins the list contains only the aquifer rule. Its result,
    // including null for default stone, is exactly the result of the list.
    // Unwrap it once per chunk instead of allocating an iterator for every block.
    @Inject(method = "<init>", at = @At("RETURN"))
    private void agartha$singleMaterialRule(CallbackInfo ci) {
        if (blockStateRule instanceof MaterialRuleList rules && rules.materialRuleList().size() == 1) {
            blockStateRule = rules.materialRuleList().getFirst();
        }
    }
}
