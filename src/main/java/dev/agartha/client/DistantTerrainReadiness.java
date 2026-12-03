package dev.agartha.client;

import dev.agartha.Agartha;
import java.lang.reflect.Array;
import net.minecraft.core.BlockPos;

/** Queries the optional Distant Horizons terrain database without a runtime dependency. */
final class DistantTerrainReadiness {
    private static final String API = "com.seibel.distanthorizons.api.";

    private DistantTerrainReadiness() {}

    static boolean ready(BlockPos center, int radius) {
        try {
            Class<?> delayed = Class.forName(API + "DhApi$Delayed");
            Object world = delayed.getField("worldProxy").get(null);
            Object terrain = delayed.getField("terrainRepo").get(null);
            if (world == null || terrain == null) return false;

            Class<?> levelType = Class.forName(API + "interfaces.world.IDhApiLevelWrapper");
            var worldType = Class.forName(API + "interfaces.world.IDhApiWorldProxy");
            var levels = (Iterable<?>) worldType.getMethod("getAllLoadedLevelsWithDimensionNameLike", String.class)
                    .invoke(world, "agartha");
            var iterator = levels.iterator();
            if (!iterator.hasNext()) return false;
            Object level = iterator.next();
            var terrainType = Class.forName(API + "interfaces.data.IDhApiTerrainDataRepo");
            var cacheType = Class.forName(API + "interfaces.data.IDhApiTerrainDataCache");
            var column = terrainType.getMethod("getColumnDataAtBlockPos", levelType, int.class, int.class, cacheType);
            Object cache = terrainType.getMethod("createSoftCache").invoke(terrain);
            var payload = Class.forName(API + "objects.DhApiResult").getField("payload");

            // Check a generated LOD column in every chunk around the camera.
            int chunkX = center.getX() >> 4;
            int chunkZ = center.getZ() >> 4;
            int missing = 0;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz >= radius * radius) continue;
                    Object result = column.invoke(terrain, level, (chunkX + dx) * 16 + 8, (chunkZ + dz) * 16 + 8, cache);
                    Object data = payload.get(result);
                    if (data == null || Array.getLength(data) == 0) missing++;
                }
            }
            Agartha.LOGGER.debug("Distant Horizons screenshot readiness at {}: {} chunks still missing LOD data", center, missing);
            return missing == 0;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot verify Distant Horizons terrain readiness", e);
        }
    }
}
