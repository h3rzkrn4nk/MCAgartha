package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteMaps;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/**
 * Keeps detailed plants near the camera, simpler ones around them and crossed planes beyond, each further out by the player's
 * setting. Whole columns switch together so both halves of a fern always agree.
 */
final class PlantDetail {
    static final byte FAR = 0, MIDDLE = 1, NEAR = 2;
    /** How much further out than where it gained detail a plant loses it again. */
    private static final int MARGIN = 16;
    // Published maps are read by mesh workers and never mutated.
    private static volatile Long2ByteMap detail = Long2ByteMaps.EMPTY_MAP;
    private static int lastX, lastZ, lastDistance;

    private PlantDetail() {}

    static byte at(BlockPos pos) {
        return detail.get(ChunkPos.pack(pos));
    }

    /** The detail of a column so many blocks away (squared), which had {@code before} until now. */
    static byte of(int squared, int distance, byte before) {
        if (within(squared, distance, before >= NEAR)) return NEAR;
        return within(squared, 2 * distance, before >= MIDDLE) ? MIDDLE : FAR;
    }

    // Separate thresholds avoid rebuilding the same plants when pacing across a boundary.
    private static boolean within(int squared, int distance, boolean already) {
        int radius = already ? distance + MARGIN : distance;
        return squared <= radius * radius;
    }

    static void tick(Minecraft client, boolean enabled) {
        ClientLevel level = client.level;
        var camera = client.getCameraEntity();
        if (!enabled || level == null || level.dimension() != Agartha.AGARTHA_LEVEL || camera == null) {
            detail = Long2ByteMaps.EMPTY_MAP;
            return;
        }
        int x = camera.getBlockX(), z = camera.getBlockZ();
        int distance = AgarthaConfig.PLANTS_3D_DISTANCE.get(), reach = 2 * distance + MARGIN;
        Long2ByteMap previous = detail;
        if (!previous.isEmpty() && distance == lastDistance && Math.abs(x - lastX) < 4 && Math.abs(z - lastZ) < 4) return;
        lastX = x;
        lastZ = z;
        // A new setting starts afresh, so that a smaller one also takes in the plants between the two thresholds.
        boolean moved = distance == lastDistance;
        lastDistance = distance;
        Long2ByteMap next = new Long2ByteOpenHashMap();
        for (int cx = (x - reach) >> 4; cx <= (x + reach) >> 4; cx++) {
            for (int cz = (z - reach) >> 4; cz <= (z + reach) >> 4; cz++) {
                long key = ChunkPos.pack(cx, cz);
                int dx = cx * 16 + 8 - x, dz = cz * 16 + 8 - z;
                byte now = of(dx * dx + dz * dz, distance, moved ? previous.get(key) : FAR);
                if (now != FAR) next.put(key, now);
            }
        }
        detail = next;
        for (var column : next.long2ByteEntrySet())
            if (previous.get(column.getLongKey()) != column.getByteValue()) refresh(client, level, column.getLongKey());
        for (long key : previous.keySet()) if (!next.containsKey(key)) refresh(client, level, key);
    }

    private static void refresh(Minecraft client, ClientLevel level, long key) {
        int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
        var chunk = level.getChunkSource().getChunkNow(x, z);
        if (chunk == null) return;
        var models = client.getModelManager().getBlockStateModelSet();
        var sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].hasOnlyAir()) continue;
            if (sections[i].maybeHas(state -> {
                var model = models.get(state);
                return model instanceof PlantLook || model instanceof VanillaPlants;
            })) client.levelRenderer.setSectionDirty(x, level.getMinSectionY() + i, z);
        }
    }
}
