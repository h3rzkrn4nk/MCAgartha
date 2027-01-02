package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.entity.Tumbleweed;
import dev.agartha.registry.AgarthaFlora;
import dev.agartha.registry.TumbleweedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Tumbleweeds on a plain of their own high in the air, with a one-block step round its middle. Disposable worlds only. */
final class TumbleweedValidation {
    private static final int HALF = 40, WEEDS = 12;

    private TumbleweedValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray(), ways = new JsonArray();
        BlockPos middle = new BlockPos(8, level.getMaxY() - 30, 8);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-HALF, -1, -HALF), middle.offset(HALF, 6, HALF))) {
            int out2 = Math.max(Math.abs(pos.getX() - middle.getX()), Math.abs(pos.getZ() - middle.getZ()));
            int height = pos.getY() - middle.getY();
            boolean floor = height < 0 || height == 0 && out2 >= 5 || out2 == HALF && height < 5;
            level.setBlock(pos, (floor ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(), 2);
        }
        var plant = AgarthaFlora.block("galewood_tumbleweed").defaultBlockState();
        int settled = 0, climbed = 0;
        for (int i = 0; i < WEEDS; i++) {
            level.setBlock(middle, plant, 2);
            Tumbleweed weed = Tumbleweed.loose(level, middle, plant);
            if (!level.getBlockState(middle).isAir()) problems.add("the plant stayed behind");
            double way = 0;
            int ticks = 0;
            while (!weed.isRemoved() && ticks++ < 2500) {
                double x = weed.getX(), z = weed.getZ();
                weed.tick();
                way += Math.hypot(weed.getX() - x, weed.getZ() - z);
            }
            BlockPos end = weed.blockPosition();
            ways.add(Math.round(way) + " blocks in " + ticks / 20 + " s, to " + end.subtract(middle).toShortString());
            if (end.getY() > middle.getY()) climbed++;
            if (level.getBlockState(end).equals(plant)) settled++;
            level.setBlock(end, Blocks.AIR.defaultBlockState(), 2);
        }
        out.add("ways", ways);
        out.addProperty("settled", settled);
        out.addProperty("climbed_the_step", climbed);
        if (settled < WEEDS) problems.add("only " + settled + " of " + WEEDS + " became plants again");
        if (climbed < WEEDS / 2) problems.add("only " + climbed + " got over the step");

        // The wind takes wild ones and leaves those a player has set down.
        level.setBlock(middle, plant.setValue(TumbleweedBlock.ANCHORED, true), 2);
        if (level.getBlockState(middle).isRandomlyTicking()) problems.add("a planted one can roll away");
        if (!plant.isRandomlyTicking()) problems.add("a wild one never leaves");
        level.setBlock(middle, Blocks.AIR.defaultBlockState(), 2);

        Tumbleweed weed = Tumbleweed.loose(level, middle, plant);
        weed.hurtServer(level, level.damageSources().generic(), 1);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(3));
        out.addProperty("drops", drops.size());
        if (!weed.isRemoved()) problems.add("a blow does not break it");
        out.add("problems", problems);
        out.addProperty("ok", problems.isEmpty());
        return out;
    }
}
