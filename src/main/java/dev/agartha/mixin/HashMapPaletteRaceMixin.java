package dev.agartha.mixin;

import java.lang.invoke.VarHandle;
import net.minecraft.util.CrudeIncrementalIntIdentityHashBiMap;
import net.minecraft.world.level.chunk.HashMapPalette;
import net.minecraft.world.level.chunk.PaletteResize;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** {@link LinearPaletteRaceMixin} for sections with more than 16 different blocks. */
@Mixin(HashMapPalette.class)
public abstract class HashMapPaletteRaceMixin<T> {
    @Shadow @Final private CrudeIncrementalIntIdentityHashBiMap<T> values;

    @Inject(method = "idFor", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/CrudeIncrementalIntIdentityHashBiMap;add(Ljava/lang/Object;)I", shift = At.Shift.AFTER), require = 0)
    private void agartha$publishEntry(T value, PaletteResize<T> resizeHandler, CallbackInfoReturnable<Integer> cir) {
        VarHandle.releaseFence();
    }

    @Inject(method = "valueFor", at = @At(value = "NEW", target = "net/minecraft/world/level/chunk/MissingPaletteEntryException"), cancellable = true, require = 0)
    private void agartha$readAgain(int index, CallbackInfoReturnable<T> cir) {
        VarHandle.acquireFence();
        T value = values.byId(index);
        if (value != null) cir.setReturnValue(value);
    }
}
