package dev.agartha.validation;

import com.google.gson.JsonObject;
import dev.agartha.world.LowlandWaterFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** Spec "streams": generate the chunks around -Dagartha.validate.stream_at=x,z (radius in chunks
 *  from -Dagartha.validate.radius) and check river channels above the waterline: how many centre
 *  columns hold water, how deep, and whether any water block could spill (air beside it). */
final class StreamValidation {
    private StreamValidation() {}

    static JsonObject run(ServerLevel level, String at, int radius) {
        String[] p = at.split(",");
        int cx = Integer.parseInt(p[0].trim()) >> 4, cz = Integer.parseInt(p[1].trim()) >> 4;
        for (int x = cx - radius; x <= cx + radius; x++) for (int z = cz - radius; z <= cz + radius; z++) {
            level.getChunk(x, z, ChunkStatus.FULL, true);
        }
        var channels = level.getChunkSource().randomState().getOrCreateNoise(LowlandWaterFeature.CHANNELS);
        int[] bankRise = new int[12];
        int centre = 0, wet = 0, deep = 0, spills = 0, waterBlocks = 0, shallowDitch = 0;
        StringBuilder spillAt = new StringBuilder();
        var pos = new BlockPos.MutableBlockPos();
        int inner = radius - 1; // the outer ring's neighbours may not be decorated yet
        for (int x = (cx - inner) << 4; x < (cx + inner + 1) << 4; x++) {
            for (int z = (cz - inner) << 4; z < (cz + inner + 1) << 4; z++) {
                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                if (floor < LowlandWaterFeature.WATERLINE) continue;
                boolean channel = Math.abs(channels.getValue(x, 0, z)) < 0.012;
                int water = 0;
                for (int y = floor; y < floor + 6; y++) {
                    if (level.getBlockState(pos.set(x, y, z)).is(Blocks.WATER)) {
                        water++;
                        waterBlocks++;
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            if (level.getBlockState(pos.set(x, y, z).move(d)).isAir()) {
                                spills++;
                                if (spills <= 6) spillAt.append(x + d.getStepX()).append(',').append(y).append(',').append(z + d.getStepZ()).append(' ');
                            }
                        }
                    }
                }
                if (channel) {
                    int bank = Integer.MAX_VALUE;
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4;
                        bank = Math.min(bank, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x + (int) Math.round(4 * Math.cos(a)), z + (int) Math.round(4 * Math.sin(a))));
                    }
                    bankRise[Math.max(0, Math.min(11, bank - floor))]++;
                    centre++;
                    if (water > 0) wet++;
                    if (water >= 2) deep++;
                }
            }
        }
        JsonObject out = new JsonObject();
        out.addProperty("centre_columns_above_waterline", centre);
        out.addProperty("bank_rise_histogram_0_to_11", java.util.Arrays.toString(bankRise));
        out.addProperty("centre_with_water", wet);
        out.addProperty("centre_with_2_plus_deep", deep);
        out.addProperty("stream_water_blocks", waterBlocks);
        out.addProperty("water_beside_air", spills);
        out.addProperty("water_beside_air_at", spillAt.toString().trim());
        return out;
    }
}
