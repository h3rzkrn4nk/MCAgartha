package dev.agartha.validation;

import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;

/** Spec "paradise": how far a player must travel for each ruin the Paradise Lost advancement
 *  asks for. Searches from the origin and from four points 8,000 blocks out. */
final class ParadiseValidation {
    static final String[] REQUIRED = {"abandoned_vael_outpost", "vael_farmstead", "vael_hamlet", "vael_village",
            "vael_dried_fields", "vael_mill_ruin",
            "vael_farmstead_intact", "vael_hamlet_intact", "vael_village_intact", "vael_fields_intact", "vael_mill_intact", "vael_outpost_intact"};
    private static final BlockPos[] FROM = {BlockPos.ZERO, new BlockPos(8000, 0, 0), new BlockPos(-8000, 0, 0),
            new BlockPos(0, 0, 8000), new BlockPos(0, 0, -8000)};

    private ParadiseValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String id : REQUIRED) {
            var holder = structures.getHolder(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, id)));
            if (holder.isEmpty()) {
                out.addProperty(id, "not registered");
                continue;
            }
            StringBuilder row = new StringBuilder();
            for (BlockPos from : FROM) {
                var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder.get()), from, 100, false);
                row.append(found == null ? "none" : String.valueOf((int) Math.sqrt(found.getFirst().atY(0).distSqr(from)))).append(' ');
            }
            out.addProperty(id, row.toString().trim());
        }
        return out;
    }
}
