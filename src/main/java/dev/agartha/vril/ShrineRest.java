package dev.agartha.vril;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * The rest actions of the three new shrines (Shrines.md): Communion at a fed Hollow Altar,
 * Respite at a marked Waystone, Study at an aligned Star Lens. Each refills Vril and gives the
 * shared +1 attunement a day (the meditation code does both); none removes corruption. The
 * Wayshrine's Meditate stays in {@link VrilEvents}.
 */
public final class ShrineRest {
    /** How long Study's finds stay marked (the Mark spell's waypoints), and how many at most. */
    private static final int STUDY_MARK_TICKS = 12000, STUDY_MARKS = 12;

    private ShrineRest() {
    }

    static void complete(ServerPlayer player, ServerLevel level, BlockPos shrine, ShrineType type, VrilData data) {
        switch (type) {
            case HOLLOW_ALTAR -> {
                data.setHollowCalmUntil(level.getGameTime() + VrilBalance.HOLLOW_CALM_TICKS);
                player.sendSystemMessage(Component.translatable("shrine.agartha.hollow_altar.rest_done"));
            }
            case WAYSTONE -> player.sendSystemMessage(Component.translatable("shrine.agartha.waystone.rest_done"));
            case STAR_LENS -> study(player, level, shrine, data);
            default -> { }
        }
    }

    /** Respite's second button: sets the player's respawn point beside the Waystone. */
    public static void restHere(ServerPlayer player, BlockPos waystone) {
        ServerLevel level = player.level();
        BlockPos spot = waystone;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos p = waystone.relative(d);
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                spot = p;
                break;
            }
        }
        player.setRespawnPosition(new ServerPlayer.RespawnConfig(
                net.minecraft.world.level.storage.LevelData.RespawnData.of(level.dimension(), spot, player.getYRot(), 0F),
                true), false);
        player.sendSystemMessage(Component.translatable("shrine.agartha.waystone.rest_here_done"));
    }

    /** Study: every lit shrine and every structure within {@link VrilBalance#STUDY_RADIUS} blocks
     *  (of the ground already generated) is marked for the player and named in chat. */
    static void study(ServerPlayer player, ServerLevel level, BlockPos lens, VrilData data) {
        List<BlockPos> shrines = new ArrayList<>();
        PoiManager poi = level.getPoiManager();
        int r = VrilBalance.STUDY_RADIUS;
        poi.findAll(h -> h.is(dev.agartha.registry.AgarthaMagic.KINDLED_WAYSHRINE_POI.getKey())
                        || h.is(dev.agartha.registry.AgarthaMagic.MARKED_WAYSTONE_POI.getKey())
                        || h.is(dev.agartha.registry.AgarthaMagic.FED_ALTAR_POI.getKey()),
                p -> !p.equals(lens), lens, r, PoiManager.Occupancy.ANY).forEach(shrines::add);
        Map<String, BlockPos> structures = new java.util.TreeMap<>();
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        int chunks = SectionPos.blockToSectionCoord(r);
        ChunkPos centre = ChunkPos.containing(lens);
        for (int dx = -chunks; dx <= chunks; dx++) {
            for (int dz = -chunks; dz <= chunks; dz++) {
                ChunkAccess chunk = level.getChunkSource().getChunk(centre.x() + dx, centre.z() + dz,
                        ChunkStatus.STRUCTURE_STARTS, false);
                if (chunk == null) continue;
                for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
                    if (!e.getValue().isValid()) continue;
                    BlockPos at = e.getValue().getBoundingBox().getCenter();
                    if (at.distSqr(lens) > (double) r * r) continue;
                    var key = registry.getKey(e.getKey());
                    if (key == null) continue;
                    structures.merge(key.getPath() + "@" + at.getX() + "," + at.getZ(), at, (a, b) -> a);
                }
            }
        }
        long until = level.getGameTime() + STUDY_MARK_TICKS;
        int marks = 0;
        for (BlockPos p : shrines) {
            if (marks++ >= STUDY_MARKS) break;
            data.addWaypoint(p.asLong(), until, STUDY_MARKS);
        }
        for (BlockPos p : structures.values()) {
            if (marks++ >= STUDY_MARKS) break;
            data.addWaypoint(p.asLong(), until, STUDY_MARKS);
        }
        player.sendSystemMessage(Component.translatable("shrine.agartha.star_lens.rest_done",
                shrines.size(), structures.size()));
        structures.keySet().stream().limit(8).forEach(name -> {
            String[] parts = name.split("@");
            player.sendSystemMessage(Component.literal(" • " + parts[0].replace('_', ' ') + "  (" + parts[1] + ")")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        });
    }
}
