package dev.agartha.mixin;

import dev.agartha.Agartha;
import dev.agartha.world.WorldgenProfiler;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheProfilerMixin {
    static {
        Agartha.LOGGER.info("[AgarthaWorldgen] mixin injected ServerChunkCacheProfilerMixin");
    }

    private final ThreadLocal<Long> agartha$requestStart = new ThreadLocal<>();

    @Inject(method = "getChunkFuture", at = @At("HEAD"))
    private void agartha$startChunkRequest(
        int chunkX,
        int chunkZ,
        ChunkStatus status,
        boolean create,
        CallbackInfoReturnable<CompletableFuture<ChunkResult<ChunkAccess>>> cir
    ) {
        if (WorldgenProfiler.isEnabled()) {
            agartha$requestStart.set(System.nanoTime());
            WorldgenProfiler.recordChunkRequestStarted();
        }
    }

    @Inject(method = "getChunkFuture", at = @At("RETURN"))
    private void agartha$finishChunkRequest(
        int chunkX,
        int chunkZ,
        ChunkStatus status,
        boolean create,
        CallbackInfoReturnable<CompletableFuture<ChunkResult<ChunkAccess>>> cir
    ) {
        Long started = agartha$requestStart.get();
        agartha$requestStart.remove();
        if (!WorldgenProfiler.isEnabled() || started == null) return;

        CompletableFuture<ChunkResult<ChunkAccess>> future = cir.getReturnValue();
        if (future == null) return;
        future.whenComplete((result, error) -> WorldgenProfiler.recordChunkRequest(
            status.getName(), chunkX, chunkZ, System.nanoTime() - started, error == null
        ));
    }
}
