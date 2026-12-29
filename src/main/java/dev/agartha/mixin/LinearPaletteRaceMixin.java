package dev.agartha.mixin;

import java.lang.invoke.VarHandle;
import net.minecraft.world.level.chunk.LinearPalette;
import net.minecraft.world.level.chunk.PaletteResize;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the light engine read a chunk section while a feature writes into it.
 *
 * <p>Features may write one chunk out, and light spreads into neighbours that are still written to, on another thread.
 * A writer adds the new block to the palette ({@code values}, {@code size}) and then stores its index in the section's
 * bits, all with plain writes. Processors with weak memory ordering, such as Apple Silicon, may show the reader the
 * index before the palette entry. The read then throws MissingPaletteEntryException, and world generation hangs
 * ({@link ThreadedLevelLightEngineMixin}).
 *
 * <p>The fix orders the two: a release fence after a new entry, before its index can be stored, and an acquire fence in
 * the reader. The reader needs its fence only when the entry seems to be missing, because an index it has read can only
 * come after the entry. Every other read costs what it did before. {@link HashMapPaletteRaceMixin} does the same for
 * larger palettes. PaletteRace checks both in a running game.
 */
@Mixin(LinearPalette.class)
public abstract class LinearPaletteRaceMixin<T> {
    @Shadow @Final private T[] values;
    @Shadow private int size;

    /** After a new entry: the second return is the one that follows {@code size++}. */
    @Inject(method = "idFor", at = @At(value = "RETURN", ordinal = 1), require = 0)
    private void agartha$publishEntry(T value, PaletteResize<T> resizeHandler, CallbackInfoReturnable<Integer> cir) {
        VarHandle.releaseFence();
    }

    @Inject(method = "valueFor", at = @At(value = "NEW", target = "net/minecraft/world/level/chunk/MissingPaletteEntryException"), cancellable = true, require = 0)
    private void agartha$readAgain(int index, CallbackInfoReturnable<T> cir) {
        VarHandle.acquireFence();
        if (index >= 0 && index < size && values[index] != null) cir.setReturnValue(values[index]);
    }
}
