package dev.agartha.validation;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Spec "shipwreck_loot": rolls the vanilla shipwreck map and supply chests and the expedition
 *  camp's journal chest in the Overworld, through the same path a chest uses (global loot
 *  modifiers included), and counts the map chain: camp maps from shipwreck map chests and
 *  maw-camp maps from camp journal chests. A map whose structure search comes up empty is
 *  dropped by its loot table, so counts below zero the chain where no camp is in reach. */
final class ShipwreckLootValidation {
    /** The exploration_map loot functions' search radius, in chunks; the "nearest" references
     *  below must stay in sync with the tables. */
    private static final int MAP_SEARCH_RADIUS_CHUNKS = 512;

    private ShipwreckLootValidation() {}

    static JsonObject run(ServerLevel overworld, int rolls, int mapRolls) {
        JsonObject out = new JsonObject();
        out.add("shipwreck_supply", roll(overworld, "chests/shipwreck_supply", rolls));
        out.add("shipwreck_map", roll(overworld, "chests/shipwreck_map", mapRolls));
        out.add("expedition_journal", roll(overworld, "chests/expedition_journal", rolls));
        // Map chests at other places (-Dagartha.validate.loot_at=x,z;x,z): the map's camp search
        // reaches only so far, and a map that finds no camp is dropped.
        String at = System.getProperty("agartha.validate.loot_at", "");
        if (!at.isBlank()) {
            JsonObject places = new JsonObject();
            TagKey<Structure> camps = TagKey.create(Registries.STRUCTURE,
                    ResourceLocation.fromNamespaceAndPath("agartha", "on_camp_maps"));
            TagKey<Structure> mawCamps = TagKey.create(Registries.STRUCTURE,
                    ResourceLocation.fromNamespaceAndPath("agartha", "on_maw_camp_maps"));
            for (String spot : at.split(";")) {
                String[] p = spot.split(",");
                BlockPos origin = new BlockPos(Integer.parseInt(p[0].trim()), 64, Integer.parseInt(p[1].trim()));
                long start = System.nanoTime();
                JsonObject o = roll(overworld, "chests/shipwreck_map", Math.max(1, mapRolls / 4), origin);
                o.addProperty("ms_per_chest", (System.nanoTime() - start) / 1_000_000 / Math.max(1, mapRolls / 4));
                o.addProperty("nearest_camp", nearest(overworld, camps, origin));
                o.addProperty("nearest_maw_camp", nearest(overworld, mawCamps, origin));
                places.add(spot.trim(), o);
            }
            out.add("map_chests_by_place", places);
        }
        return out;
    }

    private static String nearest(ServerLevel level, TagKey<Structure> tag, BlockPos origin) {
        BlockPos pos = level.findNearestMapStructure(tag, origin, MAP_SEARCH_RADIUS_CHUNKS, false);
        return pos == null ? "none within the map's search"
                : pos.getX() + ", " + pos.getZ()
                        + " (" + (int) Math.sqrt(pos.distSqr(origin.atY(pos.getY()))) + " blocks)";
    }

    private static JsonObject roll(ServerLevel level, String path, int rolls) {
        return roll(level, path, rolls, level.getSharedSpawnPos());
    }

    private static JsonObject roll(ServerLevel level, String path, int rolls, BlockPos origin) {
        String namespace = path.equals("chests/expedition_journal") ? "agartha" : "minecraft";
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(namespace, path));
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        int rimeshards = 0, compasses = 0, polar = 0, campMaps = 0, mawMaps = 0, otherMaps = 0, withRimeshard = 0;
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
                    if (name.contains("maw_expedition")) mawMaps++;
                    else if (name.contains("expedition_camp")) campMaps++;
                    else otherMaps++;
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
        o.addProperty("expedition_camp_maps", campMaps);
        o.addProperty("maw_expedition_maps", mawMaps);
        o.addProperty("other_filled_maps", otherMaps);
        return o;
    }
}
