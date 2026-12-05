package dev.agartha.client;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Caches the resolved biome key for the camera/player position, quantized to
 * an 8-block cube, so fog and atmosphere paths do not re-resolve biome
 * climate noise on every frame or tick.
 *
 * The cache is keyed by dimension identifier and quantized position, so it
 * self-invalidates on dimension changes, teleports, and biome boundaries,
 * including vertical ones: cave biomes (Dreaming Deep, Azure Caverns, Understory)
 * sit under a different surface biome in the same column. It
 * stores only value types (no level, player, or particle references), so it
 * is safe across dimension changes. All access happens on the client thread.
 */
public final class VisualStateCache {
    public static final VisualStateCache INSTANCE = new VisualStateCache();

    private static final int CELL = 8;

    private ResourceLocation dimension;
    private int cellX;
    private int cellY;
    private int cellZ;
    private String biomeId = "";

    private VisualStateCache() {
    }

    public String biomeIdAt(Level level, BlockPos pos) {
        ResourceLocation dim = level.dimension().location();
        int cx = Math.floorDiv(pos.getX(), CELL);
        int cy = Math.floorDiv(pos.getY(), CELL);
        int cz = Math.floorDiv(pos.getZ(), CELL);
        if (dim.equals(dimension) && cx == cellX && cy == cellY && cz == cellZ) {
            return biomeId;
        }
        String id = level.getBiome(pos)
                .unwrapKey()
                .map(key -> key.location().getPath())
                .orElse("");
        this.dimension = dim;
        this.cellX = cx;
        this.cellY = cy;
        this.cellZ = cz;
        this.biomeId = id;
        return id;
    }
}
