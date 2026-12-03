package dev.agartha.mixin;

import dev.agartha.world.VegetationGround;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No vegetation grows on top of Agartha's custom trees and giant mushrooms. */
@Mixin(ConfiguredFeature.class)
public abstract class ConfiguredFeatureVegetationMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void agartha$notOnCustomTrees(WorldGenLevel level, ChunkGenerator generator, RandomSource random,
            BlockPos origin, CallbackInfoReturnable<Boolean> cir) {
        if (VegetationGround.onCustomTree(level, generator, origin)) cir.setReturnValue(false);
    }
}
