package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.world.structure.MegastructureFatigue;
import dev.agartha.world.structure.MegastructureTreasure;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.PistonEvent;

/** The megastructures' Mining Fatigue ({@code mining_fatigue}): there by what is sealed, gone from the rest of each
 *  site; and the precious blocks a site is built of can't be mined, blown up or pushed away, though a player's can. */
final class FatigueValidation {
    /** One site: places with the effect and without it, in the site's own coordinates, and whether to try its treasure. */
    private record Site(String name, List<BlockPos> sealed, List<BlockPos> free, boolean treasure) {}

    private static final List<Site> SITES = List.of(
            new Site("castle_in_the_sky", List.of(new BlockPos(125, 210, 299), new BlockPos(120, 238, 307)),
                    List.of(new BlockPos(127, 241, 346), new BlockPos(135, 210, 165), new BlockPos(125, 310, 237), new BlockPos(265, 117, 191)), true),
            new Site("heart_of_the_sun", List.of(new BlockPos(95, 4, 95), new BlockPos(95, 4, 40), new BlockPos(95, 4, 160)),
                    List.of(new BlockPos(10, 4, 95), new BlockPos(95, 4, 186)), false),
            new Site("icebound_pyramid", List.of(new BlockPos(24, 1, 39), new BlockPos(24, 1, 32)),
                    List.of(new BlockPos(24, 1, 10), new BlockPos(5, 1, 22), new BlockPos(43, 1, 22)), false),
            new Site("frostspire_monastery", List.of(), List.of(new BlockPos(10, 5, 10), new BlockPos(10, 28, 10)), true),
            new Site("sun_temple_canopy", List.of(new BlockPos(39, 6, 20), new BlockPos(39, 6, 50)), List.of(), false),
            new Site("keeper_library_canopy", List.of(new BlockPos(20, 9, 24)), List.of(), false),
            new Site("sunken_sanctuary", List.of(new BlockPos(15, 8, 15)), List.of(), false),
            new Site("seeker_observatory", List.of(new BlockPos(41, 60, 41)), List.of(), false));

    private FatigueValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        BlockPos hub = dev.agartha.crossing.AgarthaCrossing.agarthaHubMaw(level);
        for (Site site : SITES) {
            Agartha.LOGGER.info("[SeedValidator] mining fatigue in {}", site.name());
            JsonObject result = new JsonObject();
            JsonArray problems = new JsonArray();
            result.add("problems", problems);
            out.add(site.name(), result);
            StructureStart start = find(level, hub, site.name());
            if (start == null) { problems.add("none found"); continue; }
            StructurePiece piece = start.getPieces().getFirst();
            result.addProperty("at", MegastructureFatigue.world(piece, BlockPos.ZERO).toShortString());
            for (BlockPos at : site.sealed()) check(level, piece, at, true, problems);
            for (BlockPos at : site.free()) check(level, piece, at, false, problems);
            if (site.treasure()) treasure(level, piece, result, problems);
        }
        return out;
    }

    private static StructureStart find(ServerLevel level, BlockPos hub, String name) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(Registries.STRUCTURE,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name))).orElse(null);
        var found = holder == null ? null : level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), hub, 256, false);
        if (found == null) return null;
        StructureStart start = level.getChunk(found.getFirst().getX() >> 4, found.getFirst().getZ() >> 4).getStartForStructure(holder.value());
        return start == null || !start.isValid() ? null : start;
    }

    private static void check(ServerLevel level, StructurePiece piece, BlockPos local, boolean expected, JsonArray problems) {
        BlockPos at = MegastructureFatigue.world(piece, local);
        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
        MegastructureFatigue.check(level, at, expected, local.toShortString(), problems);
    }

    /** Tries to take the site's precious blocks out of its middle. */
    private static void treasure(ServerLevel level, StructurePiece piece, JsonObject out, JsonArray problems) {
        BlockPos corner = MegastructureFatigue.world(piece, BlockPos.ZERO);
        BoundingBox area = out.get("at") != null && piece.getBoundingBox().getYSpan() > 200
                ? new BoundingBox(corner.getX() + 80, corner.getY(), corner.getZ() + 200, corner.getX() + 175, corner.getY() + 325, corner.getZ() + 295)
                : piece.getBoundingBox();
        for (int x = (area.minX() >> 4) - 1; x <= (area.maxX() >> 4) + 1; x++)
            for (int z = (area.minZ() >> 4) - 1; z <= (area.maxZ() >> 4) + 1; z++) level.getChunk(x, z);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "TreasureCheck"));
        player.setGameMode(GameType.SURVIVAL);
        int precious = 0, builtIn = 0, mined = 0, pushes = 0;
        BlockPos open = null;
        for (BlockPos pos : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
            if (!level.getBlockState(pos).is(MegastructureTreasure.TREASURE)) continue;
            precious++;
            if (!MegastructureTreasure.builtIn(level, pos)) continue;
            builtIn++;
            if (builtIn <= 50 && player.gameMode.destroyBlock(pos.immutable())) mined++;
            for (Direction way : Direction.values()) {
                if (pushes >= 5 && open != null || !level.getBlockState(pos.relative(way)).isAir()) continue;
                if (open == null && level.getBlockState(pos).is(Blocks.GOLD_BLOCK)) open = pos.immutable();
                if (pushes >= 5) continue;
                var push = new PistonEvent.Pre(level, pos.relative(way), way.getOpposite(), PistonEvent.PistonMoveType.EXTEND);
                if (push.getStructureHelper().resolve() && NeoForge.EVENT_BUS.post(push).isCanceled()) pushes++;
            }
        }
        out.addProperty("precious_blocks", precious);
        out.addProperty("built_in", builtIn);
        out.addProperty("piston_pushes_refused", pushes);
        if (builtIn == 0 || builtIn < precious) problems.add("treasure: only " + builtIn + " of " + precious + " precious blocks count as built in");
        if (mined > 0) problems.add("treasure: " + mined + " blocks could be mined");
        if (open == null) { problems.add("treasure: no gold block in the open to try"); return; }
        if (pushes == 0) problems.add("treasure: pistons can push it");
        // A player's gold beside it comes away, by hand and by TNT, and the site's stays.
        for (Direction way : Direction.values()) {
            BlockPos own = open.relative(way);
            if (!level.getBlockState(own).isAir()) continue;
            level.setBlock(own, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
            if (MegastructureTreasure.builtIn(level, own) || !player.gameMode.destroyBlock(own)) problems.add("treasure: a player's own gold can't be mined");
            level.setBlock(own, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
            level.explode(null, own.getX() + .5, own.getY() + .5, own.getZ() + .5, 6F, Level.ExplosionInteraction.TNT);
            if (level.getBlockState(own).is(Blocks.GOLD_BLOCK)) problems.add("treasure: the explosion was too weak to tell");
            if (!level.getBlockState(open).is(Blocks.GOLD_BLOCK)) problems.add("treasure: an explosion took the site's gold");
            return;
        }
    }
}
