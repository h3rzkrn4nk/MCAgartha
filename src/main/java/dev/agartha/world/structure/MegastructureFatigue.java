package dev.agartha.world.structure;

import com.google.gson.JsonArray;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.boss.WorldBosses;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Mining Fatigue III in the megastructures, so nobody digs around a sealed door. It also slows attacks by 30%, so it
 * lies only where digging would get round something: around the parts listed in {@link #SEALED}, and all through the
 * sites that are not listed, which are sealed rooms nearly wall to wall. What the free parts are built of is kept by
 * {@link MegastructureTreasure}. Atlantis has its own, milder rule ({@link AtlantisCity}).
 *
 * <p>It is lifted from whoever fights a boss there, so that their blows land at full speed. For as long as the fight
 * lasts they can't break the blocks around them at all ({@link WorldBosses}), which keeps the sealed parts shut.
 */
public final class MegastructureFatigue {
    static final TagKey<Structure> MEGASTRUCTURES =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "megastructures"));
    private static final int CHECK_EVERY = 20;
    private static final int AMPLIFIER = 2;
    /** How far around a sealed part the effect reaches: farther than a player standing outside it can dig. */
    static final int MARGIN = 6;

    /** The sealed parts of the sites that have free ones, in the site's (or its template's) own coordinates. */
    static final Map<String, List<BoundingBox>> SEALED = Map.of(
            // The Sky Archive with its ramp and both doors (generate_sky_archive.py). The markers can't be broken.
            "castle_in_the_sky", List.of(new BoundingBox(112, 209, 286, 138, 243, 321)),
            // The inner ring, and the brazier rose before its south gate (generate_sun_sites.py).
            "heart_of_the_sun", List.of(new BoundingBox(33, 0, 33, 158, 95, 170)),
            // The tomb with its levers and their signs (generate_icebound_pyramid.py).
            "icebound_pyramid", List.of(new BoundingBox(16, 0, 35, 32, 6, 46)),
            // Nothing is sealed there.
            "frostspire_monastery", List.of());

    private MegastructureFatigue() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_EVERY != 0) return;
        var current = player.getEffect(MobEffects.DIG_SLOWDOWN);
        // Retire the infinite ambient effect saved by the old Sunken Sanctuary rule.
        if (current != null && current.isInfiniteDuration() && current.isAmbient() && current.getAmplifier() == AMPLIFIER) {
            player.removeEffect(MobEffects.DIG_SLOWDOWN);
            current = null;
        }
        if (player.isCreative() || player.isSpectator()
                || current != null && current.getAmplifier() >= AMPLIFIER && current.getDuration() > CHECK_EVERY) return;
        if (sealedAt(player) && WorldBosses.fightFor(player) == null)
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, CHECK_EVERY + 5, AMPLIFIER, true, false, true));
    }

    /** Whether the player is in a megastructure's sealed part, or close by. */
    public static boolean sealedAt(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (StructureStart start : level.structureManager().startsForStructure(player.chunkPosition(),
                structure -> registry.wrapAsHolder(structure).is(MEGASTRUCTURES))) {
            var key = registry.getKey(start.getStructure());
            if (sealed(start, key == null ? "" : key.getPath(), pos)) return true;
        }
        return false;
    }

    private static boolean sealed(StructureStart start, String site, BlockPos pos) {
        if (start.getStructure().type() == AgarthaStructures.HOLLOWED_WARREN.get()) {
            // The throne hall, and the ladder shaft that leads straight down to it once the Hollow King has fallen.
            return start.getPieces().stream().anyMatch(piece -> (piece instanceof WarrenModulePiece room && room.module().equals("throne")
                    || piece instanceof HollowedWarrenStructure.Shaft shaft && shaft.throneReturn())
                    && piece.getBoundingBox().inflatedBy(MARGIN).isInside(pos));
        }
        List<BoundingBox> parts = SEALED.get(site);
        if (parts == null) return start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().isInside(pos));
        return !parts.isEmpty() && parts.stream().anyMatch(part -> world(start.getPieces().getFirst(), part).inflatedBy(MARGIN).isInside(pos));
    }

    /** A part of a site, in the world. */
    private static BoundingBox world(StructurePiece piece, BoundingBox part) {
        return BoundingBox.fromCorners(world(piece, new BlockPos(part.minX(), part.minY(), part.minZ())),
                world(piece, new BlockPos(part.maxX(), part.maxY(), part.maxZ())));
    }

    /** A place in a site, in the world: from a tiled site's corner, or from a template's as it was turned. */
    public static BlockPos world(StructurePiece piece, BlockPos local) {
        if (piece instanceof TileTemplatePiece tile && tile.siteOrigin() != null) return tile.siteOrigin().offset(local);
        if (piece instanceof PoolElementStructurePiece pool)
            return pool.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE, pool.getRotation(), BlockPos.ZERO));
        BoundingBox box = piece.getBoundingBox();
        return new BlockPos(box.minX(), box.minY(), box.minZ()).offset(local);
    }

    /** For validation, during a fight: a survival player who stands here has no effect, and can't break the floor. */
    public static boolean freeToFight(ServerLevel level, BlockPos pos) {
        JsonArray problems = new JsonArray();
        check(level, pos, false, "the fight", problems);
        BlockPos floor = pos;
        while (level.getBlockState(floor).getDestroySpeed(level, floor) <= 0 && floor.getY() > pos.getY() - 5) floor = floor.below();
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FatigueCheck"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        return problems.isEmpty() && level.getBlockState(floor).getDestroySpeed(level, floor) > 0 && !player.gameMode.destroyBlock(floor);
    }

    /** For validation: a survival player who stands here has the effect, or has not. */
    public static void check(ServerLevel level, BlockPos pos, boolean expected, String where, JsonArray problems) {
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FatigueCheck"));
        player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        onPlayerTick(new PlayerTickEvent.Post(player));
        if (player.hasEffect(MobEffects.DIG_SLOWDOWN) != expected)
            problems.add("mining fatigue: " + where + (expected ? " has none" : " still has it"));
    }
}
