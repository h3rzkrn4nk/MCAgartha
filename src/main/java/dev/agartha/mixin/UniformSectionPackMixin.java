package dev.agartha.mixin;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.IdMap;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.SingleValuePalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sections of a single block, such as the air that fills most of Agartha's 48 sections, are saved without writing out 4,096
 * equal numbers each: the save holds the block alone.
 */
@Mixin(PalettedContainer.class)
abstract class UniformSectionPackMixin<T> {
    @Shadow private volatile PalettedContainer.Data<T> data;

    @Inject(method = "pack", at = @At("HEAD"), cancellable = true, require = 0)
    private void agartha$uniform(IdMap<T> registry, PalettedContainer.Strategy strategy, CallbackInfoReturnable<PalettedContainerRO.PackedData<T>> cir) {
        if (data.palette() instanceof SingleValuePalette<T> single)
            cir.setReturnValue(new PalettedContainerRO.PackedData<>(List.of(single.valueFor(0)), Optional.empty()));
    }
}
