package dev.agartha.benchmark;

import dev.agartha.validation.BenchmarkWorkload;
import java.util.concurrent.atomic.AtomicBoolean;

/** Bootstrap-visible bridge for Mojang's isolated server class loader. */
public final class BenchmarkAgentHook {
    private static final AtomicBoolean RAN = new AtomicBoolean();
    public static void run(Object server) {
        if (!RAN.compareAndSet(false, true)) return;
        try {
            Object level = server.getClass().getMethod("overworld").invoke(server);
            if (System.getProperty("agartha.benchmark.dimension", "overworld").equals("agartha")) {
                level = null;
                for (Object candidate : (Iterable<?>) server.getClass().getMethod("getAllLevels").invoke(server)) {
                    if (candidate.getClass().getMethod("dimension").invoke(candidate).toString().contains("agartha:agartha"))
                        level = candidate;
                }
                if (level == null) throw new IllegalStateException("Historical Agartha dimension unavailable");
            }
            BenchmarkWorkload.run(server, level, () -> {}, () -> {}, () -> "null");
        } catch (Exception exception) {
            exception.printStackTrace();
        } finally {
            try {
                server.getClass().getMethod("halt", boolean.class).invoke(server, false);
            } catch (Exception exception) { throw new IllegalStateException(exception); }
        }
    }
}
