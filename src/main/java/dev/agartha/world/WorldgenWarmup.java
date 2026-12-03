package dev.agartha.world;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Warms a square region of chunks to {@link ChunkStatus#FULL} and reports per-chunk readiness.
 *
 * <p>Each requested chunk is tracked by coordinate and terminal state. A chunk that fails to
 * generate is not counted as ready, so reported progress is monotonic, bounded, and only reaches
 * the total when every chunk succeeds. The returned future completes exceptionally if any chunk
 * fails.
 */
public final class WorldgenWarmup {
    private static final long PROGRESS_EMIT_INTERVAL_NS = 200_000_000L;

    private WorldgenWarmup() {}

    /**
     * Warmup progress callback, invoked on the server thread at a throttled cadence and
     * immediately when the region finishes. {@code completed} is the count of chunks that finished
     * successfully (failed chunks are excluded); {@code completedChunks} holds their packed
     * coordinates as {@code (chunkX << 32) | (chunkZ & 0xffffffff)}.
     */
    @FunctionalInterface
    public interface ProgressListener {
        void onProgress(int completed, int total, List<Long> completedChunks);
    }

    public static CompletableFuture<Void> warmRegion(
        ServerLevel level,
        BlockPos center,
        int radiusChunks,
        String transferStage
    ) {
        return warmRegion(level, center, radiusChunks, transferStage, null);
    }

    public static CompletableFuture<Void> warmRegion(
        ServerLevel level,
        BlockPos center,
        int radiusChunks,
        String transferStage,
        ProgressListener progressListener
    ) {
        long started = System.nanoTime();
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        int total = (radiusChunks * 2 + 1) * (radiusChunks * 2 + 1);
        Set<Long> completed = ConcurrentHashMap.newKeySet();
        AtomicInteger done = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();
        long[] nextEmit = {System.nanoTime()};
        CompletableFuture<Void> warmup = new CompletableFuture<>();

        for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
            for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
                int chunkX = centerChunkX + dx;
                int chunkZ = centerChunkZ + dz;
                long packed = ((long) chunkX << 32) | (chunkZ & 0xffffffffL);
                CompletableFuture<?> future = level.getChunkSource().getChunkFuture(
                    chunkX,
                    chunkZ,
                    ChunkStatus.FULL,
                    true
                );
                future.whenComplete((result, error) -> {
                    if (error != null) {
                        failures.incrementAndGet();
                    } else {
                        completed.add(packed);
                    }
                    boolean allDone = done.incrementAndGet() == total;
                    long now = System.nanoTime();
                    if (progressListener != null && (allDone || now >= nextEmit[0])) {
                        nextEmit[0] = now + PROGRESS_EMIT_INTERVAL_NS;
                        int completedCount = completed.size();
                        List<Long> snapshot = completed.stream().toList();
                        level.getServer().execute(() ->
                            progressListener.onProgress(completedCount, total, snapshot));
                    }
                    if (allDone) {
                        if (failures.get() > 0) {
                            warmup.completeExceptionally(
                                new WarmupFailedException(failures.get(), total));
                        } else {
                            warmup.complete(null);
                        }
                    }
                });
            }
        }

        warmup.whenComplete((result, error) -> {
            WorldgenProfiler.recordTransfer(
                transferStage,
                System.nanoTime() - started,
                error == null
            );
        });
        return warmup;
    }

    /** Raised when one or more warmup chunks fail to generate. */
    public static final class WarmupFailedException extends Exception {
        private final int failedChunks;
        private final int totalChunks;

        public WarmupFailedException(int failedChunks, int totalChunks) {
            super(failedChunks + " of " + totalChunks + " warmup chunks failed to generate");
            this.failedChunks = failedChunks;
            this.totalChunks = totalChunks;
        }

        public int failedChunks() {
            return failedChunks;
        }

        public int totalChunks() {
            return totalChunks;
        }
    }
}
