package dev.agartha.validation;

import dev.agartha.Agartha;
import dev.agartha.world.WorldgenProfiler;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Dev-only startup mode; shares its workload with the vanilla measurement agent. */
public final class WorldgenBenchmark {
    private WorldgenBenchmark() {}

    public static void onServerStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("agartha.benchmark")) return;
        var server = event.getServer();
        try {
            GuardedCaveDensityVerification.verify();
            // Dev: agartha.benchmark.dimension picks another dimension for the terrain hash.
            var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(
                    System.getProperty("agartha.benchmark.dimension", Agartha.MOD_ID + ":agartha"))));
            if (level == null) throw new IllegalStateException("Agartha dimension unavailable");
            String terrainHash = System.getProperty("agartha.benchmark.terrain_hash", "");
            if (!terrainHash.isEmpty()) {
                TerrainHash.write(level, java.nio.file.Path.of(terrainHash));
                return;
            }
            BenchmarkWorkload.run(server, level, () -> WorldgenProfiler.start(86400),
                    WorldgenProfiler::stop, () -> WorldgenProfiler.jsonSnapshot().toString());
        } catch (Exception exception) {
            Agartha.LOGGER.error("[WorldgenBenchmark] failed; run is invalid", exception);
        } finally {
            server.halt(false);
        }
    }
}
