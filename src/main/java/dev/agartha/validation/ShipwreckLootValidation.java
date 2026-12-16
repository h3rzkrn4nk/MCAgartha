package dev.agartha.validation;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Spec "shipwreck_loot": rolls the vanilla shipwreck map and supply chests in the Overworld,
 *  through the same path a chest uses (global loot modifiers included), and counts Agartha's
 *  additions: Rimeshards, compasses, Polar Compasses and Polar Expedition Maps. */
final class ShipwreckLootValidation {
    private ShipwreckLootValidation() {}

    static JsonObject run(ServerLevel overworld, int rolls, int mapRolls) {
        JsonObject out = new JsonObject();
        out.add("shipwreck_supply", roll(overworld, "chests/shipwreck_supply", rolls));
        out.add("shipwreck_map", roll(overworld, "chests/shipwreck_map", mapRolls));
        // Map chests at other places (-Dagartha.validate.loot_at=x,z;x,z): the map's camp search
        // reaches only so far, and a map that finds no camp is dropped.
        String at = System.getProperty("agartha.validate.loot_at", "");
        if (!at.isBlank()) {
            JsonObject places = new JsonObject();
            for (String spot : at.split(";")) {
                String[] p = spot.split(",");
                BlockPos origin = new BlockPos(Integer.parseInt(p[0].trim()), 64, Integer.parseInt(p[1].trim()));
                long start = System.nanoTime();
                JsonObject o = roll(overworld, "chests/shipwreck_map", Math.max(1, mapRolls / 4), origin);
                o.addProperty("ms_per_chest", (System.nanoTime() - start) / 1_000_000 / Math.max(1, mapRolls / 4));
                BlockPos maw = dev.agartha.world.PolarMawLocator.nearestNow(overworld, origin,
                        dev.agartha.loot.PolarMawMapFunction.DEFAULT_SEARCH_RADIUS_CHUNKS);
                o.addProperty("nearest_maw", maw == null ? "none within the map's search" : maw.getX() + ", " + maw.getZ()
                        + " (" + (int) Math.sqrt(maw.distSqr(origin.atY(maw.getY()))) + " blocks)");
                places.add(spot.trim(), o);
            }
            out.add("map_chests_by_place", places);
        }
        return out;
    }

    private static JsonObject roll(ServerLevel level, String path, int rolls) {
        return roll(level, path, rolls, level.getSharedSpawnPos());
    }

    private static JsonObject roll(ServerLevel level, String path, int rolls, BlockPos origin) {
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace(path));
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        int rimeshards = 0, compasses = 0, polar = 0, expeditionMaps = 0, otherMaps = 0, withRimeshard = 0;
        for (int i = 0; i < rolls; i++) {
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(origin))
                    .create(LootContextParamSets.CHEST);
            boolean shard = false;
            for (ItemStack stack : table.getRandomItems(params, level.getRandom().nextLong())) {
                var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (id.getPath().equals("rimeshard")) { rimeshards += stack.getCount(); shard = true; }
                else if (id.getPath().equals("polar_compass")) polar += stack.getCount();
                else if (stack.is(Items.COMPASS)) compasses += stack.getCount();
                else if (stack.is(Items.FILLED_MAP)) {
                    String name = stack.getHoverName().getContents().toString();
                    if (name.contains("polar_expedition")) expeditionMaps++; else otherMaps++;
                }
            }
            if (shard) withRimeshard++;
        }
        JsonObject o = new JsonObject();
        o.addProperty("rolls", rolls);
        o.addProperty("chests_with_rimeshard", withRimeshard);
        o.addProperty("rimeshards", rimeshards);
        o.addProperty("compasses", compasses);
        o.addProperty("polar_compasses", polar);
        o.addProperty("polar_expedition_maps", expeditionMaps);
        o.addProperty("other_filled_maps", otherMaps);
        return o;
    }
}
