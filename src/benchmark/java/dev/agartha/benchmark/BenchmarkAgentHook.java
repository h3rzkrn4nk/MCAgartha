package dev.agartha.benchmark;

import dev.agartha.validation.BenchmarkReflection;
import dev.agartha.validation.BenchmarkWorkload;
import java.util.concurrent.atomic.AtomicBoolean;

/** Bootstrap-visible bridge for Mojang's isolated server class loader. */
public final class BenchmarkAgentHook {
    private static final AtomicBoolean RAN = new AtomicBoolean();
    public static void run(Object server) {
        if (!RAN.compareAndSet(false, true)) return;
        try {
            Object level = BenchmarkReflection.call(server, "overworld");
            if (System.getProperty("agartha.benchmark.dimension", "overworld").equals("agartha")) {
                level = null;
                for (Object candidate : (Iterable<?>) BenchmarkReflection.call(server, "getAllLevels")) {
                    if (BenchmarkReflection.call(candidate, "dimension").toString().contains("agartha:agartha"))
                        level = candidate;
                }
                if (level == null) throw new IllegalStateException("Historical Agartha dimension unavailable");
            }
            BenchmarkWorkload.run(server, level, () -> {}, () -> {}, () -> "null");
        } catch (Exception exception) {
            exception.printStackTrace();
        } finally {
            try {
                BenchmarkReflection.method(server.getClass(), "halt", boolean.class).invoke(server, false);
            } catch (Exception exception) { throw new IllegalStateException(exception); }
        }
    }
}
