package dev.agartha.mixin;

import dev.agartha.world.WorldgenProfiler;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkMap.class)
public abstract class ChunkMapProfilerMixin {
    static {
        dev.agartha.Agartha.LOGGER.info("[AgarthaWorldgen] mixin injected ChunkMapProfilerMixin");
    }

    private static final ConcurrentHashMap<ChunkStageKey, StageTiming> AGARTHA_STAGE_STARTS =
        new ConcurrentHashMap<>();

    @Inject(method = "applyStep(Lnet/minecraft/server/level/GenerationChunkHolder;Lnet/minecraft/world/level/chunk/status/ChunkStep;Lnet/minecraft/util/StaticCache2D;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"))
    private void agartha$startChunkStage(
        GenerationChunkHolder holder,
        ChunkStep step,
        StaticCache2D<GenerationChunkHolder> cache,
        CallbackInfoReturnable<CompletableFuture<ChunkResult<ChunkAccess>>> cir
    ) {
        if (WorldgenProfiler.isEnabled()) {
            AGARTHA_STAGE_STARTS.put(
                new ChunkStageKey(holder.getPos().x(), holder.getPos().z(), step.targetStatus().getName()),
                new StageTiming(System.nanoTime())
            );
        }
    }

    @Inject(method = "applyStep(Lnet/minecraft/server/level/GenerationChunkHolder;Lnet/minecraft/world/level/chunk/status/ChunkStep;Lnet/minecraft/util/StaticCache2D;)Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
    private void agartha$finishChunkStage(
        GenerationChunkHolder holder,
        ChunkStep step,
        StaticCache2D<GenerationChunkHolder> cache,
        CallbackInfoReturnable<CompletableFuture<ChunkResult<ChunkAccess>>> cir
    ) {
        if (!WorldgenProfiler.isEnabled()) {
            return;
        }

        ChunkStageKey key = new ChunkStageKey(
            holder.getPos().x(),
            holder.getPos().z(),
            step.targetStatus().getName()
        );
        StageTiming started = AGARTHA_STAGE_STARTS.remove(key);
        if (started == null) {
            return;
        }

        long directElapsed = System.nanoTime() - started.startedNanos();
        CompletableFuture<ChunkResult<ChunkAccess>> future = cir.getReturnValue();
        if (future == null) {
            return;
        }
        String stageName = key.stage.substring(key.stage.lastIndexOf(':') + 1);
        int directRadius = step.directDependencies().getRadius();
        int accumulatedRadius = step.accumulatedDependencies().getRadius();
        future.whenComplete((result, error) -> {
            long wallElapsed = System.nanoTime() - started.startedNanos();
            long waitElapsed = Math.max(0, wallElapsed - directElapsed);
            if (isRequestedStage(stageName)) {
                WorldgenProfiler.recordChunkStageParts(
                    stageName,
                    key.chunkX,
                    key.chunkZ,
                    directElapsed,
                    waitElapsed,
                    wallElapsed,
                    directRadius,
                    accumulatedRadius,
                    error == null
                );
            } else {
                WorldgenProfiler.recordChunkStage(
                    stageName, key.chunkX, key.chunkZ, wallElapsed, error == null);
            }
        });
    }

    private static boolean isRequestedStage(String stageName) {
        return switch (stageName) {
            case "noise", "surface", "features", "carvers",
                 "initialize_light", "light", "full" -> true;
            default -> false;
        };
    }

    private record ChunkStageKey(int chunkX, int chunkZ, String stage) {}
    private record StageTiming(long startedNanos) {}
}
