package dev.agartha.client;

import dev.agartha.network.CastleShadePayload;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.shapes.Shapes;

/** Diffuse daylight below the distant castle, still filtered by local roofs and foliage.
 * Changes only displayed skylight: the time-of-day lightmap still controls its brightness.
 */
public final class CastleSkyLight {
    public static final int SHADE_LIGHT = 12;
    // Weak chunk keys discard bounds on unload and prevent cross-world coordinate reuse.
    private static final Map<LightChunk, Shade> SHADES = new WeakHashMap<>();
    private static volatile java.lang.ref.WeakReference<BlockGetter> shadeLevel = new java.lang.ref.WeakReference<>(null);

    private static final class Shade {
        final int bottom;
        final Column[] columns = new Column[256];
        Shade(int bottom) { this.bottom = bottom; }
    }

    public static void receive(CastleShadePayload payload) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || !level.dimension().location().toString().equals("agartha:agartha")) return;
        var chunk = level.getChunkSource().getChunk(payload.chunkX(), payload.chunkZ(), false);
        if (chunk == null) return;
        synchronized (SHADES) {
            if (shadeLevel.get() != level) {
                SHADES.clear();
                shadeLevel = new java.lang.ref.WeakReference<>(level);
            }
            SHADES.put(chunk, new Shade(payload.bottomY()));
        }
        markDirty(minecraft, payload.chunkX() - 1, level.getMinSection(), payload.chunkZ() - 1,
                payload.chunkX() + 1, SectionPos.blockToSectionCoord(payload.bottomY()), payload.chunkZ() + 1);
    }

    private static void markDirty(Minecraft minecraft, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
            minecraft.levelRenderer.setSectionDirty(x, y, z);
        }
    }

    private static Shade shade(LightChunkGetter source, int chunkX, int chunkZ) {
        // Most worlds have no castle metadata; avoid even a chunk lookup in that case.
        if (source.getLevel() != shadeLevel.get()) return null;
        var chunk = source.getChunkForLighting(chunkX, chunkZ);
        synchronized (SHADES) { return SHADES.get(chunk); }
    }

    public static void invalidate(LightChunkGetter source, BlockPos pos) {
        Shade shade = shade(source, pos.getX() >> 4, pos.getZ() >> 4);
        if (shade != null && pos.getY() < shade.bottom) {
            synchronized (shade) {
                int index = (pos.getX() & 15) + (pos.getZ() & 15) * 16;
                if (shade.columns[index] == null) return;
                shade.columns[index] = null;
            }
            // A roof edit can change the displayed light far below the edited block, even
            // when the castle keeps vanilla's stored light at zero throughout that column.
            var level = source.getLevel();
            int sectionX = pos.getX() >> 4, sectionZ = pos.getZ() >> 4, sectionY = pos.getY() >> 4;
            Minecraft.getInstance().execute(() -> {
                if (Minecraft.getInstance().level == level) {
                    markDirty(Minecraft.getInstance(), sectionX - 1, level.getMinSection(),
                            sectionZ - 1, sectionX + 1, sectionY + 1, sectionZ + 1);
                }
            });
        }
    }

    public static int light(LightChunkGetter source, BlockPos pos, int original) {
        if (original >= SHADE_LIGHT) return original;
        Shade shade = shade(source, pos.getX() >> 4, pos.getZ() >> 4);
        if (shade == null || pos.getY() >= shade.bottom) return original;
        return Math.max(original, column(source, shade, pos.getX(), pos.getZ()).at(pos.getY()));
    }

    public static DataLayer layer(LightChunkGetter source, SectionPos section, DataLayer original) {
        Shade shade = shade(source, section.x(), section.z());
        if (shade == null || section.minBlockY() >= shade.bottom || original == null) return original;
        DataLayer result = original.copy();
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                Column column = column(source, shade, section.minBlockX() + x, section.minBlockZ() + z);
                for (int y = 0; y < 16; y++) {
                    int worldY = section.minBlockY() + y;
                    if (worldY < shade.bottom) result.set(x, y, z, Math.max(original.get(x, y, z), column.at(worldY)));
                }
            }
        }
        return result;
    }

    private static Column column(LightChunkGetter source, Shade shade, int x, int z) {
        int index = (x & 15) + (z & 15) * 16;
        synchronized (shade) {
            if (shade.columns[index] == null) {
                var chunk = source.getChunkForLighting(x >> 4, z >> 4);
                shade.columns[index] = scan(chunk, x, z, shade.bottom);
            }
            return shade.columns[index];
        }
    }

    /** Stores only attenuation transitions, rather than a full height array for every column. */
    public record Column(int bottom, int[] heights, int[] levels) {
        public int at(int y) {
            if (y >= bottom) return 0;
            int light = SHADE_LIGHT;
            for (int i = 0; i < heights.length && y <= heights[i]; i++) light = levels[i];
            return light;
        }
    }

    private static net.minecraft.world.phys.shapes.VoxelShape occlusion(BlockGetter blocks, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state, Direction face) {
        return state.canOcclude() && state.useShapeForLightOcclusion() ? state.getFaceOcclusionShape(blocks, pos, face)
                : Shapes.empty();
    }

    public static Column scan(BlockGetter blocks, int x, int z, int bottom) {
        var heights = new java.util.ArrayList<Integer>();
        var levels = new java.util.ArrayList<Integer>();
        var top = Blocks.AIR.defaultBlockState();
        var pos = new BlockPos.MutableBlockPos(x, bottom, z);
        int light = SHADE_LIGHT;
        for (int y = bottom - 1; y >= blocks.getMinBuildHeight(); y--) {
            var state = blocks.getBlockState(pos.setY(y));
            int next = Math.max(0, light - state.getLightBlock(blocks, pos));
            if (Shapes.faceShapeOccludes(occlusion(blocks, pos, top, Direction.DOWN),
                    occlusion(blocks, pos, state, Direction.UP))) next = 0;
            if (next != light) {
                heights.add(y);
                levels.add(next);
                light = next;
            }
            if (light == 0) break;
            top = state;
        }
        return new Column(bottom, heights.stream().mapToInt(Integer::intValue).toArray(),
                levels.stream().mapToInt(Integer::intValue).toArray());
    }
}
