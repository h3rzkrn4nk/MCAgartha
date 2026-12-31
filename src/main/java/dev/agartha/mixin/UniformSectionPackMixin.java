package dev.agartha.mixin;

import net.minecraft.util.BitStorage;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PaletteResize;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.SingleValuePalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sections of a single block, such as the air that fills most of Agartha's 48 sections, are saved without writing out 4,096
 * equal numbers each: these are always zero, and the callers only read them.
 */
@Mixin(PalettedContainer.class)
abstract class UniformSectionPackMixin {
    @Unique private static final int[] AGARTHA$BLOCKS = new int[4096], AGARTHA$BIOMES = new int[64];

    @Inject(method = "reencodeContents", at = @At("HEAD"), cancellable = true, require = 0)
    private static <T> void agartha$uniform(BitStorage storage, Palette<T> from, Palette<T> to, CallbackInfoReturnable<int[]> cir) {
        if (!(from instanceof SingleValuePalette)) return;
        int size = storage.getSize();
        int[] zeros = size == AGARTHA$BLOCKS.length ? AGARTHA$BLOCKS : size == AGARTHA$BIOMES.length ? AGARTHA$BIOMES : null;
        if (zeros != null && to.idFor(from.valueFor(0), PaletteResize.noResizeExpected()) == 0) cir.setReturnValue(zeros);
    }
}
