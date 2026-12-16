package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Fill density-carved surface channels before vegetation. Own chunk only; never
 * carve here, touch caves, or raise water above the shared ocean waterline.
 */
public final class LowlandWaterFeature extends Feature<NoneFeatureConfiguration> {
    public static final int WATERLINE = 105; // first air block; vanilla water occupies Y <= 104
    public static final int MAX_DEPTH = 17;
    private static final TagKey<Biome> SURFACE_WATER = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "has_surface_water"));
    private static final TagKey<Biome> RIVER_WATER = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "has_river_water"));
    public static final ResourceKey<NormalNoise.NoiseParameters> CHANNELS = ResourceKey.create(Registries.NOISE,
            ResourceLocation.fromNamespaceAndPath("agartha", "river_channels"));

    public static boolean canFill(Holder<Biome> biome, NormalNoise channels, BlockPos pos) {
        return biome.is(SURFACE_WATER) || biome.is(RIVER_WATER)
                && Math.abs(channels.getValue(pos.getX(), 0, pos.getZ())) < 0.06;
    }

    /** River beds above the waterline hold a stream: water up to {@link #STREAM_BANK_DROP} below
     *  the lower bank, at most {@link #STREAM_MAX_DEPTH} deep, so the river's level follows its bed. */
    public static final int STREAM_MAX_DEPTH = 3, STREAM_BANK_DROP = 1, STREAM_RING = 4;
    private static final double STREAM_CHANNEL = 0.05;

    public LowlandWaterFeature() { super(NoneFeatureConfiguration.CODEC); }

    /** The ground's first free block, as the noise left it (water and plants do not count). */
    private static int floorAt(net.minecraft.world.level.WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
    }

    private static boolean streamColumn(net.minecraft.world.level.WorldGenLevel level, NormalNoise channels, int x, int z) {
        if (Math.abs(channels.getValue(x, 0, z)) >= STREAM_CHANNEL) return false;
        int floor = floorAt(level, x, z);
        if (floor < WATERLINE) return false;
        var biome = level.getBiome(new BlockPos(x, floor, z));
        return biome.is(RIVER_WATER) || biome.is(SURFACE_WATER);
    }

    /** The highest water block a stream column may hold before neighbours are considered, or
     *  floor - 1 for none: below the lowest ground on a ring around it (the banks). */
    private static int streamRawTop(net.minecraft.world.level.WorldGenLevel level, NormalNoise channels, int x, int z,
            java.util.Map<Long, Integer> memo) {
        Integer known = memo.get(BlockPos.asLong(x, 0, z));
        if (known != null) return known;
        int top = streamRawTopUncached(level, channels, x, z);
        memo.put(BlockPos.asLong(x, 0, z), top);
        return top;
    }

    private static int streamRawTopUncached(net.minecraft.world.level.WorldGenLevel level, NormalNoise channels, int x, int z) {
        int floor = floorAt(level, x, z);
        if (!streamColumn(level, channels, x, z)) return floor - 1;
        int bank = Integer.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            bank = Math.min(bank, floorAt(level, x + (int) Math.round(STREAM_RING * Math.cos(a)),
                    z + (int) Math.round(STREAM_RING * Math.sin(a))));
        }
        // bank is the first free block over the bank's ground; the water's surface sits a block lower.
        return Math.min(bank - 1 - STREAM_BANK_DROP, floor + STREAM_MAX_DEPTH - 1);
    }

    /** Lower a column's top until every water block is held: by ground, or by a neighbour that
     *  holds water at the same height (by its own unconstrained top when {@code depth} is 0). */
    private static int streamTop(net.minecraft.world.level.WorldGenLevel level, NormalNoise channels, int x, int z, int depth,
            java.util.Map<Long, Integer> memo) {
        int floor = floorAt(level, x, z);
        int top = streamRawTop(level, channels, x, z, memo);
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int y = floor; y <= top; y++) {
            for (int[] side : sides) {
                int nx = x + side[0], nz = z + side[1];
                int nFloor = floorAt(level, nx, nz);
                if (y < nFloor) continue; // solid ground beside it
                int nTop = depth == 0 ? streamRawTop(level, channels, nx, nz, memo) : streamTop(level, channels, nx, nz, depth - 1, memo);
                if (y > nTop) return y - 1;
            }
        }
        return top;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var channels = level.getLevel().getChunkSource().randomState().getOrCreateNoise(CHANNELS);
        int startX = context.origin().getX() & ~15;
        int startZ = context.origin().getZ() & ~15;
        int lowestFill = WATERLINE;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
                pos.set(x, WATERLINE, z);
                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                if (floor < WATERLINE - MAX_DEPTH || floor >= WATERLINE) continue;
                if (!canFill(level.getBiome(pos), channels, pos)) continue;
                pos.setY(floor - 1);
                if (!level.getBlockState(pos).isFaceSturdy(level, pos, net.minecraft.core.Direction.UP)) continue;
                boolean wetland = level.getBiome(pos).is(ResourceLocation.fromNamespaceAndPath("agartha", "sadistic_swamp"));
                // Seal the river bed; the density roof guard keeps cave chambers below it.
                boolean sandy = level.getBiome(pos).is(ResourceLocation.fromNamespaceAndPath("agartha", "tropics"));
                level.setBlock(pos, wetland ? Blocks.MUD.defaultBlockState()
                        : sandy ? Blocks.SAND.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                for (int y = floor; y < WATERLINE; y++) {
                    pos.setY(y);
                    if (level.isEmptyBlock(pos)) {
                        level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                        lowestFill = Math.min(lowestFill, y);
                    }
                }
            }
        }
        // Streams: river beds above the waterline hold water at their own height.
        boolean streams = false;
        java.util.Map<Long, Integer> memo = new java.util.HashMap<>();
        for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
                if (!streamColumn(level, channels, x, z)) continue;
                int floor = floorAt(level, x, z);
                int top = streamTop(level, channels, x, z, 1, memo);
                if (top < floor) continue;
                pos.set(x, floor - 1, z);
                if (!level.getBlockState(pos).isFaceSturdy(level, pos, net.minecraft.core.Direction.UP)) continue;
                boolean sandy = level.getBiome(pos).is(ResourceLocation.fromNamespaceAndPath("agartha", "tropics"));
                // Gravel only where it rests on ground (it would fall into a cave); dirt otherwise.
                boolean held = level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
                level.setBlock(pos, sandy && held ? Blocks.SAND.defaultBlockState()
                        : held ? Blocks.GRAVEL.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                for (int y = floor; y <= top; y++) {
                    pos.setY(y);
                    if (level.isEmptyBlock(pos)) level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                }
                streams = true;
            }
        }
        if (lowestFill == WATERLINE) return streams;
        WorldgenFluids.activate(level, startX, lowestFill, startZ, startX + 15, WATERLINE - 1, startZ + 15);
        return true;
    }
}
