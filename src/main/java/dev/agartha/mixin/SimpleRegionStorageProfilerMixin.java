package dev.agartha.mixin;

import dev.agartha.Agartha;
import dev.agartha.world.WorldgenProfiler;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SimpleRegionStorage.class)
public abstract class SimpleRegionStorageProfilerMixin {
    static {
        Agartha.LOGGER.info("[AgarthaWorldgen] mixin injected SimpleRegionStorageProfilerMixin");
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void agartha$startRead(
        ChunkPos pos,
        CallbackInfoReturnable<CompletableFuture<Optional<CompoundTag>>> cir
    ) {
        if (WorldgenProfiler.isEnabled()) {
            agartha$readStart.set(System.nanoTime());
        }
    }

    private final ThreadLocal<Long> agartha$readStart = new ThreadLocal<>();

    @Inject(method = "read", at = @At("RETURN"))
    private void agartha$finishRead(
        ChunkPos pos,
        CallbackInfoReturnable<CompletableFuture<Optional<CompoundTag>>> cir
    ) {
        Long started = agartha$readStart.get();
        agartha$readStart.remove();
        if (!WorldgenProfiler.isEnabled() || started == null) return;
        CompletableFuture<Optional<CompoundTag>> future = cir.getReturnValue();
        if (future == null) return;
        future.whenComplete((result, error) -> WorldgenProfiler.recordDiskIoAt(
            "read", pos.x(), pos.z(), System.nanoTime() - started, error == null
        ));
    }

    private final ThreadLocal<Long> agartha$writeStart = new ThreadLocal<>();

    @Inject(method = "write(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/nbt/CompoundTag;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"))
    private void agartha$startWrite(
        ChunkPos pos,
        CompoundTag tag,
        CallbackInfoReturnable<CompletableFuture<Void>> cir
    ) {
        if (WorldgenProfiler.isEnabled()) agartha$writeStart.set(System.nanoTime());
    }

    @Inject(method = "write(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/nbt/CompoundTag;)Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
    private void agartha$finishWrite(
        ChunkPos pos,
        CompoundTag tag,
        CallbackInfoReturnable<CompletableFuture<Void>> cir
    ) {
        Long started = agartha$writeStart.get();
        agartha$writeStart.remove();
        if (!WorldgenProfiler.isEnabled() || started == null) return;
        CompletableFuture<Void> future = cir.getReturnValue();
        if (future == null) return;
        future.whenComplete((result, error) -> WorldgenProfiler.recordDiskIoAt(
            "write", pos.x(), pos.z(), System.nanoTime() - started, error == null
        ));
    }
}
