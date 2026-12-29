package dev.agartha.mixin;

import java.lang.invoke.VarHandle;
import net.minecraft.util.CrudeIncrementalIntIdentityHashBiMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The map behind {@link HashMapPaletteRaceMixin} replaces its arrays when it grows: they are filled before a reader
 *  on another thread can see them. */
@Mixin(CrudeIncrementalIntIdentityHashBiMap.class)
public abstract class PaletteMapGrowMixin {
    @Inject(method = "grow", at = @At(value = "FIELD", target = "Lnet/minecraft/util/CrudeIncrementalIntIdentityHashBiMap;keys:[Ljava/lang/Object;", opcode = 181), require = 0)
    private void agartha$publishArrays(int newSize, CallbackInfo ci) {
        VarHandle.releaseFence();
    }
}
