package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.mill.MillPower;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaMills;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.vril.WayshrineBlock;
import dev.agartha.world.Leylines;
import dev.agartha.world.structure.HollowedWarrenStructure;
import dev.agartha.world.structure.MegastructureFatigue;
import dev.agartha.world.structure.MillWheel;
import dev.agartha.world.structure.MillWheelBlock;
import dev.agartha.world.structure.WarrenModulePiece;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Generates one start of each new ruin, including every chunk touched by its pieces. */
final class WarrenSettlementValidation {
    private static final String[] SITES = {"hollowed_warren", "penitents_rest", "abandoned_vael_outpost", "vael_farmstead",
            "vael_hamlet", "vael_village", "vael_dried_fields", "vael_mill_ruin",
            "vael_outpost_intact", "vael_farmstead_intact", "vael_hamlet_intact", "vael_village_intact",
            "vael_fields_intact", "vael_mill_intact"};

    private WarrenSettlementValidation() {}

    static JsonObject run(ServerLevel level, boolean includeSettlements) {
        JsonObject report = new JsonObject();
        if (!includeSettlements) {
            report.add("hollowed_warren", check(level, "hollowed_warren"));
            report.add("penitents_rest", check(level, "penitents_rest"));
            return report;
        }
        for (String name : SITES) {
            Agartha.LOGGER.info("[SeedValidator] generating {}", name);
            report.add(name, check(level, name));
        }
        return report;
    }

    static JsonObject check(ServerLevel level, String name) {
        JsonObject result = new JsonObject();
        JsonArray problems = new JsonArray();
        result.add("problems", problems);
        var key = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name));
        Holder<Structure> holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key);
        // The mill has a narrow placement window. Use the same search radius as /locate.
        boolean mill = name.equals("vael_mill_ruin") || name.equals("vael_mill_intact");
        boolean intact = name.endsWith("_intact");
        int radius = mill ? (intact ? 160 : 100) : intact ? 72 : 48;
        var location = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, radius, false);
        if (location == null) {
            problems.add("no start found");
            return result;
        }
        BlockPos at = location.getFirst();
        var start = level.getChunk(at.getX() >> 4, at.getZ() >> 4).getStartForStructure(holder.value());
        if (start == null || !start.isValid()) {
            problems.add("locate returned a chunk without a valid start");
            return result;
        }
        // Not the start's box for a settlement: terrain adaptation pads that one.
        boolean warren = name.equals("hollowed_warren") || name.equals("penitents_rest");
        BoundingBox box = warren ? start.getBoundingBox()
                : start.getPieces().getFirst().getBoundingBox();
        result.addProperty("bounds", box.toString());
        for (var piece : start.getPieces()) {
            BoundingBox bounds = piece.getBoundingBox();
            for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
                for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) level.getChunk(x, z);
            }
        }
        if (warren) {
            checkWarren(level, start, result, problems, name.equals("penitents_rest"));
        } else {
            if (start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
                String filename = name.equals("vael_mill_ruin") ? "river_mill" : name;
                var template = level.getServer().getStructureManager().get(Identifier.fromNamespaceAndPath(
                        Agartha.MOD_ID, name + "/" + filename)).orElseThrow();
                var ground = new JsonObject();
                var settings = new StructurePlaceSettings().setRotation(piece.getRotation());
                for (var grass : template.filterBlocks(piece.getPosition(), settings, Blocks.GRASS_BLOCK)) {
                    var state = level.getBlockState(grass.pos());
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        problems.add("missing settlement ground at " + grass.pos().toShortString());
                    }
                    String block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                    ground.addProperty(block, ground.has(block) ? ground.get(block).getAsInt() + 1 : 1);
                }
                result.add("template_grass_surfaces", ground);
                result.addProperty("biome", level.getBiome(box.getCenter()).getRegisteredName());
            }
            if (mill) {
                checkMill(level, start, result, problems);
                if (intact && start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
                    checkWheel(level, piece, result, problems);
                }
            }
            int caches = 0;
            String cache = intact ? "vael_intact" : name;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (isCache(level, pos, cache)) caches++;
            }
            result.addProperty("loot_caches", caches);
            if (caches != 1) problems.add("expected one settlement cache");
            Leylines lines = Leylines.forSeed(level.getSeed());
            if (intact) {
                checkIntact(level, box, lines, mill, result, problems);
                return result;
            }
            int remote = mill ? dev.agartha.world.structure.VaelMillRuinStructure.LEYLINE_DISTANCE : 1280;
            for (int x : new int[]{box.minX() - 16, box.maxX() + 16}) {
                for (int z : new int[]{box.minZ() - 16, box.maxZ() + 16}) {
                    double[] nearest = lines.nearestPoint(x, z);
                    if (lines.nodeNear(x, z, remote) != null
                            || nearest != null && Math.hypot(nearest[0] - x, nearest[1] - z) < remote) {
                        problems.add("a padded settlement corner is within " + remote + " blocks of a leyline or node");
                    }
                }
            }
        }
        return result;
    }

    /** An intact settlement: kept near a leyline, none under it, and nothing left of the ruin's decay. */
    private static void checkIntact(ServerLevel level, BoundingBox box, Leylines lines, boolean mill, JsonObject result,
            JsonArray problems) {
        int cx = (box.minX() + box.maxX()) / 2, cz = (box.minZ() + box.maxZ()) / 2;
        double[] nearest = lines.nearestPoint(cx, cz);
        double distance = nearest == null ? Double.MAX_VALUE : Math.hypot(nearest[0] - cx, nearest[1] - cz);
        result.addProperty("leyline_distance", Math.round(distance));
        int reach = mill ? dev.agartha.world.structure.VaelMillRuinStructure.NEAR_REACH
                : dev.agartha.world.structure.VaelSiteStructure.NEAR_LINE_REACH;
        if (!dev.agartha.world.structure.VaelSiteStructure.nearLeyline(level.getSeed(), cx, cz, reach + 32)) {
            problems.add("an intact settlement is not near a leyline or node");
        }
        int onLine = 0, decay = 0, crops = 0;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                if (lines.strength(x, z) > 0.0) onLine++;
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(pos);
            if (state.is(net.minecraft.world.level.block.Blocks.COBWEB)
                    || state.is(dev.agartha.registry.AgarthaBlocks.VAEL_STONE_MOSSY.get())) decay++;
            if (state.is(dev.agartha.registry.AgarthaBlocks.DEEPWHEAT.get())) crops++;
        }
        result.addProperty("columns_on_leyline", onLine);
        result.addProperty("decay_blocks", decay);
        result.addProperty("crops", crops);
        if (onLine > 0) problems.add(onLine + " columns of an intact settlement lie on a leyline");
        if (decay > 0) problems.add(decay + " cobwebs or mossy blocks left in an intact settlement");
    }

    private static void checkWheel(ServerLevel level, PoolElementStructurePiece piece, JsonObject result, JsonArray problems) {
        BlockPos axle = MillWheel.axle(piece);
        var rotation = piece.getRotation();
        var expected = AgarthaBlocks.MILL_WHEEL.get().defaultBlockState()
                .setValue(MillWheelBlock.FACING, rotation.rotate(Direction.EAST)).setValue(MillPower.TURNING, true);
        result.addProperty("wheel_axle", axle.toShortString());
        result.addProperty("wheel_facing", expected.getValue(MillWheelBlock.FACING).getName());
        if (!level.getBlockState(axle).equals(expected) || !(level.getBlockEntity(axle) instanceof MillWheelBlock.Axle)) {
            problems.add("generated wheel axle or its orientation is missing");
            return;
        }
        for (var part : MillWheel.parts()) {
            if (part.offset().equals(BlockPos.ZERO)) continue;
            var state = level.getBlockState(axle.offset(part.offset().rotate(rotation)));
            if (!state.isAir() && !state.is(Blocks.WATER)) {
                problems.add("static wood or an obstruction remains in the wheel at " + part.offset().toShortString());
                break;
            }
        }

        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        var turningShaft = AgarthaMills.MILL_SHAFT.get().defaultBlockState().setValue(MillPower.TURNING, true).rotate(rotation);
        for (var part : MillWheel.shaftParts()) {
            if (!level.getBlockState(axle.offset(part.offset().rotate(rotation))).equals(turningShaft)) {
                problems.add("the turning shaft is missing or broken at " + part.offset().toShortString());
                break;
            }
        }
        BlockPos stone = axle.offset(MillWheel.GRINDSTONE.rotate(rotation));
        if (!level.getBlockState(stone).equals(AgarthaMills.MILL_GRINDSTONE.get().defaultBlockState().setValue(MillPower.TURNING, true).rotate(rotation))) {
            problems.add("the shaft does not end at a turning grindstone");
        }

        // Recreate a mill where the wheel already turns but the shaft is still built from blocks.
        level.setBlock(axle, Blocks.AIR.defaultBlockState(), flags);
        level.setBlock(axle, expected, flags);
        var shaft = MillWheel.shaftParts();
        for (var part : shaft) {
            level.setBlock(axle.offset(part.offset().rotate(rotation)), part.old().rotate(rotation), flags);
        }
        var end = shaft.getFirst();
        BlockPos endPos = axle.offset(end.offset().rotate(rotation));
        level.setBlock(endPos, Blocks.AIR.defaultBlockState(), flags);
        if (MillWheel.tryUpgrade(level, piece)) problems.add("a dismantled shaft was replaced");
        level.setBlock(endPos, end.old().rotate(rotation), flags);
        boolean shaftUpgraded = MillWheel.tryUpgrade(level, piece)
                && shaft.stream().allMatch(part -> level.getBlockState(axle.offset(part.offset().rotate(rotation))).is(AgarthaMills.MILL_SHAFT.get()))
                && !MillWheel.tryUpgrade(level, piece);
        result.addProperty("legacy_shaft_upgraded", shaftUpgraded);
        if (!shaftUpgraded) problems.add("legacy shaft did not attach exactly once");

        // Recreate the older, fully static wheel and shaft as well.
        for (var part : shaft) {
            level.setBlock(axle.offset(part.offset().rotate(rotation)), part.old().rotate(rotation), flags);
        }
        for (var part : MillWheel.parts()) {
            level.setBlock(axle.offset(part.offset().rotate(rotation)), part.old().rotate(rotation), flags);
        }
        var spoke = MillWheel.parts().getFirst();
        BlockPos spokePos = axle.offset(spoke.offset().rotate(rotation));
        level.setBlock(spokePos, Blocks.AIR.defaultBlockState(), flags);
        if (MillWheel.tryUpgrade(level, piece)) problems.add("a dismantled legacy wheel was replaced");
        level.setBlock(spokePos, spoke.old().rotate(rotation), flags);
        boolean upgraded = MillWheel.tryUpgrade(level, piece) && level.getBlockState(axle).is(AgarthaBlocks.MILL_WHEEL.get())
                && shaft.stream().allMatch(part -> level.getBlockState(axle.offset(part.offset().rotate(rotation))).is(AgarthaMills.MILL_SHAFT.get()))
                && !MillWheel.tryUpgrade(level, piece);
        result.addProperty("legacy_wheel_upgraded", upgraded);
        if (!upgraded) problems.add("legacy wheel did not upgrade exactly once");
        if (!level.getFluidState(axle.below(3)).is(FluidTags.WATER)) problems.add("wheel upgrade drained the race");
    }

    /** The race's water surface in the river mill template (layer 1). */
    private static final int RACE_SURFACE = 1;

    private static void checkMill(ServerLevel level, StructureStart start, JsonObject result, JsonArray problems) {
        if (!(start.getPieces().getFirst() instanceof PoolElementStructurePiece mill)) {
            problems.add("expected a mill template piece");
            return;
        }
        var context = StructurePieceSerializationContext.fromLevel(level);
        var tag = start.createTag(context, start.getChunkPos());
        var restored = StructureStart.loadStaticStart(context, tag, level.getSeed());
        if (restored == null || !tag.equals(restored.createTag(context, restored.getChunkPos()))) {
            problems.add("mill did not round-trip through the saved start");
        }

        JsonArray depths = new JsonArray();
        for (int z : new int[]{-5, -1, 28, 32}) {
            BlockPos surface = millPos(mill, 19, RACE_SURFACE, z);
            int depth = 0;
            while (level.getFluidState(surface.below(depth)).is(FluidTags.WATER)) depth++;
            depths.add(depth);
            if (depth < dev.agartha.world.structure.VaelMillRuinStructure.RACE_DEPTH) problems.add("shallow or dry natural river outside the mill at " + surface.toShortString());
        }
        result.add("natural_river_depths", depths);

        int wetSections = 0;
        JsonArray drySections = new JsonArray();
        for (int z = -1; z <= 28; z++) {
            boolean wet = true;
            // Both sides of the wheel, which stands in the middle of the race (x 19, z 14-16).
            for (int x : new int[]{17, 18, 20, 21}) {
                wet &= level.getFluidState(millPos(mill, x, RACE_SURFACE, z)).is(FluidTags.WATER);
            }
            if (wet) wetSections++;
            else {
                StringBuilder dry = new StringBuilder("z" + z + ":");
                for (int x : new int[]{17, 18, 20, 21}) {
                    dry.append(' ').append(level.getBlockState(millPos(mill, x, RACE_SURFACE, z)).getBlock().getDescriptionId()
                            .replace("block.minecraft.", "").replace("block.agartha.", ""));
                }
                drySections.add(dry.toString());
            }
        }
        result.add("dry_race_sections", drySections);
        result.addProperty("wet_race_sections", wetSections);
        if (wetSections != 30) problems.add("race is interrupted between the river mouths");

        // Nothing of the bank may stand over the race: the ground above it was cleared.
        int blocked = 0;
        for (int z = 0; z < 28; z++) {
            for (int x : new int[]{17, 18, 20, 21}) {
                var above = level.getBlockState(millPos(mill, x, RACE_SURFACE + 1, z));
                if (!above.isAir() && !above.is(net.minecraft.world.level.block.Blocks.WATER)) blocked++;
            }
        }
        result.addProperty("blocks_over_race", blocked);
        if (blocked > 0) problems.add(blocked + " blocks over the race");
    }

    private static BlockPos millPos(PoolElementStructurePiece mill, int x, int y, int z) {
        return mill.getPosition().offset(new BlockPos(x, y, z).rotate(mill.getRotation()));
    }

    private static boolean isCache(ServerLevel level, BlockPos pos, String name) {
        if (level.getBlockEntity(pos) instanceof RandomizableContainer container && container.getLootTable() != null) {
            var loot = container.getLootTable().identifier();
            return loot.getNamespace().equals(Agartha.MOD_ID) && loot.getPath().equals("chests/" + name);
        }
        return false;
    }

    /** The full Warren, or with {@code restOnly} the standalone Penitent's Rest: the ladder room and the Rest's
     *  three rooms on one level, all reachable from the ladder. */
    private static void checkWarren(ServerLevel level, StructureStart start, JsonObject result, JsonArray problems,
            boolean restOnly) {
        var context = StructurePieceSerializationContext.fromLevel(level);
        var tag = start.createTag(context, start.getChunkPos());
        var restored = StructureStart.loadStaticStart(context, tag, level.getSeed());
        if (restored == null || !tag.equals(restored.createTag(context, restored.getChunkPos()))) {
            problems.add("Warren pieces did not round-trip through the saved start");
        }
        Set<Integer> floors = new HashSet<>();
        JsonArray stairs = new JsonArray();
        int guards = 0, entranceFlights = 0, ladders = 0;
        List<WarrenModulePiece> rooms = new ArrayList<>();
        List<WarrenModulePiece> passages = new ArrayList<>();
        WarrenModulePiece mouth = null, throne = null, refuge = null, homes = null;
        var modules = start.getPieces().stream().filter(WarrenModulePiece.class::isInstance)
                .map(WarrenModulePiece.class::cast).toList();
        Set<Integer> corridorLengths = new java.util.TreeSet<>();
        var shafts = start.getPieces().stream().filter(HollowedWarrenStructure.Shaft.class::isInstance)
                .map(HollowedWarrenStructure.Shaft.class::cast).toList();
        var entryShaft = shafts.stream().filter(shaft -> !shaft.throneReturn()).findFirst().orElseThrow();
        for (var module : modules) {
            String name = module.module();
            if (name.startsWith("passage") || name.startsWith("stair") || name.equals("throne_passage")) {
                passages.add(module);
                checkPassage(level, module, problems);
                int rise = passageRise(module);
                if (rise == 0) corridorLengths.add(module.templateLength());
                else {
                    if (module.at(3, 0, 0).getY() >= 58) entranceFlights++;
                    stairs.add(module.at(3, 0, 0).subtract(start.getChunkPos().getMiddleBlockPosition(0)).toShortString()
                            + " to " + module.at(3, rise, module.templateLength() - 1)
                                    .subtract(start.getChunkPos().getMiddleBlockPosition(0)).toShortString());
                }
                continue;
            }
            switch (name) {
                case "return_shaft" -> checkReturn(level, module, problems);
                case "ladder_shaft" -> {
                    ladders++;
                    for (int y = 1; y <= 17; y++) {
                        if (!level.getBlockState(module.at(1, y, 1)).is(Blocks.LADDER)) {
                            problems.add("broken ladder between storeys at " + module.at(1, y, 1).toShortString());
                            break;
                        }
                    }
                }
                default -> {
                    rooms.add(module);
                    floors.add(module.getBoundingBox().minY());
                    switch (module.module()) {
                        case "altar" -> checkAltar(level, module, problems);
                        case "crypt", "forge" -> checkSpawner(level, module.at(10, 1, 5), problems);
                        case "refectory" -> checkSpawner(level, module.at(10, 1, 7), problems);
                        case "guard" -> {
                            guards++;
                            checkCache(level, module.at(2, 2, 4), "warren_supplies", problems);
                            checkSpawner(level, module.at(10, 1, 5), problems);
                        }
                        case "penitents_rest" -> {
                            refuge = module;
                            checkRestSpawns(level, module.at(7, 1, 7), problems);
                            checkCache(level, module.at(2, 1, 4), "warren_refuge", problems);
                            checkAisle(level, module, 7, 1, 13, problems);
                            for (int x = 1; x <= 13; x++) {
                                if (!walkableFloor(level, module.at(x, 0, 7))) {
                                    problems.add("blocked cross aisle in Penitent refuge at local x=" + x);
                                    break;
                                }
                            }
                        }
                        case "penitent_homes" -> {
                            homes = module;
                            checkRestSpawns(level, module.at(7, 1, 7), problems);
                            checkAisle(level, module, 7, 1, 13, problems);
                            for (int x = 1; x <= 13; x++) for (int z = 6; z <= 8; z++) {
                                if (!walkableFloor(level, module.at(x, 0, z))) problems.add("blocked housing aisle at " + x + "," + z);
                            }
                        }
                        case "penitent_memorial" -> {
                            checkRestSpawns(level, module.at(7, 1, 7), problems);
                            var altar = level.getBlockState(module.at(7, 1, 9));
                            if (!altar.is(AgarthaMagic.HOLLOW_ALTAR.get()) || !altar.getValue(WayshrineBlock.LIT)) {
                                problems.add("missing fed altar at the Penitent memorial");
                            }
                        }
                        case "ladder_hall" -> {
                            for (int x : new int[]{4, 10}) checkCache(level, module.at(x, 2, x), "warren_supplies", problems);
                        }
                        case "entry_mouth" -> {
                            checkCache(level, module.at(4, 2, 3), "warren_supplies", problems);
                            mouth = module;
                            int ground = entryShaft.getBoundingBox().maxY() - 4;
                            int ladder = ground - module.getBoundingBox().minY();
                            result.addProperty("surface_ladder_blocks", ladder);
                            checkSurfaceLadder(level, module, ground, problems);
                        }
                        case "burrow" -> checkCache(level, module.at(4, 1, 11), "warren_burrow", problems);
                        case "throne" -> {
                            throne = module;
                            checkThrone(level, module, problems);
                            if (hollowedSpawnBlocked(level, module.at(14, 1, 16), EntitySpawnReason.NATURAL)) {
                                problems.add("Penitent spawn protection reached the Warren throne");
                            }
                        }
                    }
                }
            }
        }
        // The passage beside the refuge; on the standalone Rest's square the quarters lie diagonally across.
        var neighbour = restOnly ? modules.stream().filter(module -> module.module().equals("penitent_memorial"))
                .findFirst().orElse(null) : homes;
        if (refuge != null && neighbour != null) {
            BlockPos a = refuge.at(7, 1, 7);
            BlockPos b = neighbour.at(7, 1, 7);
            checkRestSpawns(level, new BlockPos((a.getX() + b.getX()) / 2, a.getY(), (a.getZ() + b.getZ()) / 2), problems);
        }
        if (!restOnly) checkWarrenDarkness(level, modules, result, problems);
        result.addProperty("rooms", rooms.size());
        result.addProperty("ladders_between_storeys", ladders);
        JsonObject kinds = new JsonObject();
        for (String kind : new String[]{"library", "cells", "device", "treasury", "great_hall", "ladder_hall", "forge", "crypt", "refectory"}) {
            kinds.addProperty(kind, rooms.stream().filter(room -> room.module().equals(kind)).count());
        }
        result.add("wing_rooms", kinds);
        result.addProperty("entrance_stair_flights", entranceFlights);
        result.addProperty("modules", modules.size());
        result.add("stairs", stairs);
        result.addProperty("storeys", floors.size());
        JsonArray lengths = new JsonArray();
        corridorLengths.forEach(lengths::add);
        result.add("corridor_lengths", lengths);
        if (restOnly) {
            if (rooms.size() != 4 || !stairs.isEmpty()) problems.add("expected the ladder room and three Rest rooms on one level, no stairs");
            if (mouth != null && refuge != null) checkDescent(rooms, passages, mouth, refuge, result, problems);
            for (String required : new String[]{"entry_mouth", "penitents_rest", "penitent_homes", "penitent_memorial"}) {
                if (modules.stream().filter(module -> module.module().equals(required)).count() != 1) {
                    problems.add("expected exactly one " + required);
                }
            }
            for (String absent : new String[]{"throne", "return_shaft", "altar", "burrow", "guard", "landing", "ossuary", "root_chamber",
                    "library", "cells", "device", "treasury", "great_hall", "ladder_hall", "ladder_shaft"}) {
                if (modules.stream().anyMatch(module -> module.module().equals(absent))) problems.add("a Rest has a " + absent);
            }
            return;
        }
        var returnShaft = shafts.stream().filter(HollowedWarrenStructure.Shaft::throneReturn).findFirst();
        if (returnShaft.isPresent()) {
            checkSurfaceReturn(level, returnShaft.get(), result, problems);
            if (throne != null && !returnShaft.get().ladderFoot().equals(throne.at(25, 1, 2)))
                problems.add("return ladder outside the rear throne corner");
        } else if (modules.stream().noneMatch(module -> module.module().equals("return_shaft"))) problems.add("missing throne return");
        if (ladders != 4) problems.add("expected four ladders between storeys, found " + ladders);
        for (var kind : kinds.entrySet()) {
            if (kind.getValue().getAsInt() == 0) problems.add("no " + kind.getKey() + " room");
        }
        if (corridorLengths.size() < 3 || corridorLengths.stream().noneMatch(length -> length <= 7)) {
            problems.add("expected a mix of short and long flat corridors");
        }
        if (floors.size() < 6 || entranceFlights < 2 || stairs.size() != entranceFlights + 3 || guards != 2 || rooms.size() < 30
                || start.getBoundingBox().getXSpan() < 155 || start.getBoundingBox().getZSpan() < 155) {
            problems.add("incomplete multi-storey layout");
        }
        if (throne != null && throne.getBoundingBox().minY() != floors.stream().mapToInt(Integer::intValue).min().orElseThrow()) {
            problems.add("throne is above the deepest storey");
        }
        if (mouth != null && throne != null) {
            checkDescent(rooms, passages, mouth, throne, result, problems);
            checkMiningFatigue(level, start, throne.at(14, 1, 16), result, problems);
            // The rest of the Warren is free of it: nothing there is sealed.
            for (var room : modules) if (room.module().equals("penitents_rest") || room.module().equals("altar"))
                MegastructureFatigue.check(level, room.at(7, 1, 7), false, room.module(), problems);
        }
        if (throne != null) {
            result.add("hollow_king", dev.agartha.boss.HollowThrone.validate(level, new dev.agartha.boss.HollowThrone.Throne(
                    level, start.getChunkPos(), throne, returnShaft.orElse(null)), problems));
        }
        for (String required : new String[]{"entry_mouth", "penitents_rest", "penitent_homes", "penitent_memorial",
                "altar", "throne", "burrow"}) {
            if (modules.stream().filter(module -> module.module().equals(required)).count() != 1) {
                problems.add("expected exactly one " + required);
            }
        }
    }

    private static void checkMiningFatigue(ServerLevel level, StructureStart start, BlockPos inside,
            JsonObject result, JsonArray problems) {
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WarrenValidation"));
        player.setPos(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
        var tick = new PlayerTickEvent.Post(player);
        MegastructureFatigue.onPlayerTick(tick);
        var effect = player.getEffect(MobEffects.MINING_FATIGUE);
        if (effect == null || effect.getAmplifier() != 2 || effect.isInfiniteDuration()) {
            problems.add("expected timed Mining Fatigue III inside the throne room");
            return;
        }
        player.setPos(player.getX(), start.getBoundingBox().maxY() + 8, player.getZ());
        for (int i = 0; i < 20; i++) effect.tickServer(level, player, () -> {});
        int remaining = effect.getDuration();
        player.tickCount = 20;
        MegastructureFatigue.onPlayerTick(tick);
        if (remaining > 5 || effect.getDuration() != remaining) problems.add("Mining Fatigue renewed after leaving the Warren");
        result.addProperty("mining_fatigue_amplifier", effect.getAmplifier());
    }

    private static void checkSurfaceLadder(ServerLevel level, WarrenModulePiece mouth, int ground, JsonArray problems) {
        BlockPos foot = mouth.at(7, 0, 9);
        if (ground - foot.getY() < 1 || ground - foot.getY() > 15) problems.add("surface ladder should be at most 15 blocks");
        for (int y = foot.getY() + 1; y <= ground; y++) {
            if (!level.getBlockState(foot.atY(y)).is(Blocks.LADDER)) {
                problems.add("broken surface access ladder at y=" + y);
                break;
            }
        }
        if (!hasClearance(level, foot.atY(ground + 1))) problems.add("blocked surface ladder exit");
        if (!hasClearance(level, mouth.at(7, 1, 4)) || !hasClearance(level, mouth.at(7, 2, 4))) {
            problems.add("blocked walk from the surface ladder into the landing");
        }
    }

    /** Follow each open step down from the mouth, with the separate return ladder excluded. */
    private static void checkDescent(List<WarrenModulePiece> rooms, List<WarrenModulePiece> passages,
            WarrenModulePiece mouth, WarrenModulePiece throne, JsonObject result, JsonArray problems) {
        Map<WarrenModulePiece, List<WarrenModulePiece>> connectsDown = new HashMap<>();
        Map<Integer, WarrenModulePiece> arrivals = new HashMap<>();
        Map<Integer, WarrenModulePiece> descents = new TreeMap<>();
        arrivals.put(mouth.getBoundingBox().minY(), mouth);
        Set<BlockPos> doorways = new HashSet<>();
        for (WarrenModulePiece passage : passages) {
            BlockPos low = passage.at(3, 0, -1), high = passage.at(3, passageRise(passage), passage.templateLength());
            if (!doorways.add(low) | !doorways.add(high)) problems.add("passages share a doorway near " + low.toShortString());
            WarrenModulePiece lower = roomAt(rooms, low), upper = roomAt(rooms, high);
            if (lower == null || upper == null) {
                problems.add("passage missing a room connection at " + low.toShortString());
                continue;
            }
            connectsDown.computeIfAbsent(upper, room -> new ArrayList<>()).add(lower);
            if (low.getY() == high.getY()) {
                connectsDown.computeIfAbsent(lower, room -> new ArrayList<>()).add(upper);
            } else if (high.getY() > 58) {
                if (descents.put(high.getY(), upper) != null || arrivals.put(low.getY(), lower) != null) {
                    problems.add("expected one stair between entrance floors near y=" + high.getY());
                }
            }
        }
        Set<WarrenModulePiece> visited = new HashSet<>();
        ArrayDeque<WarrenModulePiece> pending = new ArrayDeque<>();
        visited.add(mouth);
        pending.add(mouth);
        while (!pending.isEmpty()) {
            for (WarrenModulePiece room : connectsDown.getOrDefault(pending.removeFirst(), List.of())) {
                if (visited.add(room)) pending.add(room);
            }
        }
        if (!visited.contains(throne)) problems.add("no continuous descent from the entrance to the " + throne.module());
        if (visited.size() != rooms.size()) problems.add("some Warren rooms are unreachable from the entrance");
        JsonObject entranceFloors = new JsonObject();
        result.add("entrance_floors", entranceFloors);
        descents.forEach((y, descent) -> {
            WarrenModulePiece arrival = arrivals.get(y);
            if (arrival == null) {
                problems.add("missing arrival room on entrance floor y=" + y);
                return;
            }
            checkEntranceFloor(connectsDown, arrival, descent, y, entranceFloors, problems);
        });
    }

    private static void checkEntranceFloor(Map<WarrenModulePiece, List<WarrenModulePiece>> connections,
            WarrenModulePiece arrival, WarrenModulePiece descent, int y, JsonObject entranceFloors, JsonArray problems) {
        Map<WarrenModulePiece, Integer> distance = new HashMap<>();
        ArrayDeque<WarrenModulePiece> pending = new ArrayDeque<>();
        distance.put(arrival, 0);
        pending.add(arrival);
        int totalExits = 0, deadEnds = 0;
        while (!pending.isEmpty()) {
            WarrenModulePiece room = pending.removeFirst();
            int exits = 0;
            for (WarrenModulePiece next : connections.getOrDefault(room, List.of())) {
                if (next.getBoundingBox().minY() != y) continue;
                exits++;
                if (distance.putIfAbsent(next, distance.get(room) + 1) == null) pending.add(next);
            }
            totalExits += exits;
            if (exits == 1 && room != arrival && room != descent) deadEnds++;
        }
        int walksToDescent = distance.getOrDefault(descent, -1);
        int loops = totalExits / 2 - distance.size() + 1;
        JsonObject floor = new JsonObject();
        floor.addProperty("rooms", distance.size());
        floor.addProperty("passages_to_descent", walksToDescent);
        floor.addProperty("loops", loops);
        floor.addProperty("dead_ends", deadEnds);
        entranceFloors.add(Integer.toString(y), floor);
        if (walksToDescent != 3 || loops != 1 || deadEnds != 0) {
            problems.add("expected one loop, no blind galleries and three passages to the stairs on entrance floor y=" + y);
        }
    }

    private static WarrenModulePiece roomAt(List<WarrenModulePiece> rooms, BlockPos pos) {
        for (WarrenModulePiece room : rooms) {
            BoundingBox box = room.getBoundingBox();
            if (box.minY() == pos.getY() && box.isInside(pos)) return room;
        }
        return null;
    }

    private static int passageRise(WarrenModulePiece module) {
        return switch (module.module()) {
            case "stair" -> 16;
            case "stair_half" -> 8;
            default -> 0;
        };
    }

    private static void checkPassage(ServerLevel level, WarrenModulePiece module, JsonArray problems) {
        int length = module.templateLength(), rise = passageRise(module);
        int run = length - 1;
        for (int z = -1; z <= length; z++) {
            int y = Math.ceilDiv(Math.clamp(z, 0, run) * rise, run);
            BlockPos floor = module.at(3, y, z);
            boolean step = z > 0 && z < length && y > Math.ceilDiv((z - 1) * rise, run);
            var floorState = level.getBlockState(floor);
            boolean supported = step ? floorState.is(Blocks.COBBLED_DEEPSLATE_STAIRS)
                    : !floorState.getCollisionShape(level, floor).isEmpty();
            if (!supported || !hasClearance(level, floor.above()) || !hasClearance(level, floor.above(2))) {
                problems.add("blocked " + module.module() + " at " + floor.toShortString() + " (local z=" + z + ")" +
                        ": " + level.getBlockState(floor) + ", " + level.getBlockState(floor.above()) + ", "
                        + level.getBlockState(floor.above(2)));
                break;
            }
        }
    }

    private static boolean hasClearance(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    private static void checkRestSpawns(ServerLevel level, BlockPos pos, JsonArray problems) {
        for (EntitySpawnReason reason : List.of(EntitySpawnReason.NATURAL, EntitySpawnReason.SPAWNER)) {
            if (!hollowedSpawnBlocked(level, pos, reason)) problems.add("unblocked Hollowed " + reason + " spawn at " + pos.toShortString());
        }
        if (hollowedSpawnBlocked(level, pos, EntitySpawnReason.COMMAND)) {
            problems.add("Penitent spawn protection blocked an operator summon at " + pos.toShortString());
        }
    }

    private static boolean hollowedSpawnBlocked(ServerLevel level, BlockPos pos, EntitySpawnReason reason) {
        var hollowed = AgarthaEntities.HOLLOWED.get().create(level, reason);
        if (hollowed == null) throw new IllegalStateException("Could not create Hollowed for spawn validation");
        hollowed.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        var event = new FinalizeSpawnEvent(hollowed, level, hollowed.getX(), hollowed.getY(), hollowed.getZ(),
                level.getCurrentDifficultyAt(pos), reason, null, null);
        return NeoForge.EVENT_BUS.post(event).isSpawnCancelled();
    }

    private static boolean walkableFloor(ServerLevel level, BlockPos floor) {
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                && hasClearance(level, floor.above()) && hasClearance(level, floor.above(2));
    }

    private static void checkAisle(ServerLevel level, WarrenModulePiece module, int x, int start, int end,
            JsonArray problems) {
        for (int z = start; z <= end; z++) {
            if (!walkableFloor(level, module.at(x, 0, z))) {
                problems.add("blocked aisle in " + module.module() + " at local z=" + z);
                return;
            }
        }
    }

    private static void checkAltar(ServerLevel level, WarrenModulePiece module, JsonArray problems) {
        BlockPos altar = module.at(7, 1, 7);
        if (!level.getBlockState(altar).is(AgarthaMagic.HOLLOW_ALTAR.get())
                || !level.getBlockState(altar.above()).is(AgarthaMagic.OFFERING_BOWL.get())) {
            problems.add("missing Hollow Altar or its bowl");
        } else {
            var circle = OfferingBowlBlockEntity.circle(level, altar.above());
            if (circle.unlitCandles() != 4 || circle.roots() < 2) problems.add("incomplete Feeding circle: " + circle);
        }
        checkCache(level, module.at(10, 1, 10), "warren_altar", problems);
    }

    /** Count open floor positions passing the same light and spawn checks used by the dungeon. */
    private static void checkWarrenDarkness(ServerLevel level, List<WarrenModulePiece> modules,
            JsonObject result, JsonArray problems) {
        var random = net.minecraft.util.RandomSource.create(12345);
        var type = AgarthaEntities.HOLLOWED.get();
        JsonArray samples = new JsonArray();
        int darkPassageFloor = 0;
        for (var module : modules) {
            String name = module.module();
            boolean passage = name.startsWith("passage");
            BlockPos center = switch (name) {
                case "guard", "forge", "crypt" -> module.at(10, 1, 5);
                case "refectory" -> module.at(10, 1, 7);
                case "treasury" -> module.at(10, 1, 10);
                case "great_hall" -> module.at(18, 1, 18);
                default -> null;
            };
            if (!passage && center == null) continue;
            int open = 0, dark = 0, eligible = 0;
            var box = module.getBoundingBox();
            int y = box.minY() + 1;
            var reason = passage ? EntitySpawnReason.NATURAL : EntitySpawnReason.SPAWNER;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), y, box.minZ(), box.maxX(), y, box.maxZ())) {
                if (center != null && (Math.abs(pos.getX()-center.getX()) > 4 || Math.abs(pos.getZ()-center.getZ()) > 4)) continue;
                if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                        || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
                open++;
                if (level.getBrightness(LightLayer.BLOCK, pos) == 0) dark++;
                if (dev.agartha.entity.Hollowed.checkSpawnRules(type, level, reason, pos, random)) eligible++;
            }
            JsonObject sample = new JsonObject();
            sample.addProperty("module", name);
            sample.addProperty("open", open);
            sample.addProperty("dark", dark);
            sample.addProperty("eligible", eligible);
            samples.add(sample);
            if (passage) darkPassageFloor += dark;
            else if (eligible == 0) problems.add("no dark spawn floor in " + name + " at " + center);
        }
        if (darkPassageFloor == 0) problems.add("no dark floor in the Warren passages");
        result.add("spawn_floor", samples);
    }

    private static void checkSpawner(ServerLevel level, BlockPos pos, JsonArray problems) {
        if (!(level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner)
                || !spawner.saveWithoutMetadata(level.registryAccess()).getCompoundOrEmpty("SpawnData")
                        .getCompoundOrEmpty("entity").getStringOr("id", "").equals("agartha:hollowed")) {
            problems.add("missing Hollowed spawner at " + pos.toShortString());
        }
    }

    private static void checkThrone(ServerLevel level, WarrenModulePiece module, JsonArray problems) {
        BoundingBox box = module.getBoundingBox();
        if (box.getXSpan() != 29 || box.getYSpan() != 25 || box.getZSpan() != 29) problems.add("wrong throne bounds");
        checkAisle(level, module, 14, 12, 27, problems);
        for (int y = 1; y <= 21; y++) {
            if (!hasClearance(level, module.at(14, y, 16))) {
                problems.add("insufficient open height in the throne nave at level " + y);
                break;
            }
        }
        Vec3i uphill = module.at(14, 0, 9).subtract(module.at(14, 0, 10));
        Direction uphillFacing = Direction.getApproximateNearest(uphill.getX(), 0, uphill.getZ());
        for (int z = 9; z <= 11; z++) {
            BlockPos stair = module.at(14, 12 - z, z);
            var state = level.getBlockState(stair);
            if (!(state.getBlock() instanceof StairBlock) || state.getValue(BlockStateProperties.HALF) != Half.BOTTOM
                    || state.getValue(BlockStateProperties.HORIZONTAL_FACING) != uphillFacing
                    || !hasClearance(level, stair.above()) || !hasClearance(level, stair.above(2))) {
                problems.add("missing or obstructed stairs to the throne dais");
                break;
            }
        }
        for (int x : new int[]{11, 17}) {
            if (!hasClearance(level, module.at(x, 1, 19))) problems.add("obstructed throne nave floor");
        }
        if (!hasClearance(level, module.at(14, 1, 28))
                || !hasClearance(level, module.at(14, 1, 27))) {
            problems.add("throne main doorway is obstructed");
        }
        for (int z : new int[]{5, 13, 19, 24}) {
            BlockPos ribLamp = module.at(14, 21, z);
            if (!supportedLantern(level, ribLamp)) {
                problems.add("missing or unsupported throne roof lantern at " + ribLamp.toShortString());
            }
        }
        checkCache(level, module.at(7, 1, 6), "warren_throne", problems);
    }

    private static boolean supportedLantern(ServerLevel level, BlockPos at) {
        var state = level.getBlockState(at);
        return state.getBlock() instanceof LanternBlock && state.getLightEmission() > 0 && state.canSurvive(level, at);
    }

    private static void checkSurfaceReturn(ServerLevel level, HollowedWarrenStructure.Shaft shaft, JsonObject result, JsonArray problems) {
        BoundingBox box = shaft.getBoundingBox();
        BlockPos foot = shaft.ladderFoot();
        int ground = box.maxY() - 4;
        result.addProperty("return_ladder_blocks", ground - box.minY() + 1);
        for (int y = box.minY(); y <= ground; y++) {
            BlockPos rung = foot.atY(y);
            BlockPos support = shaft.at(0, y, 3);
            if (!level.getBlockState(rung).is(Blocks.LADDER) || !level.getBlockState(support).isCollisionShapeFullBlock(level, support)) {
                problems.add("broken or unsupported throne return ladder at " + rung.toShortString());
                break;
            }
        }
        boolean doorOpen = false;
        for (int dx = -1; dx <= 1; dx++) {
            BlockPos approach = shaft.at(dx, box.minY(), -4);
            BlockPos door = shaft.at(dx, box.minY(), -3);
            if (!hasClearance(level, approach) || !hasClearance(level, approach.above()))
                problems.add("blocked return approach at " + approach.toShortString());
            doorOpen |= hasClearance(level, door) && hasClearance(level, door.above());
        }
        // The way out stays sealed until the Hollow King falls: nine Hollowed seal blocks.
        int seals = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY() + 2, box.maxZ())) {
            if (level.getBlockState(pos).is(dev.agartha.registry.AgarthaBlocks.HOLLOWED_SEAL.get())) seals++;
        }
        result.addProperty("throne_exit_seals", seals);
        if (seals != 9) problems.add("expected 9 Hollowed seal blocks on the throne's way out, found " + seals);
        if (doorOpen) problems.add("the throne's way out is open");
        int shaftLights = 0;
        for (int y = box.minY() + 3; y < ground; y += 8) {
            BlockPos socket = shaft.at(-3, y, 0);
            if (level.getBlockState(socket).is(Blocks.SHROOMLIGHT)) shaftLights++;
            else problems.add("missing throne return light at " + socket.toShortString());
        }
        result.addProperty("return_shaft_lights", shaftLights);
        int capSeals = 0;
        BlockPos cap = shaft.at(0, ground + 1, 0);
        for (BlockPos pos : BlockPos.betweenClosed(cap.offset(-2, 0, -2), cap.offset(2, 0, 2))) {
            if (hasClearance(level, pos)) problems.add("open gap in the throne shaft cap at " + pos.toShortString());
            if (level.getBlockState(pos).is(AgarthaBlocks.HOLLOWED_SEAL.get())) capSeals++;
        }
        result.addProperty("throne_surface_seals", capSeals);
        if (capSeals != 10) problems.add("expected 10 Hollowed seals on the surface cap, found " + capSeals);
    }

    private static void checkReturn(ServerLevel level, WarrenModulePiece module, JsonArray problems) {
        if (!level.getBlockState(module.at(2, 0, 1)).is(Blocks.IRON_DOOR)
                || !level.getBlockState(module.at(1, 1, 0)).is(Blocks.LEVER)) problems.add("missing throne shortcut gate");
        for (int y = 0; y <= 35; y++) {
            if (!level.getBlockState(module.at(2, y, 4)).is(Blocks.LADDER)) {
                problems.add("broken throne return ladder at level " + y);
                break;
            }
        }
        if (!level.isEmptyBlock(module.at(2, 32, 1))) problems.add("blocked refuge exit from throne return ladder");
    }

    private static void checkCache(ServerLevel level, BlockPos pos, String name, JsonArray problems) {
        if (!isCache(level, pos, name)) problems.add("missing cache " + name);
    }
}
