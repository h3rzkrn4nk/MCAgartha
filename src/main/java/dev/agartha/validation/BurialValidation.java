package dev.agartha.validation;

import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Finds single-template ground structures that generate with terrain inside them: of each
 * template's enclosed cells that hold no block (so the world's own block stays), how many are
 * solid in a generated world.
 */
final class BurialValidation {
    private BurialValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String name : new String[] {"abandoned_vael_outpost", "expedition_camp", "frostspire_monastery",
                "hollow_shrine_ruin", "icebound_pyramid", "jungle_temple", "keeper_sanctum", "ruined_portal",
                "seeker_camp", "sun_temple_canopy", "sun_temple_ember", "vael_dried_fields", "vael_farmstead",
                "vael_farmstead_intact", "vael_fields_intact", "vael_hamlet", "vael_hamlet_intact",
                "vael_outpost_intact", "vael_village", "vael_village_intact", "vael_wayshrine_site", "volcano_ruins",
                "wayfarer_camp", "waymeet", "whispering_cairn", "vael_mill_intact", "vael_mill_ruin"}) {
            var holder = structures.getHolder(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name)).orElse(null);
            if (holder == null) continue;
            Map<String, List<BlockPos>> cache = new HashMap<>();
            Set<Long> seen = new HashSet<>();
            int instances = 0;
            long cells = 0, filled = 0;
            Map<String, Integer> blocks = new HashMap<>();
            ServerLevel where = name.startsWith("expedition") ? level.getServer().overworld() : level;
            for (BlockPos origin : new BlockPos[] {BlockPos.ZERO, new BlockPos(6000, 0, 6000), new BlockPos(-6000, 0, -6000)}) {
                var found = where.getChunkSource().getGenerator()
                        .findNearestMapStructure(where, HolderSet.direct(holder), origin, 30, false);
                if (found == null || !seen.add(found.getFirst().asLong())) continue;
                BlockPos at = found.getFirst();
                var start = where.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS, true)
                        .getStartForStructure(holder.value());
                if (start == null || !start.isValid()) continue;
                if (!(start.getPieces().getFirst() instanceof PoolElementStructurePiece piece)) continue;
                String template = templateOf(where, piece);
                if (template == null) continue;
                List<BlockPos> open = cache.computeIfAbsent(template, t -> open(where, ResourceLocation.parse(t)));
                instances++;
                var box = start.getBoundingBox();
                for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                    for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) where.getChunk(x, z);
                }
                for (BlockPos local : open) {
                    BlockPos pos = piece.getPosition().offset(
                            StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
                    cells++;
                    var state = where.getBlockState(pos);
                    if (state.isSolidRender(level, pos)) {
                        filled++;
                        blocks.merge(state.getBlock().getDescriptionId(), 1, Integer::sum);
                    }
                }
            }
            JsonObject row = new JsonObject();
            row.addProperty("instances", instances);
            row.addProperty("open_cells", cells);
            row.addProperty("filled", filled);
            row.addProperty("blocks", blocks.entrySet().stream()
                    .sorted((a, b) -> b.getValue() - a.getValue()).limit(3).map(Object::toString).toList().toString());
            out.add(name, row);
            Agartha.LOGGER.info("[BurialValidation] {} {}", name, row);
        }
        return out;
    }

    /** The template a jigsaw piece places, read from its saved form. */
    private static String templateOf(ServerLevel level, PoolElementStructurePiece piece) {
        String text = piece.getElement().toString(); // Single[Left[agartha:path]]
        int from = text.indexOf("agartha:");
        if (from < 0) return null;
        int to = from;
        while (to < text.length() && (Character.isLetterOrDigit(text.charAt(to)) || "_:/.-".indexOf(text.charAt(to)) >= 0)) to++;
        return text.substring(from, to);
    }

    /** Cells above the floor layer with no block of their own, walled in on both axes. */
    private static List<BlockPos> open(ServerLevel level, ResourceLocation id) {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "structure/" + id.getPath() + ".nbt");
        try (var in = level.getServer().getResourceManager().open(file)) {
            CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            ListTag palette = tag.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
            Set<BlockPos> placed = new HashSet<>(), solid = new HashSet<>();
            ListTag list = tag.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag block = list.getCompound(i);
                ListTag at = block.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
                BlockPos pos = new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2));
                String name = palette.getCompound(block.getInt("state")).getString("Name");
                if (name.equals("minecraft:structure_void")) continue;
                placed.add(pos);
                if (!name.equals("minecraft:air")) solid.add(pos);
            }
            Map<Long, int[]> alongX = new HashMap<>(), alongZ = new HashMap<>();
            for (BlockPos p : solid) {
                int[] a = alongX.computeIfAbsent(((long) p.getY() << 32) | p.getZ(), k -> new int[] {p.getX(), p.getX()});
                a[0] = Math.min(a[0], p.getX());
                a[1] = Math.max(a[1], p.getX());
                int[] b = alongZ.computeIfAbsent(((long) p.getY() << 32) | p.getX(), k -> new int[] {p.getZ(), p.getZ()});
                b[0] = Math.min(b[0], p.getZ());
                b[1] = Math.max(b[1], p.getZ());
            }
            List<BlockPos> open = new ArrayList<>();
            for (var row : alongX.entrySet()) {
                int y = (int) (row.getKey() >> 32), z = row.getKey().intValue();
                if (y < 1) continue;
                for (int x = row.getValue()[0] + 1; x < row.getValue()[1]; x++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    int[] other = alongZ.get(((long) y << 32) | x);
                    if (!placed.contains(pos) && other != null && z > other[0] && z < other[1]) open.add(pos);
                }
            }
            return open;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
