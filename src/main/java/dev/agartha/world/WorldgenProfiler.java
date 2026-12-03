package dev.agartha.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;
import java.util.concurrent.TimeUnit;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

public final class WorldgenProfiler {
    private static final AtomicBoolean ENABLED = new AtomicBoolean();
    private static final ConcurrentHashMap<String, FeatureTiming> TIMINGS = new ConcurrentHashMap<>();
    private static final AtomicLong START_NANOS = new AtomicLong();
    private static final AtomicLong LIVE_INTERVAL_NANOS = new AtomicLong(TimeUnit.SECONDS.toNanos(10));
    private static final AtomicLong NEXT_LIVE_REPORT_NANOS = new AtomicLong();
    private static final ConcurrentHashMap<String, FeatureTiming> CHUNK_STAGES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, FeatureTiming> CHUNK_STAGE_DIRECT = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, FeatureTiming> CHUNK_STAGE_WAIT = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, DependencySnapshot> CHUNK_STAGE_DEPENDENCIES = new ConcurrentHashMap<>();
    private static final AtomicLong TICK_START_NANOS = new AtomicLong();
    private static final AtomicLong WINDOW_TICK_START_NANOS = new AtomicLong();
    private static final AtomicLong WINDOW_TICK_END_NANOS = new AtomicLong();
    private static final AtomicLong TICK_CALLS = new AtomicLong();
    private static final AtomicLong TICK_TOTAL_NANOS = new AtomicLong();
    private static final AtomicLong TICK_MAX_NANOS = new AtomicLong();
    private static final AtomicLong TICK_OVER_TWENTY_MS = new AtomicLong();
    private static final AtomicLong TICK_OVER_FIFTY_MS = new AtomicLong();
    private static final AtomicLong WINDOW_PENDING_TASKS = new AtomicLong();
    private static final AtomicLong WINDOW_PENDING_SAMPLES = new AtomicLong();
    private static final AtomicLong WINDOW_LOADED_CHUNKS = new AtomicLong();
    private static final AtomicReference<SlowestChunk> SLOWEST_CHUNK = new AtomicReference<>();
    private static final ConcurrentHashMap<String, FeatureTiming> SERVER_CHUNK_REQUESTS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, FeatureTiming> DISK_IO = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, FeatureTiming> CLIENT_CHUNK = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, FeatureTiming> SECTION_COMPILE = new ConcurrentHashMap<>();
    private static final AtomicLong ACTIVE_CHUNK_TASKS = new AtomicLong();
    private static final AtomicLong MAX_ACTIVE_CHUNK_TASKS = new AtomicLong();
    private static final AtomicLong WINDOW_COMPLETED_CHUNKS = new AtomicLong();
    private static final AtomicLong WINDOW_REQUESTED_CHUNKS = new AtomicLong();
    private static final AtomicLong WINDOW_SERVER_MAIN_PENDING = new AtomicLong();
    private static final ConcurrentHashMap<String, FeatureTiming> TRANSFER_TIMINGS = new ConcurrentHashMap<>();
    private static final AtomicLong CLIENT_FPS_WINDOW = new AtomicLong();
    private static final AtomicLong CLIENT_FRAME_SAMPLES = new AtomicLong();
    private static final AtomicLong CLIENT_FRAME_MAX_NANOS = new AtomicLong();
    private static final AtomicLong CLIENT_COMPILE_QUEUE_MAX = new AtomicLong();
    private static final AtomicLong CLIENT_FREE_BUFFERS_MIN = new AtomicLong(Long.MAX_VALUE);
    private static final AtomicLong CLIENT_GPU_UTILIZATION_MAX = new AtomicLong();
    private static final ConcurrentHashMap<String, FeatureTiming> CHUNK_TASK_STATUSES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, LevelSnapshot> LEVEL_SNAPSHOTS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Long, AtomicLong> WORKER_CPU_PREVIOUS = new ConcurrentHashMap<>();
    private static final AtomicLong MAIN_THREAD_CPU_PREVIOUS = new AtomicLong();
    private static final long[] LATENCY_LIMITS_NANOS = {
        TimeUnit.MILLISECONDS.toNanos(1),
        TimeUnit.MILLISECONDS.toNanos(5),
        TimeUnit.MILLISECONDS.toNanos(20)
    };

    private WorldgenProfiler() {
    }

    public static void start() {
        start(10);
    }

    public static void start(int intervalSeconds) {
        TIMINGS.clear();
        CHUNK_STAGES.clear();
        TICK_CALLS.set(0);
        TICK_TOTAL_NANOS.set(0);
        TICK_MAX_NANOS.set(0);
        TICK_OVER_TWENTY_MS.set(0);
        TICK_OVER_FIFTY_MS.set(0);
        WINDOW_PENDING_TASKS.set(0);
        WINDOW_PENDING_SAMPLES.set(0);
        WINDOW_LOADED_CHUNKS.set(0);
        SLOWEST_CHUNK.set(null);
        SERVER_CHUNK_REQUESTS.clear();
        DISK_IO.clear();
        CLIENT_CHUNK.clear();
        SECTION_COMPILE.clear();
        ACTIVE_CHUNK_TASKS.set(0);
        MAX_ACTIVE_CHUNK_TASKS.set(0);
        WINDOW_COMPLETED_CHUNKS.set(0);
        WINDOW_REQUESTED_CHUNKS.set(0);
        WINDOW_SERVER_MAIN_PENDING.set(0);
        TRANSFER_TIMINGS.clear();
        CLIENT_FPS_WINDOW.set(0);
        CLIENT_FRAME_SAMPLES.set(0);
        CLIENT_FRAME_MAX_NANOS.set(0);
        CLIENT_COMPILE_QUEUE_MAX.set(0);
        CLIENT_FREE_BUFFERS_MIN.set(Long.MAX_VALUE);
        CLIENT_GPU_UTILIZATION_MAX.set(0);
        CHUNK_TASK_STATUSES.clear();
        CHUNK_STAGE_DIRECT.clear();
        CHUNK_STAGE_WAIT.clear();
        CHUNK_STAGE_DEPENDENCIES.clear();
        LEVEL_SNAPSHOTS.clear();
        WORKER_CPU_PREVIOUS.clear();
        MAIN_THREAD_CPU_PREVIOUS.set(0);
        long now = System.nanoTime();
        START_NANOS.set(now);
        LIVE_INTERVAL_NANOS.set(TimeUnit.SECONDS.toNanos(intervalSeconds));
        NEXT_LIVE_REPORT_NANOS.set(now + LIVE_INTERVAL_NANOS.get());
        ENABLED.set(true);
    }

    public static void stop() {
        ENABLED.set(false);
    }

    public static void reset() {
        TIMINGS.clear();
        CHUNK_STAGES.clear();
        TICK_CALLS.set(0);
        TICK_TOTAL_NANOS.set(0);
        TICK_MAX_NANOS.set(0);
        TICK_OVER_TWENTY_MS.set(0);
        TICK_OVER_FIFTY_MS.set(0);
        WINDOW_PENDING_TASKS.set(0);
        WINDOW_PENDING_SAMPLES.set(0);
        WINDOW_LOADED_CHUNKS.set(0);
        SLOWEST_CHUNK.set(null);
        SERVER_CHUNK_REQUESTS.clear();
        DISK_IO.clear();
        CLIENT_CHUNK.clear();
        SECTION_COMPILE.clear();
        ACTIVE_CHUNK_TASKS.set(0);
        MAX_ACTIVE_CHUNK_TASKS.set(0);
        WINDOW_COMPLETED_CHUNKS.set(0);
        WINDOW_REQUESTED_CHUNKS.set(0);
        WINDOW_SERVER_MAIN_PENDING.set(0);
        TRANSFER_TIMINGS.clear();
        CLIENT_FPS_WINDOW.set(0);
        CLIENT_FRAME_SAMPLES.set(0);
        CLIENT_FRAME_MAX_NANOS.set(0);
        CLIENT_COMPILE_QUEUE_MAX.set(0);
        CLIENT_FREE_BUFFERS_MIN.set(Long.MAX_VALUE);
        CLIENT_GPU_UTILIZATION_MAX.set(0);
        CHUNK_TASK_STATUSES.clear();
        CHUNK_STAGE_DIRECT.clear();
        CHUNK_STAGE_WAIT.clear();
        CHUNK_STAGE_DEPENDENCIES.clear();
        LEVEL_SNAPSHOTS.clear();
        WORKER_CPU_PREVIOUS.clear();
        MAIN_THREAD_CPU_PREVIOUS.set(0);
        long now = System.nanoTime();
        START_NANOS.set(now);
        NEXT_LIVE_REPORT_NANOS.set(now + LIVE_INTERVAL_NANOS.get());
    }

    public static boolean isEnabled() {
        return ENABLED.get();
    }

    public static long liveIntervalSeconds() {
        return TimeUnit.NANOSECONDS.toSeconds(LIVE_INTERVAL_NANOS.get());
    }

    public static long elapsedSeconds() {
        long startNanos = START_NANOS.get();
        return startNanos == 0 ? 0 : TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startNanos);
    }

    public static <T> T measure(String name, Supplier<T> operation) {
        if (!ENABLED.get()) {
            return operation.get();
        }

        long startNanos = System.nanoTime();
        boolean succeeded = false;
        try {
            T result = operation.get();
            succeeded = true;
            return result;
        } finally {
            long elapsedNanos = System.nanoTime() - startNanos;
            TIMINGS.computeIfAbsent(name, key -> new FeatureTiming()).record(elapsedNanos, succeeded);
            logLiveIntervalIfDue(System.nanoTime());
        }
    }

    public static void onServerTickPre() {
        if (ENABLED.get()) {
            TICK_START_NANOS.set(System.nanoTime());
            if (WINDOW_TICK_START_NANOS.get() == 0) {
                WINDOW_TICK_START_NANOS.set(System.nanoTime());
            }
        }
    }

    public static void onServerTickPost(int pendingTasks, int loadedChunks, int serverMainPending) {
        if (!ENABLED.get()) {
            return;
        }
        long started = TICK_START_NANOS.get();
        if (started != 0) {
            long elapsed = System.nanoTime() - started;
            TICK_CALLS.incrementAndGet();
            TICK_TOTAL_NANOS.addAndGet(elapsed);
            TICK_MAX_NANOS.accumulateAndGet(elapsed, Math::max);
            if (elapsed >= TimeUnit.MILLISECONDS.toNanos(20)) {
                TICK_OVER_TWENTY_MS.incrementAndGet();
            }
            if (elapsed >= TimeUnit.MILLISECONDS.toNanos(50)) {
                TICK_OVER_FIFTY_MS.incrementAndGet();
            }
            TICK_START_NANOS.set(0);
        }
        WINDOW_PENDING_TASKS.addAndGet(pendingTasks);
        WINDOW_SERVER_MAIN_PENDING.accumulateAndGet(serverMainPending, Math::max);
        WINDOW_PENDING_SAMPLES.incrementAndGet();
        WINDOW_LOADED_CHUNKS.accumulateAndGet(loadedChunks, Math::max);
        logLiveIntervalIfDue(System.nanoTime());
    }

    public static void recordChunkRequest(String status, int chunkX, int chunkZ, long elapsedNanos, boolean succeeded) {
        if (!ENABLED.get()) return;
        SERVER_CHUNK_REQUESTS.computeIfAbsent(status, key -> new FeatureTiming())
            .record(elapsedNanos, succeeded);
        WINDOW_COMPLETED_CHUNKS.incrementAndGet();
    }

    public static void recordChunkTaskStatus(String status, int chunkX, int chunkZ, long elapsedNanos, boolean succeeded) {
        if (!ENABLED.get()) return;
        CHUNK_TASK_STATUSES.computeIfAbsent(status, key -> new FeatureTiming())
            .record(elapsedNanos, succeeded);
        if (elapsedNanos >= TimeUnit.MILLISECONDS.toNanos(20)) {
            SLOWEST_CHUNK.accumulateAndGet(
                new SlowestChunk(status, chunkX, chunkZ, elapsedNanos),
                (current, candidate) -> current == null || candidate.elapsedNanos() > current.elapsedNanos()
                    ? candidate : current);
        }
    }

    public static void recordLevelSnapshot(String dimension, int pendingTasks, int loadedChunks) {
        if (ENABLED.get()) {
            LEVEL_SNAPSHOTS.computeIfAbsent(dimension, key -> new LevelSnapshot()).record(pendingTasks, loadedChunks);
        }
    }

    public static void recordChunkRequestStarted() {
        if (ENABLED.get()) WINDOW_REQUESTED_CHUNKS.incrementAndGet();
    }

    public static void recordDiskIo(String operation, long elapsedNanos, boolean succeeded) {
        if (!ENABLED.get()) return;
        DISK_IO.computeIfAbsent(operation, key -> new FeatureTiming())
            .record(elapsedNanos, succeeded);
    }

    public static void beginChunkTask() {
        if (!ENABLED.get()) return;
        long active = ACTIVE_CHUNK_TASKS.incrementAndGet();
        MAX_ACTIVE_CHUNK_TASKS.accumulateAndGet(active, Math::max);
    }

    public static void endChunkTask() {
        ACTIVE_CHUNK_TASKS.accumulateAndGet(1, (value, decrement) -> Math.max(0, value - decrement));
    }

    public static void recordClientChunkReceive(int chunkX, int chunkZ, long elapsedNanos) {
        if (!ENABLED.get()) return;
        CLIENT_CHUNK.computeIfAbsent("receive", key -> new FeatureTiming())
            .record(elapsedNanos, true);
    }

    public static void recordDiskIoAt(String operation, int chunkX, int chunkZ, long elapsedNanos, boolean succeeded) {
        if (!ENABLED.get()) return;
        DISK_IO.computeIfAbsent(operation + "@region=" + (chunkX >> 5) + "," + (chunkZ >> 5), key -> new FeatureTiming())
            .record(elapsedNanos, succeeded);
    }

    public static void recordTransfer(String stage, long elapsedNanos, boolean succeeded) {
        if (!ENABLED.get()) return;
        TRANSFER_TIMINGS.computeIfAbsent(stage, key -> new FeatureTiming())
            .record(elapsedNanos, succeeded);
    }

    public static void recordClientFrameSnapshot(int fps, long frameNanos, int compileQueue, int freeBuffers, int gpuTenthsPercent) {
        if (!ENABLED.get()) return;
        CLIENT_FPS_WINDOW.accumulateAndGet(fps, Math::addExact);
        CLIENT_FRAME_SAMPLES.incrementAndGet();
        CLIENT_FRAME_MAX_NANOS.accumulateAndGet(frameNanos, Math::max);
        CLIENT_COMPILE_QUEUE_MAX.accumulateAndGet(compileQueue, Math::max);
        CLIENT_FREE_BUFFERS_MIN.accumulateAndGet(freeBuffers, Math::min);
        CLIENT_GPU_UTILIZATION_MAX.accumulateAndGet(gpuTenthsPercent, Math::max);
    }

    public static void recordSectionCompile(int sectionX, int sectionY, int sectionZ, long elapsedNanos) {
        if (!ENABLED.get()) return;
        SECTION_COMPILE.computeIfAbsent("compile", key -> new FeatureTiming())
            .record(elapsedNanos, true);
    }

    public static void recordChunkStageParts(
        String name,
        int chunkX,
        int chunkZ,
        long directNanos,
        long waitNanos,
        long wallNanos,
        int directDependencyRadius,
        int accumulatedDependencyRadius,
        boolean succeeded
    ) {
        if (!ENABLED.get()) return;
        CHUNK_STAGE_DIRECT.computeIfAbsent(name, key -> new FeatureTiming())
            .record(directNanos, succeeded);
        CHUNK_STAGE_WAIT.computeIfAbsent(name, key -> new FeatureTiming())
            .record(waitNanos, succeeded);
        CHUNK_STAGE_DEPENDENCIES.computeIfAbsent(name, key -> new DependencySnapshot())
            .record(directDependencyRadius, accumulatedDependencyRadius);
        recordChunkStage(name, chunkX, chunkZ, wallNanos, succeeded);
    }

    public static void recordChunkStage(String name, int chunkX, int chunkZ, long elapsedNanos, boolean succeeded) {
        if (!ENABLED.get()) {
            return;
        }
        CHUNK_STAGES.computeIfAbsent(name, key -> new FeatureTiming())
            .record(elapsedNanos, succeeded);
        SLOWEST_CHUNK.accumulateAndGet(
            new SlowestChunk(name, chunkX, chunkZ, elapsedNanos),
            (current, candidate) -> current == null || candidate.elapsedNanos() > current.elapsedNanos()
                ? candidate : current);
    }

    public static List<Snapshot> snapshots() {
        return TIMINGS.entrySet().stream()
                .map(entry -> entry.getValue().snapshot(entry.getKey()))
                .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
                .toList();
    }

    /** A non-draining snapshot for the headless validation/benchmark reports. */
    public static JsonObject jsonSnapshot() {
        JsonObject out = new JsonObject();
        out.add("features", jsonSnapshots(TIMINGS));
        out.add("stages", jsonSnapshots(CHUNK_STAGES));
        out.add("stage_direct", jsonSnapshots(CHUNK_STAGE_DIRECT));
        out.add("stage_wait", jsonSnapshots(CHUNK_STAGE_WAIT));
        return out;
    }

    private static JsonArray jsonSnapshots(ConcurrentHashMap<String, FeatureTiming> timings) {
        JsonArray values = new JsonArray();
        timings.entrySet().stream()
                .map(entry -> entry.getValue().snapshot(entry.getKey()))
                .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
                .forEach(snapshot -> {
                    JsonObject value = new JsonObject();
                    value.addProperty("name", snapshot.name());
                    value.addProperty("calls", snapshot.calls());
                    value.addProperty("successes", snapshot.successes());
                    value.addProperty("failures", snapshot.failures());
                    value.addProperty("total_ms", snapshot.totalNanos() / 1_000_000.0);
                    value.addProperty("average_ms", snapshot.calls() == 0 ? 0.0
                            : snapshot.totalNanos() / 1_000_000.0 / snapshot.calls());
                    value.addProperty("max_ms", snapshot.maxNanos() / 1_000_000.0);
                    value.addProperty("p95_ms", timings.get(snapshot.name()).p95Millis());
                    values.add(value);
                });
        return values;
    }

    public record Snapshot(
            String name,
            long calls,
            long successes,
            long failures,
            long totalNanos,
            long maxNanos,
            long underOneMillis,
            long oneToFiveMillis,
            long fiveToTwentyMillis,
            long overTwentyMillis
    ) {
        public String format() {
            double totalMillis = totalNanos / 1_000_000.0;
            double averageMillis = calls == 0 ? 0.0 : totalMillis / calls;
            return String.format(
                    "calls=%d success=%d exceptions=%d total=%.2fms avg=%.3fms max=%.2fms <1ms=%d 1-5ms=%d 5-20ms=%d 20ms+=%d",
                    calls, successes, failures, totalMillis, averageMillis, maxNanos / 1_000_000.0,
                    underOneMillis, oneToFiveMillis, fiveToTwentyMillis, overTwentyMillis);
        }
    }

    private static void logLiveIntervalIfDue(long nowNanos) {
        if (!ENABLED.get()) {
            return;
        }
        long nextReport = NEXT_LIVE_REPORT_NANOS.get();
        if (nowNanos < nextReport
                || !NEXT_LIVE_REPORT_NANOS.compareAndSet(
                        nextReport, nowNanos + LIVE_INTERVAL_NANOS.get())) {
            return;
        }

        long intervalNanos = LIVE_INTERVAL_NANOS.get();
        long elapsedSeconds = TimeUnit.NANOSECONDS.toSeconds(nowNanos - START_NANOS.get());
        Agartha.LOGGER.info(
                "[AgarthaWorldgen] live interval={}s elapsed={}s",
                TimeUnit.NANOSECONDS.toSeconds(intervalNanos), elapsedSeconds);
        TIMINGS.entrySet().stream()
                .map(entry -> entry.getValue().drainWindow(entry.getKey()))
                .filter(snapshot -> snapshot.calls() > 0)
                .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
                .forEach(snapshot -> Agartha.LOGGER.info(
                        "[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));

        CHUNK_STAGES.entrySet().stream()
                .map(entry -> entry.getValue().drainWindow("chunk." + entry.getKey()))
                .filter(snapshot -> snapshot.calls() > 0)
                .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
                .forEach(snapshot -> Agartha.LOGGER.info(
                        "[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));

        long tickCalls = TICK_CALLS.getAndSet(0);
        if (tickCalls > 0) {
            long totalTicks = TICK_TOTAL_NANOS.getAndSet(0);
            long maxTick = TICK_MAX_NANOS.getAndSet(0);
            long over20 = TICK_OVER_TWENTY_MS.getAndSet(0);
            long over50 = TICK_OVER_FIFTY_MS.getAndSet(0);
            long pendingSamples = WINDOW_PENDING_SAMPLES.getAndSet(0);
            long pendingTotal = WINDOW_PENDING_TASKS.getAndSet(0);
            long loadedChunks = WINDOW_LOADED_CHUNKS.getAndSet(0);
            double averageMs = totalTicks / 1_000_000.0 / tickCalls;
            double averagePending = pendingSamples == 0 ? 0.0 : pendingTotal / (double) pendingSamples;
            Agartha.LOGGER.info(
                    "[AgarthaWorldgen] server_tick calls={} avg={}ms max={}ms over20ms={} over50ms={} pending_tasks_avg={} loaded_chunks_max={}",
                    tickCalls,
                    String.format("%.3f", averageMs),
                    String.format("%.2f", maxTick / 1_000_000.0),
                    over20,
                    over50,
                    String.format("%.1f", averagePending),
                    loadedChunks);
        }

        CHUNK_STAGE_DIRECT.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("stage_direct." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));
        CHUNK_STAGE_WAIT.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("stage_wait." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));
        CHUNK_STAGE_DEPENDENCIES.entrySet().stream()
            .sorted(java.util.Map.Entry.comparingByKey())
            .forEach(entry -> {
                DependencySnapshot.Snapshot snapshot = entry.getValue().drainWindow();
                if (snapshot.samples() > 0) {
                    Agartha.LOGGER.info(
                        "[AgarthaWorldgen] stage_dependencies {} direct_radius_avg={} accumulated_radius_max={} samples={}",
                        entry.getKey(), String.format("%.2f", snapshot.directRadiusAverage()),
                        snapshot.accumulatedRadiusMax(), snapshot.samples());
                }
            });

        CHUNK_TASK_STATUSES.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("task_status." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));

        LEVEL_SNAPSHOTS.entrySet().stream()
            .sorted(java.util.Map.Entry.comparingByKey())
            .forEach(entry -> {
                LevelSnapshot.Snapshot snapshot = entry.getValue().drainWindow();
                if (snapshot.samples() > 0) {
                    Agartha.LOGGER.info(
                        "[AgarthaWorldgen] level {} pending_avg={} pending_max={} loaded_avg={} loaded_max={} samples={}",
                        entry.getKey(), snapshot.pendingAverage(), snapshot.pendingMax(),
                        snapshot.loadedAverage(), snapshot.loadedMax(), snapshot.samples());
                }
            });

        SERVER_CHUNK_REQUESTS.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("chunk_request." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));
        DISK_IO.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("disk." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));
        CLIENT_CHUNK.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("client_chunk." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));
        SECTION_COMPILE.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("section." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));

        TRANSFER_TIMINGS.entrySet().stream()
            .map(entry -> entry.getValue().drainWindow("transfer." + entry.getKey()))
            .filter(snapshot -> snapshot.calls() > 0)
            .sorted(Comparator.comparingLong(Snapshot::totalNanos).reversed())
            .forEach(snapshot -> Agartha.LOGGER.info("[AgarthaWorldgen] {} {}", snapshot.name(), snapshot.format()));

        long requested = WINDOW_REQUESTED_CHUNKS.getAndSet(0);
        long completed = WINDOW_COMPLETED_CHUNKS.getAndSet(0);
        double windowSeconds = intervalNanos / 1_000_000_000.0;
        double requestedPerSecond = windowSeconds == 0 ? 0 : requested / windowSeconds;
        double completedPerSecond = windowSeconds == 0 ? 0 : completed / windowSeconds;
        Agartha.LOGGER.info(
            "[AgarthaWorldgen] chunk_throughput requested={} completed={} requested_per_sec={} completed_per_sec={} active_chunk_tasks={} max_active_chunk_tasks={}",
            requested,
            completed,
            String.format("%.2f", requestedPerSecond),
            String.format("%.2f", completedPerSecond),
            ACTIVE_CHUNK_TASKS.get(),
            MAX_ACTIVE_CHUNK_TASKS.getAndSet(0));

        int workerCount = 0;
        long workerCpuDeltaNanos = 0;
        java.util.Set<Long> liveWorkerIds = java.util.concurrent.ConcurrentHashMap.newKeySet();
        ThreadMXBean threadMxBean = ManagementFactory.getThreadMXBean();
        if (threadMxBean.isThreadCpuTimeSupported() && !threadMxBean.isThreadCpuTimeEnabled()) {
            threadMxBean.setThreadCpuTimeEnabled(true);
        }
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (!thread.getName().startsWith("Worker-Main-")) continue;
            workerCount++;
            liveWorkerIds.add(thread.threadId());
            if (threadMxBean.isThreadCpuTimeEnabled()) {
                long cpuTime = threadMxBean.getThreadCpuTime(thread.threadId());
                if (cpuTime >= 0) {
                    long previous = WORKER_CPU_PREVIOUS.computeIfAbsent(thread.threadId(), key -> new AtomicLong(cpuTime)).get();
                    workerCpuDeltaNanos += Math.max(0, cpuTime - previous);
                    WORKER_CPU_PREVIOUS.get(thread.threadId()).set(cpuTime);
                }
            }
        }
        WORKER_CPU_PREVIOUS.keySet().removeIf(id -> !liveWorkerIds.contains(id));
        long mainCpuDeltaNanos = 0;
        if (threadMxBean.isThreadCpuTimeEnabled()) {
            for (Thread thread : Thread.getAllStackTraces().keySet()) {
                if (thread.getName().equals("Server thread") || thread.getName().equals("main")) {
                    long cpuTime = threadMxBean.getThreadCpuTime(thread.threadId());
                    if (cpuTime >= 0) {
                        long previous = MAIN_THREAD_CPU_PREVIOUS.get();
                        mainCpuDeltaNanos = previous == 0 ? 0 : Math.max(0, cpuTime - previous);
                        MAIN_THREAD_CPU_PREVIOUS.set(cpuTime);
                        break;
                    }
                }
            }
        }
        Agartha.LOGGER.info(
            "[AgarthaWorldgen] worker_pool workers={} active_chunk_tasks={} server_main_pending={} worker_cpu_ms={} server_main_cpu_ms={}",
            workerCount,
            ACTIVE_CHUNK_TASKS.get(),
            WINDOW_SERVER_MAIN_PENDING.getAndSet(0),
            String.format("%.1f", workerCpuDeltaNanos / 1_000_000.0),
            String.format("%.1f", mainCpuDeltaNanos / 1_000_000.0));

        long frameSamples = CLIENT_FRAME_SAMPLES.getAndSet(0);
        if (frameSamples > 0) {
            long fpsTotal = CLIENT_FPS_WINDOW.getAndSet(0);
            long maxFrame = CLIENT_FRAME_MAX_NANOS.getAndSet(0);
            long maxQueue = CLIENT_COMPILE_QUEUE_MAX.getAndSet(0);
            long minBuffers = CLIENT_FREE_BUFFERS_MIN.getAndSet(Long.MAX_VALUE);
            long maxGpu = CLIENT_GPU_UTILIZATION_MAX.getAndSet(0);
            Agartha.LOGGER.info(
                "[AgarthaWorldgen] client_frame samples={} fps_avg={} frame_max={}ms section_queue_max={} free_buffers_min={} gpu_max={} %",
                frameSamples,
                String.format("%.1f", fpsTotal / (double) frameSamples),
                String.format("%.2f", maxFrame / 1_000_000.0),
                maxQueue,
                minBuffers == Long.MAX_VALUE ? -1 : minBuffers,
                String.format("%.1f", maxGpu / 10.0));
        }

        SlowestChunk slowest = SLOWEST_CHUNK.getAndSet(null);
        if (slowest != null) {
            Agartha.LOGGER.info(
                    "[AgarthaWorldgen] slowest_chunk_stage stage={} chunk={},{} elapsed={}ms",
                    slowest.name(), slowest.chunkX(), slowest.chunkZ(),
                    String.format("%.2f", slowest.elapsedNanos() / 1_000_000.0));
        }
        WINDOW_TICK_START_NANOS.set(0);
        WINDOW_TICK_END_NANOS.set(0);
    }

    private record SlowestChunk(String name, int chunkX, int chunkZ, long elapsedNanos) {}

    private static final class DependencySnapshot {
        private long directRadiusTotal;
        private int accumulatedRadiusMax;
        private long samples;

        private void record(int directRadius, int accumulatedRadius) {
            directRadiusTotal += directRadius;
            accumulatedRadiusMax = Math.max(accumulatedRadiusMax, accumulatedRadius);
            samples++;
        }

        private Snapshot drainWindow() {
            Snapshot result = new Snapshot(
                samples,
                samples == 0 ? 0.0 : directRadiusTotal / (double) samples,
                accumulatedRadiusMax
            );
            directRadiusTotal = 0;
            accumulatedRadiusMax = 0;
            samples = 0;
            return result;
        }

        private record Snapshot(long samples, double directRadiusAverage, int accumulatedRadiusMax) {}
    }

    private static final class LevelSnapshot {
        private long pendingTotal;
        private long pendingMax;
        private long loadedTotal;
        private long loadedMax;
        private long samples;

        private void record(int pendingTasks, int loadedChunks) {
            pendingTotal += pendingTasks;
            pendingMax = Math.max(pendingMax, pendingTasks);
            loadedTotal += loadedChunks;
            loadedMax = Math.max(loadedMax, loadedChunks);
            samples++;
        }

        private Snapshot drainWindow() {
            Snapshot result = new Snapshot(
                samples,
                samples == 0 ? 0.0 : pendingTotal / (double) samples,
                pendingMax,
                samples == 0 ? 0.0 : loadedTotal / (double) samples,
                loadedMax
            );
            pendingTotal = 0;
            pendingMax = 0;
            loadedTotal = 0;
            loadedMax = 0;
            samples = 0;
            return result;
        }

        private record Snapshot(
            long samples,
            double pendingAverage,
            long pendingMax,
            double loadedAverage,
            long loadedMax
        ) {}
    }

    private static final class FeatureTiming {
        // Exact samples are collected only for the bounded dev benchmark workload.
        private final java.util.concurrent.ConcurrentLinkedQueue<Long> benchmarkSamples =
                new java.util.concurrent.ConcurrentLinkedQueue<>();

        private double p95Millis() {
            var sorted = benchmarkSamples.stream().sorted().toList();
            return sorted.isEmpty() ? -1.0 : sorted.get((int) Math.ceil(sorted.size() * .95) - 1) / 1e6;
        }

        private final LongAdder calls = new LongAdder();
        private final LongAdder successes = new LongAdder();
        private final LongAdder failures = new LongAdder();
        private final LongAdder totalNanos = new LongAdder();
        private final AtomicLong maxNanos = new AtomicLong();
        private final LongAdder[] latencyBuckets = adders();
        private final LongAdder windowCalls = new LongAdder();
        private final LongAdder windowSuccesses = new LongAdder();
        private final LongAdder windowFailures = new LongAdder();
        private final LongAdder windowTotalNanos = new LongAdder();
        private final AtomicLong windowMaxNanos = new AtomicLong();
        private final LongAdder[] windowLatencyBuckets = adders();

        private static LongAdder[] adders() {
            return new LongAdder[]{new LongAdder(), new LongAdder(), new LongAdder(), new LongAdder()};
        }

        private void record(long elapsedNanos, boolean succeeded) {
            if (Boolean.getBoolean("agartha.benchmark")) benchmarkSamples.add(elapsedNanos);
            calls.increment();
            totalNanos.add(elapsedNanos);
            windowCalls.increment();
            windowTotalNanos.add(elapsedNanos);
            int bucket = elapsedNanos < LATENCY_LIMITS_NANOS[0]
                    ? 0
                    : elapsedNanos < LATENCY_LIMITS_NANOS[1] ? 1
                    : elapsedNanos < LATENCY_LIMITS_NANOS[2] ? 2 : 3;
            latencyBuckets[bucket].increment();
            windowLatencyBuckets[bucket].increment();
            if (succeeded) {
                successes.increment();
                windowSuccesses.increment();
            } else {
                failures.increment();
                windowFailures.increment();
            }
            maxNanos.accumulateAndGet(elapsedNanos, Math::max);
            windowMaxNanos.accumulateAndGet(elapsedNanos, Math::max);
        }

        private Snapshot snapshot(String name) {
            return new Snapshot(
                    name, calls.sum(), successes.sum(), failures.sum(), totalNanos.sum(), maxNanos.get(),
                    latencyBuckets[0].sum(), latencyBuckets[1].sum(), latencyBuckets[2].sum(), latencyBuckets[3].sum());
        }

        private Snapshot drainWindow(String name) {
            return new Snapshot(
                    name,
                    windowCalls.sumThenReset(),
                    windowSuccesses.sumThenReset(),
                    windowFailures.sumThenReset(),
                    windowTotalNanos.sumThenReset(),
                    windowMaxNanos.getAndSet(0),
                    windowLatencyBuckets[0].sumThenReset(),
                    windowLatencyBuckets[1].sumThenReset(),
                    windowLatencyBuckets[2].sumThenReset(),
                    windowLatencyBuckets[3].sumThenReset());
        }
    }
}
