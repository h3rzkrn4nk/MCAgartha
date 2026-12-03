package dev.agartha.client.seam;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.MawSkyViewBlock;
import dev.agartha.world.PolarMawFeature;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** The seam tiles of one chunk: the Maw sky-view blocks on the bottom layer of the world,
 *  split by which sky they open onto and by the Maw they belong to. Bit {@code z * 16 + x}
 *  is the column at (x, z) of the chunk. */
record SeamTiles(Map<Shaft, BitSet> agartha, Map<Shaft, BitSet> overworld) {
    static final SeamTiles NONE = new SeamTiles(Map.of(), Map.of());

    /** Height of a seam tile's top face above its block's base (the model is 1 pixel thick). */
    static final float TOP = 1.0F / 16.0F;

    /**
     * The far side's Maw shaft seen through a seam: the tiles span its bottom opening, a
     * square of {@code bottomRadius} blocks around the centre column (PolarMawFeature lays
     * them out with TILE_X/TILE_Z counted from the square's corner).
     */
    record Shaft(int centreX, int centreZ, int bottomRadius) {
    }

    boolean isEmpty() {
        return agartha.isEmpty() && overworld.isEmpty();
    }

    /** Whether the tile shows Agartha (the overworld's seams) or the overworld (Agartha's). */
    static boolean showsAgartha(BlockState state) {
        return state.is(AgarthaBlocks.MAW_SKY_AGARTHA_NARROW) || state.is(AgarthaBlocks.MAW_SKY_AGARTHA_WIDE);
    }

    static boolean showsOverworld(BlockState state) {
        return state.is(AgarthaBlocks.MAW_SKY_OVERWORLD_NARROW) || state.is(AgarthaBlocks.MAW_SKY_OVERWORLD_WIDE);
    }

    static boolean isSeam(BlockState state) {
        return showsAgartha(state) || showsOverworld(state);
    }

    /** Radius of the far opening a tile belongs to: wide seams span a Large Maw's bottom. */
    static int bottomRadius(BlockState state) {
        return state.is(AgarthaBlocks.MAW_SKY_AGARTHA_WIDE) || state.is(AgarthaBlocks.MAW_SKY_OVERWORLD_WIDE)
                ? PolarMawFeature.LARGE_OPENING_RADIUS
                : PolarMawFeature.SMALL_OPENING_RADIUS;
    }

    /** The shaft a seam tile at world (x, z) belongs to. */
    static Shaft shaft(BlockState state, int x, int z) {
        int radius = bottomRadius(state);
        return new Shaft(x - state.getValue(MawSkyViewBlock.TILE_X) + radius,
                z - state.getValue(MawSkyViewBlock.TILE_Z) + radius, radius);
    }

    /** Seam tiles of the chunk's bottom block layer ({@code minY}, where Maws place them). */
    static SeamTiles scan(LevelChunk chunk, int minY) {
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(minY));
        if (section.hasOnlyAir() || !section.maybeHas(SeamTiles::isSeam)) return NONE;
        int y = SectionPos.sectionRelative(minY);
        int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
        Map<Shaft, BitSet> agartha = new LinkedHashMap<>(), overworld = new LinkedHashMap<>();
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                BlockState state = section.getBlockState(x, y, z);
                if (!isSeam(state)) continue;
                Map<Shaft, BitSet> kind = showsAgartha(state) ? agartha : overworld;
                kind.computeIfAbsent(shaft(state, baseX + x, baseZ + z), ignored -> new BitSet(256)).set(z * 16 + x);
            }
        }
        return agartha.isEmpty() && overworld.isEmpty() ? NONE : new SeamTiles(agartha, overworld);
    }

    /** One quad per run of adjacent tiles along x: {x0, z, x1} covers x0 <= x < x1 in row z. */
    static List<int[]> runs(BitSet tiles) {
        List<int[]> runs = new ArrayList<>();
        for (int z = 0; z < 16; z++) {
            int x = 0;
            while (x < 16) {
                if (!tiles.get(z * 16 + x)) {
                    x++;
                    continue;
                }
                int start = x;
                while (x < 16 && tiles.get(z * 16 + x)) x++;
                runs.add(new int[]{start, z, x});
            }
        }
        return runs;
    }
}
