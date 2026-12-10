package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaCrossing;
import dev.agartha.npc.KeeperCamp;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import javax.annotation.Nullable;

/**
 * Headless check of the phase 5 content (enabled with {@code agartha.validate.structures}): from
 * the hub Maw, finds the nearest Vael Wayshrine site and Abandoned Vael Outpost, generates them and
 * confirms their key blocks (the dormant Wayshrine, the offering bowl, a loot cache) are there; and
 * places Elder Ilsa beside the hub Maw.
 */
final class StructureValidation {
    private static final int SEARCH_CHUNKS = 64;

    private StructureValidation() {}

    static JsonObject run(ServerLevel level) {
        BlockPos hub = AgarthaCrossing.agarthaHubMaw(level);
        JsonObject out = new JsonObject();
        out.addProperty("hub_maw", hub.toShortString());
        BlockPos ilsa = KeeperCamp.placeIfNeeded(level);
        out.addProperty("ilsa_home", ilsa == null ? "none" : ilsa.toShortString());
        out.add("vael_wayshrine_site", check(level, hub, "vael_wayshrine_site", AgarthaMagic.WAYSHRINE.get()));
        out.add("abandoned_vael_outpost", check(level, hub, "abandoned_vael_outpost", null));
        // Phase 6 faction shrine sites: the shrine with its bowl, and the waking ritual's circle set out.
        out.add("hollow_shrine_ruin", check(level, hub, "hollow_shrine_ruin", AgarthaMagic.HOLLOW_ALTAR.get()));
        out.add("wayfarer_camp", check(level, hub, "wayfarer_camp", AgarthaMagic.WAYSTONE.get()));
        out.add("seeker_camp", check(level, hub, "seeker_camp", AgarthaMagic.STAR_LENS.get()));
        out.add("seeker_observatory", floating(level, hub, "seeker_observatory"));
        out.add("jungle_temple", check(level, hub, "jungle_temple", null));
        out.add("jungle_temple_footing", footing(level, "jungle_temple", 8));
        out.add("census", census(level));
        out.add("castle_in_the_sky", castle(level, hub));
        return out;
    }

    /** Castle in the Sky: the sites that would stand within 16,384 blocks of the origin, and the one
     *  nearest the hub generated in full, all its tiles in place and floating clear of the ground. */
    private static JsonObject castle(ServerLevel level, BlockPos hub) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        Holder<Structure> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(
                Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "castle_in_the_sky"))).orElse(null);
        if (holder == null || !(holder.value() instanceof dev.agartha.world.structure.TiledSiteStructure castle)) {
            problems.add("structure not registered");
            return out;
        }
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        JsonArray standing = new JsonArray();
        net.minecraft.world.level.ChunkPos nearest = null;
        int candidates = 0;
        for (var centre : castle.centres(level.getSeed(), -1024, -1024, 1023, 1023)) {
            candidates++;
            var context = new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(),
                    source.randomState(), level.getStructureManager(), level.getSeed(), castle.firstTile(centre), level,
                    castle.biomes()::contains);
            if (castle.findValidGenerationPoint(context).isEmpty()) continue;
            standing.add(centre.getMiddleBlockX() + "," + centre.getMiddleBlockZ());
            if (nearest == null || centre.getMiddleBlockPosition(0).distSqr(hub.atY(0))
                    < nearest.getMiddleBlockPosition(0).distSqr(hub.atY(0))) nearest = centre;
        }
        out.addProperty("candidates_in_32768_square", candidates);
        out.add("standing_in_32768_square", standing);
        if (nearest == null) {
            problems.add("no castle stands within 16,384 blocks of the origin");
            return out;
        }
        var corner = castle.firstTile(nearest);
        int minX = corner.getMinBlockX(), minZ = corner.getMinBlockZ();
        int maxX = minX + castle.sizeX() - 1, maxZ = minZ + castle.sizeZ() - 1;
        for (int x = minX >> 4; x <= maxX >> 4; x++) {
            for (int z = minZ >> 4; z <= maxZ >> 4; z++) level.getChunk(x, z);
        }
        StructureStart first = level.getChunk(corner.x, corner.z).getStartForStructure(castle);
        if (first == null || !first.isValid()) {
            problems.add("no tile start in chunk " + corner.x + "," + corner.z);
            return out;
        }
        int minY = first.getBoundingBox().minY(), maxY = minY + castle.sizeY() - 1;
        out.addProperty("bounds", minX + "," + minY + "," + minZ + " .. " + maxX + "," + maxY + "," + maxZ);
        long blocks = 0;
        int starts = 0, highestGround = 0;
        for (int cx = corner.x; (cx - corner.x) * 16 < castle.sizeX(); cx++) {
            for (int cz = corner.z; (cz - corner.z) * 16 < castle.sizeZ(); cz++) {
                StructureStart start = level.getChunk(cx, cz).getStartForStructure(castle);
                if (start != null && start.isValid()) starts++;
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (!level.getBlockState(pos).isAir()) blocks++;
        }
        for (int x = minX; x <= maxX; x += 8) {
            for (int z = minZ; z <= maxZ; z += 8) {
                int y = minY - 1;
                while (y > 0 && !natural(level, new BlockPos(x, y, z))) y--;
                highestGround = Math.max(highestGround, y);
            }
        }
        out.addProperty("tile_starts", starts);
        out.addProperty("blocks", blocks);
        out.addProperty("highest_ground", highestGround);
        out.addProperty("air_under", minY - 1 - highestGround);
        // The template holds 3,385,785 blocks; far fewer means tiles were left out.
        if (blocks < 3_380_000) problems.add("only " + blocks + " blocks");
        if (maxY > level.getMaxBuildHeight()) problems.add("above the build height");
        if (minY - 1 - highestGround < 8) problems.add("it does not float clear of the ground");
        return out;
    }

    /** How many of each shrine site would generate within 4,096 blocks of the origin (no chunks made). */
    private static JsonObject census(ServerLevel level) {
        JsonObject out = new JsonObject();
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var sets = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        for (String name : new String[] {"vael_wayshrine_site", "hollow_shrine_ruin", "wayfarer_camp", "seeker_camp",
                "seeker_observatory", "jungle_temple"}) {
            var set = sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,
                    ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name)));
            Structure structure = set.structures().getFirst().structure().value();
            var placement = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
            int cells = 256 / placement.spacing(), found = 0;
            for (int i = -cells - 1; i <= cells; i++) {
                for (int j = -cells - 1; j <= cells; j++) {
                    var chunk = placement.getPotentialStructureChunk(level.getSeed(), i * placement.spacing(), j * placement.spacing());
                    if (Math.abs(chunk.x) >= 256 || Math.abs(chunk.z) >= 256
                            || !placement.isStructureChunk(source.getGeneratorState(), chunk.x, chunk.z)) continue;
                    var context = new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(),
                            source.randomState(), level.getStructureManager(), level.getSeed(), chunk, level,
                            structure.biomes()::contains);
                    if (structure.findValidGenerationPoint(context).isPresent()) found++;
                }
            }
            out.addProperty(name, found);
        }
        return out;
    }

    /** Generates up to {@code count} sites of a grounded structure and looks for air under their bottom
     *  layer. */
    private static JsonObject footing(ServerLevel level, String name, int count) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray(), sites = new JsonArray();
        out.add("problems", problems);
        out.add("sites", sites);
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getOrThrow(ResourceKey.create(
                Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name)));
        Structure structure = set.structures().getFirst().structure().value();
        var placement = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        int cells = 256 / placement.spacing(), found = 0;
        for (int i = -cells - 1; i <= cells && found < count; i++) {
            for (int j = -cells - 1; j <= cells && found < count; j++) {
                var chunk = placement.getPotentialStructureChunk(level.getSeed(), i * placement.spacing(), j * placement.spacing());
                var context = new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(),
                        source.randomState(), level.getStructureManager(), level.getSeed(), chunk, level,
                        structure.biomes()::contains);
                if (structure.findValidGenerationPoint(context).isEmpty()) continue;
                for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) level.getChunk(chunk.x + dx, chunk.z + dz);
                StructureStart start = level.getChunk(chunk.x, chunk.z).getStartForStructure(structure);
                if (start == null || !start.isValid()) continue;
                found++;
                BoundingBox box = start.getPieces().getFirst().getBoundingBox();
                int gaps = 0;
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        if (level.getBlockState(new BlockPos(x, box.minY() - 1, z)).canBeReplaced()) gaps++;
                    }
                }
                // The ring just outside the walls: its ground should be within a block of the base.
                int worst = 0, steep = 0;
                for (int x = box.minX() - 1; x <= box.maxX() + 1; x++) {
                    for (int z = box.minZ() - 1; z <= box.maxZ() + 1; z++) {
                        if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()) continue;
                        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                        while (y > box.minY() - 30) {
                            var state = level.getBlockState(new BlockPos(x, y, z));
                            if (!state.isAir() && !state.canBeReplaced() && !state.is(net.minecraft.tags.BlockTags.LEAVES)
                                    && !state.is(net.minecraft.tags.BlockTags.LOGS) && state.getFluidState().isEmpty()) break;
                            y--;
                        }
                        int diff = Math.abs(y - box.minY());
                        worst = Math.max(worst, diff);
                        if (diff > 1) {
                            steep++;
                            var at = new BlockPos(x, y + 1, z);
                            problems.add("edge " + x + "," + z + ": ground " + y + " vs base " + box.minY() + ", above it "
                                    + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock())
                                    + ", ground " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(at.below()).getBlock()));
                        }
                    }
                }
                sites.add(box.minX() + "," + box.minY() + "," + box.minZ() + " gaps=" + gaps + " edge_worst=" + worst + " edge_steep=" + steep);
                if (gaps > 0) problems.add(gaps + " columns float at " + box.minX() + "," + box.minZ());
                if (steep > 0) problems.add(steep + " edge columns more than 1 block off the base at " + box.minX() + "," + box.minZ()
                        + " (worst " + worst + ")");
            }
        }
        if (found == 0) problems.add("no site to check");
        return out;
    }

    private static JsonObject check(ServerLevel level, BlockPos hub, String name,
            @Nullable net.minecraft.world.level.block.Block shrineBlock) {
        boolean shrine = shrineBlock != null;
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name));
        Holder<Structure> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key).orElse(null);
        if (holder == null) {
            problems.add("structure not registered");
            out.add("problems", problems);
            return out;
        }
        var found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(holder), hub, SEARCH_CHUNKS, false);
        if (found == null) {
            problems.add("none within " + SEARCH_CHUNKS + " chunks of the hub Maw");
            out.add("problems", problems);
            return out;
        }
        BlockPos at = found.getFirst();
        out.addProperty("nearest", at.toShortString());
        out.addProperty("distance", (int) Math.sqrt(at.distSqr(new BlockPos(hub.getX(), at.getY(), hub.getZ()))));
        // Generate the neighbourhood so the start, its pieces and their neighbours' decoration exist.
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.getChunk(cx + dx, cz + dz);
        StructureStart start = level.getChunk(cx, cz).getStartForStructure(holder.value());
        if (start == null || !start.isValid()) {
            problems.add("no structure start in chunk " + cx + "," + cz);
            out.add("problems", problems);
            return out;
        }
        BoundingBox box = start.getBoundingBox();
        out.addProperty("bounds", box.minX() + "," + box.minY() + "," + box.minZ() + " .. " + box.maxX() + "," + box.maxY() + "," + box.maxZ());
        int wayshrines = 0, bowls = 0, lootCaches = 0, fires = 0, signs = 0;
        @Nullable BlockPos shrineAt = null;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(pos);
            if (shrine && state.is(shrineBlock)) { wayshrines++; shrineAt = pos.immutable(); }
            if (state.is(AgarthaMagic.OFFERING_BOWL.get())) bowls++;
            if (state.is(net.minecraft.world.level.block.Blocks.FIRE)) fires++;
            if (state.is(net.minecraft.tags.BlockTags.ALL_SIGNS)) signs++;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof RandomizableContainer container && container.getLootTable() != null) lootCaches++;
        }
        out.addProperty("wayshrines", wayshrines);
        out.addProperty("offering_bowls", bowls);
        out.addProperty("loot_caches", lootCaches);
        out.addProperty("signs", signs);
        // Loose fire would spread to the site's leaves and the woods around it.
        if (fires > 0) problems.add(fires + " fire blocks");
        if (shrine) {
            if (wayshrines != 1) problems.add("expected 1 shrine, found " + wayshrines);
            // The hand-built Wayfarer camp deliberately leaves players to bring their own bowl.
            boolean needsBowl = shrineBlock != AgarthaMagic.WAYSTONE.get();
            if (needsBowl && bowls != 1) problems.add("expected 1 offering bowl, found " + bowls);
            if (needsBowl && shrineAt != null && !level.getBlockState(shrineAt.above()).is(AgarthaMagic.OFFERING_BOWL.get())) {
                problems.add("offering bowl is not on the shrine");
            }
            if (shrineAt != null) {
                var circle = dev.agartha.vril.OfferingBowlBlockEntity.circle(level, shrineAt.above());
                out.addProperty("circle", circle.toString());
                if (shrineBlock == AgarthaMagic.HOLLOW_ALTAR.get() && (circle.unlitCandles() < 2 || circle.roots() < 2
                        || circle.candles() > 0)) problems.add("the Feeding's circle is not set out");
                if (shrineBlock == AgarthaMagic.WAYSTONE.get() && circle.lanterns() < 4) {
                    problems.add("the Waymarking's lanterns are not set out");
                }
                if (shrineBlock == AgarthaMagic.STAR_LENS.get() && (circle.unlitCandles() < 4 || circle.crystals() < 1)) {
                    problems.add("the Alignment's circle is not set out");
                }
                if (shrineBlock == AgarthaMagic.STAR_LENS.get() && !level.canSeeSky(shrineAt.above(2))) {
                    problems.add("the Star Lens can't see the sky");
                }
            }
        }
        // Where the ground around the site lies, as layers above the template's bottom layer.
        StringBuilder ground = new StringBuilder();
        int mx = (box.minX() + box.maxX()) / 2, mz = (box.minZ() + box.maxZ()) / 2;
        BoundingBox piece = start.getPieces().getFirst().getBoundingBox();
        for (int[] o : new int[][] {{piece.minX() - 2, mz}, {piece.maxX() + 2, mz}, {mx, piece.minZ() - 2}, {mx, piece.maxZ() + 2}}) {
            level.getChunk(o[0] >> 4, o[1] >> 4);
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, o[0], o[1]) - 1;
            while (y > piece.minY() - 8 && !natural(level, new BlockPos(o[0], y, o[1]))) y--;
            ground.append(y - piece.minY()).append(' ');
        }
        out.addProperty("ground_around", ground.toString().trim());
        if (shrine) {
            int maxEdge = 0;
            for (int x = piece.minX() - 1; x <= piece.maxX() + 1; x++) {
                for (int z = piece.minZ() - 1; z <= piece.maxZ() + 1; z++) {
                    if (x != piece.minX() - 1 && x != piece.maxX() + 1
                            && z != piece.minZ() - 1 && z != piece.maxZ() + 1) continue;
                    int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                    while (y > level.getMinBuildHeight() && !natural(level, new BlockPos(x, y, z))) y--;
                    maxEdge = Math.max(maxEdge, Math.abs(y - piece.minY()));
                }
            }
            out.addProperty("max_edge_height_difference", maxEdge);
            if (maxEdge > 2) problems.add("shrine edge exceeds two blocks: " + maxEdge);
        }
        if (shrineAt != null) {
            JsonArray above = new JsonArray();
            for (int dy = 2; dy <= 24; dy++) {
                var st = level.getBlockState(shrineAt.above(dy));
                if (!st.isAir()) above.add("+" + dy + " " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()));
            }
            out.add("above_shrine", above);
            if (!above.isEmpty() && shrineBlock != AgarthaMagic.STAR_LENS.get()) problems.add("something is on top of the shrine");
        }
        if (lootCaches < 1) problems.add("no loot cache");
        out.add("problems", problems);
        return out;
    }

    /** A structure in the sky: it generates whole, within the build height, with air under it. */
    private static JsonObject floating(ServerLevel level, BlockPos hub, String name) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        Holder<Structure> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(
                Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name))).orElse(null);
        var found = holder == null ? null : level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(holder), hub, 256, false);
        if (found == null) {
            problems.add("none within 256 chunks of the hub Maw");
            return out;
        }
        int cx = found.getFirst().getX() >> 4, cz = found.getFirst().getZ() >> 4;
        StructureStart start = level.getChunk(cx, cz).getStartForStructure(holder.value());
        if (start == null || !start.isValid()) {
            problems.add("no structure start in chunk " + cx + "," + cz);
            return out;
        }
        BoundingBox box = start.getPieces().getFirst().getBoundingBox();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) level.getChunk(x, z);
        }
        out.addProperty("bounds", box.minX() + "," + box.minY() + "," + box.minZ() + " .. " + box.maxX() + "," + box.maxY() + "," + box.maxZ());
        int blocks = 0, highestGround = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).isAir()) blocks++;
        }
        // The ground under it: the first natural stone or soil below the structure's lowest layer.
        for (int x = box.minX(); x <= box.maxX(); x += 4) {
            for (int z = box.minZ(); z <= box.maxZ(); z += 4) {
                int y = box.minY() - 1;
                while (y > 0 && !natural(level, new BlockPos(x, y, z))) y--;
                highestGround = Math.max(highestGround, y);
            }
        }
        out.addProperty("blocks", blocks);
        out.addProperty("highest_ground", highestGround);
        out.addProperty("air_under", box.minY() - 1 - highestGround);
        // The template holds 71,000 blocks; far fewer means chunks were left out.
        if (blocks < 70_000) problems.add("only " + blocks + " blocks");
        if (box.maxY() > level.getMaxBuildHeight()) problems.add("above the build height");
        if (box.minY() - 1 - highestGround < 4) problems.add("it does not float clear of the ground");
        return out;
    }

    /** Ground, as opposed to the trees and plants standing on it. */
    private static boolean natural(ServerLevel level, BlockPos pos) {
        var st = level.getBlockState(pos);
        return st.isSolidRender(level, pos) && !st.is(net.minecraft.tags.BlockTags.LOGS) && !st.is(net.minecraft.tags.BlockTags.LEAVES);
    }
}
