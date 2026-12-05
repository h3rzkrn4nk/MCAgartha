package dev.agartha.mixin;

import dev.agartha.Agartha;
import dev.agartha.world.ChunkStageTimings;
import dev.agartha.world.WorldgenProfiler;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkStep.class)
public abstract class ChunkStepProfilerMixin {
    private static final ThreadLocal<ChunkStageTimings.StepStarted> AGARTHA_STEP_START = new ThreadLocal<>();

    static {
        Agartha.LOGGER.info("[AgarthaWorldgen] mixin injected ChunkStepProfilerMixin");
    }

    @Inject(
        method = "apply(Lnet/minecraft/world/level/chunk/status/WorldGenContext;Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;",
        at = @At("HEAD")
    )
    private void agartha$startStep(
        WorldGenContext context,
        StaticCache2D<GenerationChunkHolder> cache,
        ChunkAccess input,
        CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir
    ) {
        if (WorldgenProfiler.isEnabled()) {
            AGARTHA_STEP_START.set(new ChunkStageTimings.StepStarted(
                System.nanoTime(),
                input.getPos().x,
                input.getPos().z
            ));
        }
    }

    @Inject(
        method = "apply(Lnet/minecraft/world/level/chunk/status/WorldGenContext;Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;",
        at = @At("RETURN")
    )
    private void agartha$finishStep(
        WorldGenContext context,
        StaticCache2D<GenerationChunkHolder> cache,
        ChunkAccess input,
        CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir
    ) {
        ChunkStageTimings.StepStarted timing = AGARTHA_STEP_START.get();
        AGARTHA_STEP_START.remove();
        if (!WorldgenProfiler.isEnabled() || timing == null) return;

        CompletableFuture<ChunkAccess> future = cir.getReturnValue();
        if (future == null) return;

        long directElapsed = System.nanoTime() - timing.startedNanos();
        long finalStarted = timing.startedNanos();
        ChunkStep step = (ChunkStep)(Object)this;
        String rawStageName = step.targetStatus().getName();
        final String stageName = rawStageName.contains(":")
            ? rawStageName.substring(rawStageName.lastIndexOf(':') + 1)
            : rawStageName;
        int directRadius = step.directDependencies().getRadius();
        int accumulatedRadius = step.accumulatedDependencies().getRadius();
        future.whenComplete((result, error) -> {
            long wallElapsed = System.nanoTime() - finalStarted;
            long waitElapsed = Math.max(0, wallElapsed - directElapsed);
            WorldgenProfiler.recordChunkStageParts(
                stageName,
                timing.chunkX(),
                timing.chunkZ(),
                directElapsed,
                waitElapsed,
                wallElapsed,
                directRadius,
                accumulatedRadius,
                error == null
            );
        });
    }

}
