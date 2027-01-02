package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Broad upper shelves and small landmarks, shaped before the flooded chambers are carved. */
public final class DreamingOceanFeature extends Feature<NoneFeatureConfiguration> {
    static final int SEA_LEVEL = 105;
    static final int UPPER_SHELF_Y = SEA_LEVEL - 5;
    static final int MIN_FLOOR = 8;
    static final int MAX_RADIUS = 6;
    private static final int SHELF_GRID = 104;
    private static final int EDGE_BLEND = 40;
    private static final int EDGE_STEP = 4;
    private static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "dreaming_ocean"));

    enum Landmark { ISLET, SHELF, SINKHOLE }

    public DreamingOceanFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    /** Ease back to the existing seabed at the edge; shelves always leave skiff clearance. */
    static int floorHeight(int floor, double radius, Landmark kind) {
        double weight = Mth.smoothstep(Math.clamp(1.0 - radius, 0.0, 1.0));
        if (kind == Landmark.SINKHOLE) return Math.max(MIN_FLOOR, floor - (int) Math.round(10 * weight));
        int target = kind == Landmark.ISLET ? SEA_LEVEL + 3 : Math.min(floor + 8, UPPER_SHELF_Y);
        return floor + (int) Math.round(Math.max(0, target - floor) * weight);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        int minX = context.origin().getX() & ~15;
        int minZ = context.origin().getZ() & ~15;
        boolean raised = raiseUpperShelves(level, minX, minZ);
        // Leave most chunks free of small landmarks: 1/16 islets, 3/16 reefs, 2/16 sinkholes.
        int roll = random.nextInt(16);
        if (roll >= 6) return raised;
        Landmark kind = roll == 0 ? Landmark.ISLET : roll < 4 ? Landmark.SHELF : Landmark.SINKHOLE;
        int cx = minX + 8;
        int cz = minZ + 8;
        int radius = 4 + random.nextInt(MAX_RADIUS - 3);
        var pos = new BlockPos.MutableBlockPos();
        // Reject boundary footprints rather than cutting a landmark in half at the biome edge.
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (dx * dx + dz * dz >= radius * radius) continue;
            pos.set(cx + dx, SEA_LEVEL - 1, cz + dz);
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ()) - 1;
            if (!level.getBiome(pos).is(BIOME) || floor < MIN_FLOOR || floor >= SEA_LEVEL - 4) return raised;
            if (kind == Landmark.ISLET && floor < UPPER_SHELF_Y - 4) return raised;
        }
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz) / radius;
            if (r >= 1) continue;
            int x = cx + dx, z = cz + dz;
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            int top = floorHeight(floor, r, kind);
            if (top < floor) {
                for (int y = top + 1; y <= floor; y++) {
                    level.setBlock(pos.set(x, y, z), Blocks.WATER.defaultBlockState(), 2);
                }
            } else {
                for (int y = floor; y < top; y++) {
                    level.setBlock(pos.set(x, y, z), AgarthaBlocks.AGARTHA_STONE_GREY.get().defaultBlockState(), 2);
                }
            }
            // Pearl-white shelves, violet flecks and pale fossil coral beneath the waterline.
            var cap = random.nextInt(16) == 0 ? Blocks.AMETHYST_BLOCK
                    : top < SEA_LEVEL - 3 && random.nextInt(8) == 0 ? Blocks.DEAD_BUBBLE_CORAL_BLOCK : Blocks.CALCITE;
            level.setBlock(pos.set(x, top, z), cap.defaultBlockState(), 2);
        }
        WorldgenFluids.activate(level, cx - radius, MIN_FLOOR, cz - radius,
                cx + radius, SEA_LEVEL - 1, cz + radius);
        return true;
    }

    static boolean raiseUpperShelves(WorldGenLevel level, int minX, int minZ) {
        int[] edgeDistances = new int[256];
        Arrays.fill(edgeDistances, EDGE_BLEND * EDGE_BLEND);
        var pos = new BlockPos.MutableBlockPos();
        // The ramp extends beyond the feature's neighboring chunks, so sample the
        // biome source directly. Both sides of a chunk edge use the same quart grid.
        int firstSample = 2 - EDGE_BLEND;
        int lastSample = 15 + EDGE_BLEND;
        for (int dz = firstSample; dz <= lastSample; dz += EDGE_STEP) {
            for (int dx = firstSample; dx <= lastSample; dx += EDGE_STEP) {
                if (level.getUncachedNoiseBiome(QuartPos.fromBlock(minX + dx), QuartPos.fromBlock(SEA_LEVEL - 1),
                        QuartPos.fromBlock(minZ + dz)).is(BIOME)) continue;
                for (int z = Math.max(0, dz - EDGE_BLEND); z <= Math.min(15, dz + EDGE_BLEND); z++) {
                    for (int x = Math.max(0, dx - EDGE_BLEND); x <= Math.min(15, dx + EDGE_BLEND); x++) {
                        int distance = (x - dx) * (x - dx) + (z - dz) * (z - dz);
                        int i = x + z * 16;
                        edgeDistances[i] = Math.min(edgeDistances[i], distance);
                    }
                }
            }
        }
        boolean raised = false;
        long seed = level.getSeed();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int px = minX + x, pz = minZ + z;
            double fade = Mth.smoothstep(Math.sqrt(edgeDistances[x + z * 16]) / EDGE_BLEND);
            double coverage = fade * shelfCoverage(seed, px, pz);
            if (coverage == 0.0 || !level.getBiome(pos.set(px, SEA_LEVEL - 1, pz)).is(BIOME)
                    || !level.getBlockState(pos).is(Blocks.WATER)) continue;
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, px, pz) - 1;
            if (floor < MIN_FLOOR || floor >= UPPER_SHELF_Y) continue;
            int top = floor + (int) Math.round((UPPER_SHELF_Y - floor) * coverage);
            if (top == floor) continue;
            for (int y = floor + 1; y < top; y++) {
                level.setBlock(pos.set(px, y, pz), Blocks.TUFF.defaultBlockState(), 2);
            }
            level.setBlock(pos.set(px, top, pz), Blocks.CALCITE.defaultBlockState(), 2);
            raised = true;
        }
        return raised;
    }

    private static double shelfCoverage(long seed, int x, int z) {
        int gx = Math.floorDiv(x, SHELF_GRID), gz = Math.floorDiv(z, SHELF_GRID);
        double tx = Mth.smoothstep(Math.floorMod(x, SHELF_GRID) / (double) SHELF_GRID);
        double tz = Mth.smoothstep(Math.floorMod(z, SHELF_GRID) / (double) SHELF_GRID);
        double north = Mth.lerp(tx, shelfSample(seed, gx, gz), shelfSample(seed, gx + 1, gz));
        double south = Mth.lerp(tx, shelfSample(seed, gx, gz + 1), shelfSample(seed, gx + 1, gz + 1));
        return Mth.smoothstep(Math.clamp((Mth.lerp(tz, north, south) - 0.34) / 0.40, 0.0, 1.0));
    }

    private static double shelfSample(long seed, int x, int z) {
        return DreamingOceanKarstFeature.unit(seed ^ 0x5e1f406253a4e793L
                ^ x * 0x632be59bd9b4e019L ^ z * 0x85157af5d66d2e31L);
    }
}
