package dev.agartha.world;

/**
 * Timing records for the chunk stage profiler mixins (ChunkMapProfilerMixin,
 * ChunkStepProfilerMixin). They live outside the mixin package: Mixin 0.8 refuses to load
 * a class from a mixin package, nested records included.
 */
public final class ChunkStageTimings {
    private ChunkStageTimings() {
    }

    /** One chunk's pass through one generation stage. */
    public record Key(int chunkX, int chunkZ, String stage) {
    }

    /** When a stage started (ChunkMap.applyStep). */
    public record Started(long startedNanos) {
    }

    /** When a step started on a chunk (ChunkStep.apply). */
    public record StepStarted(long startedNanos, int chunkX, int chunkZ) {
    }
}
