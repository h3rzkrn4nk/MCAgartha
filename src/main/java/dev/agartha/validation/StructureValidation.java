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
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jspecify.annotations.Nullable;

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
        out.add("census", census(level));
        return out;
    }

    /** How many of each shrine site would generate within 4,096 blocks of the origin (no chunks made). */
    private static JsonObject census(ServerLevel level) {
        JsonObject out = new JsonObject();
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var sets = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        for (String name : new String[] {"vael_wayshrine_site", "hollow_shrine_ruin", "wayfarer_camp", "seeker_camp"}) {
            var set = sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,
                    Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name))).value();
            Structure structure = set.structures().getFirst().structure().value();
            var placement = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
            int cells = 256 / placement.spacing(), found = 0;
            for (int i = -cells - 1; i <= cells; i++) {
                for (int j = -cells - 1; j <= cells; j++) {
                    var chunk = placement.getPotentialStructureChunk(level.getSeed(), i * placement.spacing(), j * placement.spacing());
                    if (Math.abs(chunk.x()) >= 256 || Math.abs(chunk.z()) >= 256
                            || !placement.isStructureChunk(source.getGeneratorState(), chunk.x(), chunk.z())) continue;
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

    private static JsonObject check(ServerLevel level, BlockPos hub, String name,
            net.minecraft.world.level.block.@Nullable Block shrineBlock) {
        boolean shrine = shrineBlock != null;
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name));
        Holder<Structure> holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(key).orElse(null);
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
        int wayshrines = 0, bowls = 0, lootCaches = 0;
        @Nullable BlockPos shrineAt = null;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(pos);
            if (shrine && state.is(shrineBlock)) { wayshrines++; shrineAt = pos.immutable(); }
            if (state.is(AgarthaMagic.OFFERING_BOWL.get())) bowls++;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof RandomizableContainer container && container.getLootTable() != null) lootCaches++;
        }
        out.addProperty("wayshrines", wayshrines);
        out.addProperty("offering_bowls", bowls);
        out.addProperty("loot_caches", lootCaches);
        if (shrine) {
            if (wayshrines != 1) problems.add("expected 1 shrine, found " + wayshrines);
            if (bowls != 1) problems.add("expected 1 offering bowl, found " + bowls);
            if (shrineAt != null && !level.getBlockState(shrineAt.above()).is(AgarthaMagic.OFFERING_BOWL.get())) {
                problems.add("offering bowl is not on the shrine");
            }
            if (shrineAt != null) {
                var circle = dev.agartha.vril.OfferingBowlBlockEntity.circle(level, shrineAt.above());
                out.addProperty("circle", circle.toString());
                if (shrineBlock == AgarthaMagic.HOLLOW_ALTAR.get() && (circle.unlitCandles() < 4 || circle.roots() < 2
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

    /** Ground, as opposed to the trees and plants standing on it. */
    private static boolean natural(ServerLevel level, BlockPos pos) {
        var st = level.getBlockState(pos);
        return st.isSolidRender() && !st.is(net.minecraft.tags.BlockTags.LOGS) && !st.is(net.minecraft.tags.BlockTags.LEAVES);
    }
}
