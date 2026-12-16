package dev.agartha.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Flooded, intersecting chambers cut from world-coordinate cells, continuous across chunks. */
public final class DreamingOceanKarstFeature extends Feature<NoneFeatureConfiguration> {
    static final int MIN_Y = 8;
    static final int SEA_LEVEL = DreamingOceanFeature.SEA_LEVEL;
    private static final int CELL_XZ = 24;
    private static final int CELL_Y = 22;
    private static final int MAX_REACH_XZ = 26;
    private static final int MAX_REACH_Y = 30;
    static final int AIR_POCKET_CHANCE = 8;
    private static final int CAVERN_POCKET_CHANCE = 4;
    private static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "dreaming_ocean"));

    public DreamingOceanKarstFeature() { super(NoneFeatureConfiguration.CODEC); }

    record Chamber(double x, double y, double z, double rx, double ry, double rz,
                   double cos, double sin, double rise, boolean vent) {
        double distance(int bx, int by, int bz) {
            double relX = bx - x, relZ = bz - z;
            double along = relX * cos + relZ * sin;
            double dx = along / rx, dy = (by - y - along * rise) / ry, dz = (relZ * cos - relX * sin) / rz;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    private static long mix(long n) {
        n = (n ^ (n >>> 30)) * 0xbf58476d1ce4e5b9L;
        n = (n ^ (n >>> 27)) * 0x94d049bb133111ebL;
        return n ^ (n >>> 31);
    }

    static double unit(long n) { return (mix(n) >>> 11) * 0x1.0p-53; }

    private static Chamber chamber(long h, int x, int y, int z) {
        double angle = unit(h + 6) * Math.TAU;
        double size = unit(h + 7);
        boolean tall = unit(h + 8) < .32;
        return new Chamber(x * (double) CELL_XZ + (unit(h + 1) - .5) * CELL_XZ,
                y * (double) CELL_Y + (unit(h + 2) - .5) * CELL_Y,
                z * (double) CELL_XZ + (unit(h + 3) - .5) * CELL_XZ,
                11 + 11 * size, tall ? 15 + 8 * unit(h + 4) : 5 + 6 * unit(h + 4),
                5 + 10 * size, Math.cos(angle), Math.sin(angle), (unit(h + 5) - .5) * .52,
                unit(h + 9) < .26);
    }

    static List<Chamber> chambers(long seed, int minX, int minZ, int maxY) {
        List<Chamber> result = new ArrayList<>();
        int reach = CELL_XZ / 2 + MAX_REACH_XZ;
        for (int x = Math.ceilDiv(minX - reach, CELL_XZ); x <= Math.floorDiv(minX + 15 + reach, CELL_XZ); x++) {
            for (int z = Math.ceilDiv(minZ - reach, CELL_XZ); z <= Math.floorDiv(minZ + 15 + reach, CELL_XZ); z++) {
                for (int y = Math.ceilDiv(MIN_Y - MAX_REACH_Y - CELL_Y / 2, CELL_Y);
                     y <= Math.floorDiv(maxY + MAX_REACH_Y + CELL_Y / 2, CELL_Y); y++) {
                    long h = mix(seed ^ x * 0x632be59bd9b4e019L ^ y * 0x9e3779b97f4a7c15L ^ z * 0x85157af5d66d2e31L);
                    if (unit(h) > .21) result.add(chamber(h, x, y, z));
                }
            }
        }
        return result;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        int minX = context.origin().getX() & ~15, minZ = context.origin().getZ() & ~15;
        int[] floors = new int[256];
        if (!carveSeabed(level, minX, minZ, floors)) return false;
        var random = context.random();
        long seed = level.getSeed() ^ minX * 0x632be59bd9b4e019L ^ minZ * 0x85157af5d66d2e31L;
        long cavernSeed = seed ^ 0x60b1a3e52ca47f8dL;
        boolean pocket = unit(cavernSeed) < 1.0 / CAVERN_POCKET_CHANCE
                && findCavernPocket(level, minX, minZ, floors, RandomSource.create(mix(cavernSeed)));
        if (!pocket && unit(seed) < 1.0 / AIR_POCKET_CHANCE) {
            pocket = placeAirPocket(level, minX + 8, minZ + 8, Math.clamp(floors[8 + 8 * 16] + 6, MIN_Y + 5, SEA_LEVEL - 14));
        }
        // A visible magma downpull or soul-sand updraft, with native bubble physics.
        int current = random.nextInt(6);
        if (!pocket && current < 3) {
            for (int attempt = 0; attempt < 6; attempt++) {
                int x = minX + 4 + random.nextInt(8), z = minZ + 4 + random.nextInt(8);
                if (placeCurrent(level, x, z, current < 2)) break;
            }
        }
        WorldgenFluids.activate(level, minX, MIN_Y, minZ, minX + 15, SEA_LEVEL - 1, minZ + 15);
        return true;
    }

    static boolean carveSeabed(WorldGenLevel level, int minX, int minZ, int[] floors) {
        boolean[] wet = new boolean[256];
        int maxY = MIN_Y;
        var pos = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int i = x + z * 16;
            // The live heightmap includes the shelves and sinkholes placed during decoration.
            floors[i] = level.getHeight(Heightmap.Types.OCEAN_FLOOR, minX + x, minZ + z) - 1;
            wet[i] = floors[i] > MIN_Y + 6 && floors[i] < SEA_LEVEL - 4
                    && level.getBiome(pos.set(minX + x, SEA_LEVEL - 1, minZ + z)).is(BIOME);
            if (wet[i]) maxY = Math.max(maxY, floors[i]);
        }
        if (maxY == MIN_Y) return false;
        carve(level, minX, minZ, floors, wet, maxY);
        return true;
    }

    static void carve(WorldGenLevel level, int minX, int minZ, int[] floors, boolean[] wet, int maxY) {
        var pos = new BlockPos.MutableBlockPos();
        // The same chamber geometry crosses each chunk edge. Roof depth comes from
        // the shelf built in this chunk, independent of neighboring decoration order.
        for (Chamber chamber : chambers(level.getSeed(), minX, minZ, maxY)) {
            double reach = chamber.rx * 1.14;
            double vertical = Math.hypot(chamber.ry, chamber.rx * chamber.rise) * 1.14;
            int loX = Math.max(minX, (int) Math.ceil(chamber.x - reach));
            int hiX = Math.min(minX + 15, (int) Math.floor(chamber.x + reach));
            int loZ = Math.max(minZ, (int) Math.ceil(chamber.z - reach));
            int hiZ = Math.min(minZ + 15, (int) Math.floor(chamber.z + reach));
            int loY = Math.max(MIN_Y, (int) Math.ceil(chamber.y - vertical));
            int chamberTop = (int) Math.floor(chamber.y + vertical);
            for (int x = loX; x <= hiX; x++) for (int z = loZ; z <= hiZ; z++) {
                int i = (x - minX) + (z - minZ) * 16;
                if (!wet[i]) continue;
                int hiY = Math.min(floors[i], chamberTop);
                for (int y = loY; y <= hiY; y++) {
                    double distance = chamber.distance(x, y, z);
                    int cover = floors[i] - y;
                    // Pinch the top of an open chamber into a mouth. Closed
                    // chambers taper beneath a roof that follows the seabed.
                    double width = chamber.vent ? .16 + .84 * Math.min(1, cover / 10.0)
                            : Math.clamp((cover - 3) / 7.0, 0, 1);
                    if (distance >= width + .28 || width == 0) continue;
                    var state = level.getBlockState(pos.set(x, y, z));
                    if (state.is(Blocks.BEDROCK) || !state.getFluidState().isEmpty()) continue;
                    if (distance < width) level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                    else if (!state.isAir()) level.setBlock(pos, lining(level.getSeed(), x, y, z).defaultBlockState(), 2);
                }
            }
        }
    }

    static net.minecraft.world.level.block.Block lining(long seed, int x, int y, int z) {
        // Coherent violet patches, with a little actual block light in the flooded rooms.
        long patch = mix(seed ^ Math.floorDiv(x, 4) * 73428767L ^ Math.floorDiv(y, 3) * 912931L
                ^ Math.floorDiv(z, 4) * 438289L);
        if (unit(patch) < .22) return Blocks.AMETHYST_BLOCK;
        if (unit(mix(seed ^ x * 73428767L ^ y * 912931L ^ z * 438289L)) < .018) return Blocks.SEA_LANTERN;
        return Blocks.CALCITE;
    }

    static boolean placeCurrent(WorldGenLevel level, int x, int z, boolean down) {
        var pos = new BlockPos.MutableBlockPos(x, SEA_LEVEL - 1, z);
        if (!level.getBiome(pos).is(BIOME)) return false;
        boolean placed = false;
        // Sample real cavern floors as well as the open seabed; ledges bound each current.
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int px = x + dx, pz = z + dz;
            if (!level.getBiome(pos.set(px, SEA_LEVEL - 1, pz)).is(BIOME)) continue;
            for (int floor = SEA_LEVEL - 8; floor >= MIN_Y; floor--) {
                var baseState = level.getBlockState(pos.set(px, floor, pz));
                if (baseState.isAir() || !baseState.getFluidState().isEmpty()) continue;
                int top = floor + 1;
                while (top < SEA_LEVEL && level.getBlockState(pos.set(px, top, pz)).is(Blocks.WATER)) top++;
                if (top - floor < 7) continue;
                var base = down ? Blocks.MAGMA_BLOCK : Blocks.SOUL_SAND;
                level.setBlock(pos.set(px, floor, pz), base.defaultBlockState(), 2);
                var bubbles = Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, down);
                for (int y = floor + 1; y < top; y++) level.setBlock(pos.set(px, y, pz), bubbles, 2);
                level.scheduleTick(pos.set(px, floor + 1, pz).immutable(), Blocks.BUBBLE_COLUMN, 5);
                placed = true;
                break;
            }
        }
        return placed;
    }

    static boolean findCavernPocket(WorldGenLevel level, int minX, int minZ, int[] floors, RandomSource random) {
        var pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 8; attempt++) {
            int lx = 3 + random.nextInt(10), lz = 3 + random.nextInt(10);
            int x = minX + lx, z = minZ + lz;
            int roof = SEA_LEVEL - 5;
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                roof = Math.min(roof, floors[lx + dx + (lz + dz) * 16]);
            }
            // Leave two blocks of cover above the sealed roof. Search from a
            // seeded depth so the first suitable chamber isn't always the shallowest.
            int first = MIN_Y + 1;
            int count = roof - 6 - first + 1;
            if (count < 1) continue;
            int start = random.nextInt(count);
            for (int step = 0; step < count; step++) {
                int y = first + (start + step) % count;
                if (!level.getBlockState(pos.set(x, y, z)).is(Blocks.WATER)
                        || !isDryRock(level, pos.move(0, 1, 0))) continue;
                if (placeCavernPocket(level, x, y, z)) return true;
            }
        }
        return false;
    }

    /** A ceiling recess with a flooded entrance directly into the chamber below it. */
    private static boolean placeCavernPocket(WorldGenLevel level, int cx, int y, int cz) {
        var pos = new BlockPos.MutableBlockPos();
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            int x = cx + dx, z = cz + dz;
            if (!level.getBiome(pos.set(x, SEA_LEVEL - 1, z)).is(BIOME)) return false;
            if (Math.abs(dx) == 2 || Math.abs(dz) == 2) continue;
            if (!level.getBlockState(pos.set(x, y - 1, z)).is(Blocks.WATER)
                    || !isDryRock(level, pos.set(x, y + 4, z))) return false;
        }
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            int x = cx + dx, z = cz + dz;
            boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
            for (int dy = 0; dy <= 3; dy++) {
                pos.set(x, y + dy, z);
                if (wall && isDryRock(level, pos)) continue;
                var block = wall ? Blocks.CALCITE : dy == 0 ? Blocks.WATER : Blocks.CAVE_AIR;
                level.setBlock(pos, block.defaultBlockState(), 2);
            }
        }
        level.setBlock(pos.set(cx, y + 4, cz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
        return true;
    }

    private static boolean isDryRock(WorldGenLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(level, pos);
    }

    /** A sealed diving bell: water entrance below, air above; native water cannot flow upwards. */
    static boolean placeAirPocket(WorldGenLevel level, int cx, int cz, int y) {
        if (y < MIN_Y + 5 || y > SEA_LEVEL - 14) return false;
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            if (!level.getBiome(pos.set(cx + dx, SEA_LEVEL - 1, cz + dz)).is(BIOME)) return false;
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            for (int dy = -1; dy <= 4; dy++) {
                boolean shell = Math.abs(dx) == 3 || Math.abs(dz) == 3 || dy == 4 || dy == -1;
                var block = shell ? Blocks.CALCITE : dy == 0 ? Blocks.WATER : Blocks.AIR;
                level.setBlock(pos.set(cx + dx, y + dy, cz + dz), block.defaultBlockState(), 2);
            }
        }
        // A wide, water-filled entrance reaches the flooded chamber network underneath.
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            for (int sy = y - 1; sy >= Math.max(MIN_Y, y - 12); sy--) {
                level.setBlock(pos.set(cx + dx, sy, cz + dz), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        level.setBlock(pos.set(cx, y + 3, cz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
        return true;
    }
}
