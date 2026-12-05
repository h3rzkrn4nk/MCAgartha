package dev.agartha.validation;

import com.google.gson.JsonObject;
import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Deepwheat in a real Agartha world: how much generates naturally in the Verdant Canopy (and
 * on what ground, at what age), and whether planted crops grow to maturity under random
 * ticks on moist farmland and on grass, with the drops of a ripe crop.
 */
final class DeepwheatValidation {
    private static final int HALF = 128;
    private static final int TICKS = 6000;

    private DeepwheatValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        var key = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("agartha", "verdant_canopy"));
        var found = level.findClosestBiome3d(h -> h.is(key), new BlockPos(0, 140, 0), 12000, 64, 32);
        if (found == null) { out.addProperty("found", false); return out; }
        BlockPos centre = found.getFirst();
        out.addProperty("centre", centre.getX() + " " + centre.getZ());
        Block crop = AgarthaBlocks.DEEPWHEAT.get();
        int columns = 0, canopyColumns = 0, plants = 0, lanternfruit = 0;
        int[] ages = new int[8];
        var ground = new java.util.TreeMap<String, Integer>();
        for (int x = centre.getX() - HALF; x < centre.getX() + HALF; x++) {
            for (int z = centre.getZ() - HALF; z < centre.getZ() + HALF; z++) {
                var chunk = level.getChunk(x >> 4, z >> 4);
                if (!level.getBiome(new BlockPos(x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), z)).is(key)) continue;
                columns++;
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                int floor = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
                if (top - floor > 2) canopyColumns++;
                for (int y = floor - 2; y <= top; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    var state = level.getBlockState(p);
                    if (state.is(AgarthaBlocks.LANTERNFRUIT.get())) lanternfruit++;
                    if (state.is(crop)) {
                        plants++;
                        ages[((CropBlock) crop).getAge(state)]++;
                        ground.merge(level.getBlockState(p.below()).getBlock().builtInRegistryHolder().key().location().getPath(), 1, Integer::sum);
                    }
                }
            }
        }
        out.addProperty("verdant_canopy_columns", columns);
        out.addProperty("columns_under_canopy", canopyColumns);
        out.addProperty("natural_deepwheat", plants);
        out.addProperty("natural_lanternfruit", lanternfruit);
        var ageJson = new JsonObject();
        for (int i = 0; i < 8; i++) ageJson.addProperty("age_" + i, ages[i]);
        out.add("natural_ages", ageJson);
        var groundJson = new JsonObject();
        ground.forEach(groundJson::addProperty);
        out.add("natural_ground", groundJson);

        // Growth: test plots above the terrain, open to the sky (20 trials each).
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, centre.getX(), centre.getZ()) + 30;
        BlockState moist = Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
        out.add("growth_farmland", grow(level, centre.atY(y), moist, false));
        out.add("growth_dry_farmland", grow(level, centre.offset(8, 0, 0).atY(y), Blocks.FARMLAND.defaultBlockState(), false));
        out.add("growth_grass", grow(level, centre.offset(16, 0, 0).atY(y), Blocks.GRASS_BLOCK.defaultBlockState(), false));
        out.add("growth_grass_near_water", grow(level, centre.offset(24, 0, 0).atY(y), Blocks.GRASS_BLOCK.defaultBlockState(), true));
        double[] line = dev.agartha.world.Leylines.forSeed(level.getSeed()).nearestPoint(centre.getX(), centre.getZ());
        BlockPos onLine = BlockPos.containing(line[0], 0, line[1]);
        int ly = level.getHeight(Heightmap.Types.WORLD_SURFACE, onLine.getX(), onLine.getZ()) + 30;
        JsonObject leyline = grow(level, onLine.atY(ly), moist, false);
        leyline.addProperty("leyline_strength", dev.agartha.world.Leylines.forSeed(level.getSeed()).strength(onLine.getX() + 0.5, onLine.getZ() + 0.5));
        out.add("growth_farmland_on_leyline", leyline);
        return out;
    }

    /** Average random ticks from seed to ripe over 20 trials (-1 if a trial never ripens). */
    private static JsonObject grow(ServerLevel level, BlockPos pos, BlockState soil, boolean water) {
        JsonObject out = new JsonObject();
        CropBlock crop = (CropBlock) AgarthaBlocks.DEEPWHEAT.get();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            level.setBlock(pos.offset(dx, -2, dz), Blocks.STONE.defaultBlockState(), 2);
        if (water) level.setBlock(pos.offset(2, -1, 0), Blocks.WATER.defaultBlockState(), 2);
        out.addProperty("raw_brightness", level.getRawBrightness(pos, 0));
        long total = 0;
        int ripened = 0, finalAge = 0;
        BlockState state = null;
        for (int trial = 0; trial < 20; trial++) {
            level.setBlock(pos.below(), soil, 2);
            level.setBlock(pos, crop.defaultBlockState(), 2);
            RandomSource random = RandomSource.create(42 + trial);
            int ripeAt = -1;
            for (int t = 1; t <= TICKS && ripeAt < 0; t++) {
                state = level.getBlockState(pos);
                if (!state.is(crop)) break;
                level.setBlock(pos.below(), soil, 2);
                state.randomTick(level, pos, random);
                if (crop.isMaxAge(level.getBlockState(pos))) ripeAt = t;
            }
            state = level.getBlockState(pos);
            finalAge = state.is(crop) ? crop.getAge(state) : -1;
            if (ripeAt > 0) { ripened++; total += ripeAt; }
        }
        out.addProperty("trials_ripe", ripened);
        out.addProperty("final_age_last_trial", finalAge);
        double avg = ripened == 0 ? -1 : (double) total / ripened;
        out.addProperty("random_ticks_to_ripe", Math.round(avg * 10) / 10.0);
        // Each block gets a random tick about once every 4096/3 game ticks at randomTickSpeed 3.
        out.addProperty("approx_minutes_to_ripe", avg < 0 ? -1 : Math.round(avg * 4096.0 / 3 / 20 / 60 * 10) / 10.0);
        if (ripened > 0 && state.is(crop) && crop.isMaxAge(state)) {
            var drops = new JsonObject();
            for (var stack : Block.getDrops(state, level, pos, null))
                drops.addProperty(stack.getItem().builtInRegistryHolder().key().location().getPath(), stack.getCount());
            out.add("ripe_drops", drops);
        }
        return out;
    }
}
