package dev.agartha.validation;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryType;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Shared, dependency-free workload: also packaged into the unmodified vanilla server's agent. */
public final class BenchmarkWorkload {
    private BenchmarkWorkload() {}

    public static void run(Object server, Object level, Runnable startProfiler,
                           Runnable stopProfiler, Supplier<String> profiler) throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("schema", "agartha-worldgen-benchmark-v2");
        report.put("startup_wall_ms", ManagementFactory.getRuntimeMXBean().getUptime());
        report.put("jvm_arguments", ManagementFactory.getRuntimeMXBean().getInputArguments().toString());
        // Mojang names, mapped to the obfuscated ones in the vanilla server (BenchmarkReflection).
        Object worldData = BenchmarkReflection.call(server, "getWorldData");
        Object options = BenchmarkReflection.call(worldData, "worldGenOptions");
        report.put("actual_seed", BenchmarkReflection.call(options, "seed"));
        report.put("dimension", BenchmarkReflection.call(level, "dimension").toString());
        ClassLoader loader = server.getClass().getClassLoader();
        Class<?> statusClass = BenchmarkReflection.type("net.minecraft.world.level.chunk.status.ChunkStatus", loader);
        Object full = BenchmarkReflection.field(statusClass, "FULL").get(null);
        Object source = BenchmarkReflection.call(level, "getChunkSource");
        Method getChunk = BenchmarkReflection.method(source.getClass(), "getChunk", int.class, int.class, statusClass, boolean.class);
        int radius = Integer.getInteger("agartha.benchmark.radius", 16);
        if (radius < 0 || radius > 16) throw new IllegalArgumentException("benchmark radius must be 0..16");
        int requested = (2 * radius + 1) * (2 * radius + 1);
        // Dev only: measure another area (default 8192, 4096), e.g. one with a rare structure in it.
        int measureX = Integer.getInteger("agartha.benchmark.measure_x", 8192);
        int measureZ = Integer.getInteger("agartha.benchmark.measure_z", 4096);
        // 0: one chunk after the other. Above: that many requested at once, as around a moving player.
        int window = Integer.getInteger("agartha.benchmark.window", 0);
        report.put("window", window);
        report.put("radius_chunks", radius);
        report.put("warmup_center_chunk_x", 4096);
        report.put("measure_center_chunk_x", measureX);
        report.put("measure_center_chunk_z", measureZ);
        report.put("center_chunk_z", 4096);
        report.put("measured_chunks_requested", requested);
        long warmStart = System.nanoTime();
        List<Long> warm = new ArrayList<>();
        int warmFailures = window > 0 ? generateTogether(source, statusClass, full, 4096, 4096, radius, window, warm)
                : generate(source, getChunk, full, 4096, 4096, radius, warm);
        report.put("warmup_wall_ms", elapsed(warmStart));
        report.put("warmup_chunks", warm.size());
        report.put("warmup_failed_chunks", warmFailures);
        // FULL may generate neighboring chunks, so leave thousands of chunks between regions.
        for (int x = measureX - radius; x <= measureX + radius; x++) {
            for (int z = measureZ - radius; z <= measureZ + radius; z++) {
                if (getChunk.invoke(source, x, z, full, false) != null)
                    throw new IllegalStateException("Measured chunk already loaded: " + x + "," + z);
            }
        }
        System.gc();
        var memory = ManagementFactory.getMemoryMXBean();
        var pools = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(p -> p.getType() == MemoryType.HEAP).toList();
        pools.forEach(p -> p.resetPeakUsage());
        long before = memory.getHeapMemoryUsage().getUsed();
        AtomicLong peak = new AtomicLong(before);
        var sampler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "benchmark-heap-sampler");
            thread.setDaemon(true);
            return thread;
        });
        sampler.scheduleAtFixedRate(() -> peak.accumulateAndGet(memory.getHeapMemoryUsage().getUsed(), Math::max),
                0, 10, TimeUnit.MILLISECONDS);
        List<Long> times = new ArrayList<>();
        int failures;
        double wall;
        // Optional diagnostic-only CPU/allocation evidence. Never enabled for
        // acceptance runs; recording setup and dumping stay outside timing.
        String recordingPath = System.getProperty("agartha.benchmark.jfr", "");
        jdk.jfr.Recording recording = recordingPath.isEmpty() ? null
                : new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
        if (recording != null) {
            recording.disable("jdk.InitialEnvironmentVariable");
            recording.disable("jdk.InitialSystemProperty");
            recording.disable("jdk.SystemProcess");
            recording.start();
        }
        startProfiler.run();
        long begin = System.nanoTime();
        try {
            failures = window > 0 ? generateTogether(source, statusClass, full, measureX, measureZ, radius, window, times)
                    : generate(source, getChunk, full, measureX, measureZ, radius, times);
            wall = elapsed(begin);
        } finally {
            stopProfiler.run();
            sampler.shutdownNow();
            if (recording != null) {
                try (recording) {
                    recording.stop();
                    recording.dump(Path.of(recordingPath));
                }
            }
        }
        long usedAfter = memory.getHeapMemoryUsage().getUsed();
        System.gc();
        long retained = memory.getHeapMemoryUsage().getUsed();
        report.put("measured_wall_ms", wall);
        report.put("measured_chunks", times.size());
        report.put("failed_chunks", failures);
        report.put("heap_used_before_bytes", before);
        report.put("heap_used_after_bytes", usedAfter);
        report.put("heap_retained_after_gc_bytes", retained);
        report.put("heap_retained_delta_bytes", retained - before);
        report.put("heap_peak_bytes", Math.max(peak.get(), usedAfter));
        report.put("heap_peak_sampling_interval_ms", 10);
        report.put("heap_pool_peak_sum_bytes", pools.stream().mapToLong(p -> p.getPeakUsage().getUsed()).sum());
        times.sort((left, right) -> Long.compare(left, right));
        report.put("average_chunk_ms", times.stream().mapToLong(value -> value).average().orElse(0) / 1e6);
        report.put("p95_chunk_ms", times.isEmpty() ? 0 : times.get((int) Math.ceil(times.size() * .95) - 1) / 1e6);
        report.put("chunks_per_second", times.size() * 1000.0 / wall);
        String fields = report.entrySet().stream().map(e -> quote(e.getKey()) + ":" +
            (e.getValue() instanceof Number ? e.getValue() : quote(e.getValue().toString())))
                .collect(java.util.stream.Collectors.joining(",\n"));
        Path output = Path.of(System.getProperty("agartha.benchmark.out"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, "{\n" + fields + ",\n\"profiler\":" + profiler.get() + "\n}\n");
        System.out.println("[WorldgenBenchmark] report=" + output);
        // Driver-created worlds are disposable. Avoid measuring a bulk shutdown
        // save of thousands of chunks after generation and evidence are complete.
        // Optional dev column-cost profile (mod class; the agent cannot link it directly).
        try {
            Class.forName("dev.agartha.world.ColumnCacheDensity", true, Thread.currentThread().getContextClassLoader())
                    .getMethod("dumpProfile").invoke(null);
        } catch (ReflectiveOperationException | LinkageError ignored) { }
        if (Boolean.getBoolean("agartha.benchmark.discard")) Runtime.getRuntime().halt(0);
    }

    private static int generate(Object source, Method getChunk, Object full, int centerX, int centerZ, int radius,
                                List<Long> times) {
        int failures = 0;
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                long begin = System.nanoTime();
                try {
                    if (getChunk.invoke(source, x, z, full, true) == null)
                        throw new IllegalStateException("FULL chunk unavailable");
                    times.add(System.nanoTime() - begin);
                } catch (ReflectiveOperationException | RuntimeException exception) {
                    failures++;
                    exception.printStackTrace();
                }
            }
        }
        return failures;
    }

    /** Keeps {@code window} requests open. They come from another thread, since the server thread would wait for each one;
     *  it works off its chunk tasks meanwhile. The times run from request to chunk, so they include the queue. */
    private static int generateTogether(Object source, Class<?> statusClass, Object full, int centerX, int centerZ,
                                        int radius, int window, List<Long> times) throws Exception {
        Method future = source.getClass().getMethod("getChunkFuture", int.class, int.class, statusClass, boolean.class);
        Method poll = source.getClass().getMethod("pollTask");
        var open = new java.util.concurrent.Semaphore(window);
        var left = new java.util.concurrent.atomic.AtomicInteger((2 * radius + 1) * (2 * radius + 1));
        var failures = new java.util.concurrent.atomic.AtomicInteger();
        Thread requests = new Thread(() -> {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                    open.acquireUninterruptibly();
                    long begin = System.nanoTime();
                    java.util.function.BiConsumer<Object, Throwable> done = (result, error) -> {
                        long time = System.nanoTime() - begin;
                        boolean success = false;
                        try {
                            success = error == null && (boolean) Class.forName("net.minecraft.server.level.ChunkResult", true,
                                    source.getClass().getClassLoader()).getMethod("isSuccess").invoke(result);
                        } catch (ReflectiveOperationException exception) {
                            exception.printStackTrace();
                        }
                        if (success) synchronized (times) { times.add(time); }
                        else failures.incrementAndGet();
                        open.release();
                        left.decrementAndGet();
                    };
                    try {
                        ((java.util.concurrent.CompletableFuture<?>) future.invoke(source, x, z, full, true)).whenComplete(done);
                    } catch (ReflectiveOperationException exception) {
                        done.accept(null, exception);
                    }
                }
            }
        }, "benchmark-requests");
        requests.setDaemon(true);
        requests.start();
        while (left.get() > 0) {
            if (!(boolean) poll.invoke(source)) java.util.concurrent.locks.LockSupport.parkNanos(20_000);
        }
        return failures.get();
    }

    private static double elapsed(long begin) { return (System.nanoTime() - begin) / 1e6; }
    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }
}
