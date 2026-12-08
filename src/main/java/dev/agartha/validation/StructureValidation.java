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
        if (lootCaches < 1) problems.add("no loot cache");
        out.add("problems", problems);
        return out;
    }
}
