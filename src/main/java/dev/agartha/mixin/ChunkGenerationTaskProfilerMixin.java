package dev.agartha.mixin;

import dev.agartha.Agartha;
import dev.agartha.world.WorldgenProfiler;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkGenerationTask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGenerationTask.class)
public abstract class ChunkGenerationTaskProfilerMixin {
    static {
        Agartha.LOGGER.info("[AgarthaWorldgen] mixin injected ChunkGenerationTaskProfilerMixin");
    }

    private final ThreadLocal<Long> agartha$taskStart = new ThreadLocal<>();

    @Inject(method = "runUntilWait", at = @At("HEAD"))
    private void agartha$beginChunkGenerationTask(CallbackInfoReturnable<CompletableFuture<?>> cir) {
        if (WorldgenProfiler.isEnabled()) {
            agartha$taskStart.set(System.nanoTime());
            WorldgenProfiler.beginChunkTask();
        }
    }

    @Inject(method = "runUntilWait", at = @At("RETURN"))
    private void agartha$endChunkGenerationTask(CallbackInfoReturnable<CompletableFuture<?>> cir) {
        Long started = agartha$taskStart.get();
        agartha$taskStart.remove();
        if (!WorldgenProfiler.isEnabled() || started == null) {
            return;
        }
        CompletableFuture<?> future = cir.getReturnValue();
        Runnable end = () -> {
            WorldgenProfiler.recordChunkTaskStatus(
                ((ChunkGenerationTask)(Object)this).targetStatus.getName(),
                ((ChunkGenerationTask)(Object)this).getCenter().getPos().x(),
                ((ChunkGenerationTask)(Object)this).getCenter().getPos().z(),
                System.nanoTime() - started,
                true
            );
            WorldgenProfiler.endChunkTask();
        };
        if (future == null) {
            end.run();
        } else {
            future.whenComplete((result, error) -> {
                if (error != null) {
                    WorldgenProfiler.recordChunkTaskStatus(
                        ((ChunkGenerationTask)(Object)this).targetStatus.getName(),
                        ((ChunkGenerationTask)(Object)this).getCenter().getPos().x(),
                        ((ChunkGenerationTask)(Object)this).getCenter().getPos().z(),
                        System.nanoTime() - started,
                        false
                    );
                } else {
                    end.run();
                }
                WorldgenProfiler.endChunkTask();
            });
        }
    }
}
