package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.npc.DialogueCondition;
import dev.agartha.npc.NpcProfile;
import dev.agartha.npc.NpcRegistries;
import dev.agartha.npc.NpcResidents;
import dev.agartha.npc.NpcSpawner;
import dev.agartha.npc.VaelNpc;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.Faction;
import dev.agartha.vril.Spells;
import dev.agartha.vril.Standing;
import dev.agartha.world.LargerCreatures;
import net.minecraft.world.entity.EntityType;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Checks the NPC data (skins, dialogues, trade tables, homes), places the residents of one of each
 * inhabited structure and barters with each profile at every standing. Disposable worlds only.
 */
final class NpcValidation {
    private NpcValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject report = new JsonObject();
        JsonArray problems = new JsonArray();
        report.add("data", data(level, problems));
        report.add("homes", homes(level, problems));
        report.add("trading", trading(level, problems));
        report.add("harm", harm(level, problems));
        report.add("sizes", sizes(level, problems));
        report.add("problems", problems);
        Agartha.LOGGER.info("[NpcValidation] problems: {}", problems);
        return report;
    }

    private static JsonObject data(ServerLevel level, JsonArray problems) {
        JsonObject out = new JsonObject();
        var profiles = level.registryAccess().lookupOrThrow(NpcRegistries.PROFILE);
        profiles.keySet().forEach(id -> {
            NpcProfile p = profiles.getValue(id);
            if (NpcRegistries.dialogue(level, p.dialogue()).isEmpty()) problems.add(id + ": no dialogue " + p.dialogue());
            p.trades().ifPresent(t -> {
                if (NpcRegistries.trades(level, t).isEmpty()) problems.add(id + ": no trades " + t);
            });
            List<Identifier> skins = new ArrayList<>(p.textures());
            skins.add(p.texture());
            for (Identifier skin : skins) {
                if (NpcValidation.class.getResource("/assets/" + skin.getNamespace() + "/" + skin.getPath()) == null) {
                    problems.add(id + ": no skin " + skin);
                }
            }
        });
        out.addProperty("profiles", profiles.size());
        return out;
    }

    private static JsonObject homes(ServerLevel agartha, JsonArray problems) {
        JsonObject out = new JsonObject();
        var homes = agartha.registryAccess().lookupOrThrow(NpcRegistries.RESIDENTS);
        var structures = agartha.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        homes.stream().forEach((NpcResidents residents) -> {
            String name = residents.structure().getPath();
            var holder = structures.get(residents.structure()).orElse(null);
            if (holder == null) {
                problems.add(name + ": unknown structure");
                return;
            }
            ServerLevel level = name.startsWith("expedition") ? agartha.getServer().overworld() : agartha;
            var found = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, 40, false);
            if (found == null) {
                out.addProperty(name, "none found");
                return;
            }
            BlockPos at = found.getFirst();
            var start = level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS, true)
                    .getStartForStructure(holder.value());
            if (start == null || !start.isValid()) {
                out.addProperty(name, "no start");
                return;
            }
            var box = start.getBoundingBox();
            var centre = box.getCenter();
            for (int x = Math.max(box.minX(), centre.getX() - 80) >> 4; x <= Math.min(box.maxX(), centre.getX() + 80) >> 4; x++) {
                for (int z = Math.max(box.minZ(), centre.getZ() - 80) >> 4; z <= Math.min(box.maxZ(), centre.getZ() + 80) >> 4; z++) {
                    level.getChunk(x, z);
                }
            }
            if (residents.residents().stream().anyMatch(NpcResidents.Resident::everySite)) {
                BlockPos home = NpcSpawner.siteHome(level, start, false);
                out.addProperty(name + "_voice", String.valueOf(home));
                if (home == null || !box.isInside(home)) problems.add(name + ": no place for the voice who lives at every site");
            }
            var plan = NpcSpawner.plan(level, residents, start, false);
            JsonObject row = new JsonObject();
            row.addProperty("at", at.getX() + " " + at.getZ());
            if (plan == null) {
                problems.add(name + ": area not loaded");
            } else {
                if (name.equals("expedition_camp_maw") && plan.stream()
                        .filter(spot -> spot.name().filter("Byrd"::equals).isPresent()).count() != 1) {
                    problems.add(name + ": Byrd must have exactly one placement");
                }
                if (name.equals("expedition_camp_maw") && plan.stream()
                        .filter(spot -> spot.profile().getPath().equals("magnus")
                                && spot.name().filter("Magnus"::equals).isPresent()).count() != 1) {
                    problems.add(name + ": Magnus must have exactly one placement");
                }
                JsonArray placed = new JsonArray();
                for (NpcSpawner.Placement spot : plan) {
                    if (!NpcSpawner.spawn(level, spot.profile(), spot.pos(), spot.range(), spot.name())) problems.add(name + ": spawn failed");
                    placed.add(spot.name().orElse(spot.profile().getPath()) + " " + spot.pos().toShortString());
                }
                row.add("residents", placed);
                long posts = residents.residents().stream().mapToLong(r -> r.posts().size()).sum();
                long posted = plan.stream().filter(p -> p.range() == 1).count();
                if (posted != posts) problems.add(name + ": " + posted + " of " + posts + " posts filled");
                if (plan.isEmpty() && residents.modules().isEmpty()) problems.add(name + ": nobody placed");
            }
            out.add(name, row);
        });
        return out;
    }

    /** A blow and then a killing blow on one NPC of each profile. */
    private static JsonObject harm(ServerLevel level, JsonArray problems) {
        JsonObject out = new JsonObject();
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "HarmCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        try {
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            var profiles = level.registryAccess().lookupOrThrow(NpcRegistries.PROFILE);
            for (Identifier id : profiles.keySet()) {
                NpcProfile p = profiles.getValue(id);
                VaelNpc npc = AgarthaEntities.VAEL_NPC.get().create(level, EntitySpawnReason.COMMAND);
                npc.snapTo(player.getX(), player.getY(), player.getZ(), 0F, 0F);
                npc.setProfile(id);
                level.addFreshEntity(npc);
                for (Faction f : Faction.values()) Standing.set(player, f, 0);
                var source = level.damageSources().playerAttack(player);
                npc.hurtServer(level, source, 2F);
                float afterBlow = npc.getHealth();
                int standingAfterBlow = p.faction().map(f -> Spells.data(player).standing(f)).orElse(0);
                npc.hurtServer(level, source, 1000F);
                int standingAfterKill = p.faction().map(f -> Spells.data(player).standing(f)).orElse(0);
                out.addProperty(id.getPath(), "health " + afterBlow + ", dead " + npc.isDeadOrDying()
                        + ", standing " + standingAfterBlow + " then " + standingAfterKill);
                if (npc.isDeadOrDying() == p.essential() || (afterBlow < npc.getMaxHealth()) == p.essential()) {
                    problems.add(id.getPath() + ": essential=" + p.essential() + " but health " + afterBlow);
                }
                // With reputation off (this build's default) harm changes no standing at all.
                boolean penalised = Standing.enabled() && !p.essential() && p.faction().isPresent();
                for (Faction f : Faction.values()) {
                    if (p.faction().orElse(null) == f) continue;
                    int expected = Standing.enabled() && p.mournedBy().contains(f) ? -25 : 0;
                    int actual = Spells.data(player).standing(f);
                    if (actual != expected) problems.add(id.getPath() + ": " + f.getSerializedName() + " " + actual);
                }
                if (standingAfterBlow != (penalised ? -5 : 0) || standingAfterKill != (penalised ? -30 : 0)) {
                    problems.add(id.getPath() + ": standing " + standingAfterBlow + " then " + standingAfterKill);
                }
                npc.discard();
            }
        } finally {
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        return out;
    }

    /** Creatures high above the terrain, so nothing is in the way of their growing. */
    private static JsonObject sizes(ServerLevel level, JsonArray problems) {
        JsonObject out = new JsonObject();
        for (var type : List.of(EntityType.COW, EntityType.SHEEP, EntityType.WOLF, EntityType.BEE,
                EntityType.ENDERMAN, EntityType.IRON_GOLEM, EntityType.VILLAGER, EntityType.ZOMBIE)) {
            var creature = type.create(level, EntitySpawnReason.COMMAND);
            creature.snapTo(8.5, level.getMaxY() - 20, 8.5, 0F, 0F);
            LargerCreatures.enlarge(creature);
            float size = creature.getScale();
            LargerCreatures.enlarge(creature);
            float kept = creature.getScale();
            String name = EntityType.getKey(type).getPath();
            out.addProperty(name, size);
            // One from an older world, at 1.6 times, comes down into the range.
            var scale = creature.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
            var id = Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "agartha_size");
            boolean shrinks = true;
            if (scale.hasModifier(id)) {
                scale.addOrReplacePermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, 0.6,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                LargerCreatures.enlarge(creature);
                shrinks = creature.getScale() >= LargerCreatures.MIN - 1.0E-4 && creature.getScale() <= LargerCreatures.MAX + 1.0E-4;
                out.addProperty(name + "_from_older_world", creature.getScale());
            }
            boolean grows = type != EntityType.VILLAGER && type != EntityType.ZOMBIE;
            if (grows ? size < LargerCreatures.MIN - 1.0E-4 || size > LargerCreatures.MAX + 1.0E-4 || kept != size || !shrinks : size != 1F) {
                problems.add(name + ": scale " + size);
            }
        }
        return out;
    }

    private static JsonObject trading(ServerLevel level, JsonArray problems) {
        JsonObject out = new JsonObject();
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "NpcCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        try {
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            var profiles = level.registryAccess().lookupOrThrow(NpcRegistries.PROFILE);
            for (Identifier id : profiles.keySet()) {
                VaelNpc npc = AgarthaEntities.VAEL_NPC.get().create(level, EntitySpawnReason.COMMAND);
                npc.snapTo(player.getX(), player.getY(), player.getZ(), 0F, 0F);
                npc.setProfile(id);
                level.addFreshEntity(npc);
                NpcProfile p = profiles.getValue(id);
                JsonObject offers = new JsonObject();
                JsonObject openings = new JsonObject();
                for (int standing : new int[] {-90, -50, 0, 50, 90}) {
                    p.faction().ifPresent(f -> Standing.set(player, f, standing));
                    var dialogue = NpcRegistries.dialogue(level, p.dialogue()).orElseThrow();
                    openings.addProperty(Integer.toString(standing), dialogue.openings().stream()
                            .filter(o -> DialogueCondition.all(o.when(), player)).map(o -> o.node())
                            .findFirst().orElse("none"));
                    npc.openTrade(player);
                    boolean trading = npc.getTradingPlayer() == player;
                    offers.addProperty(Integer.toString(standing), trading ? npc.getOffers().size() : 0);
                    boolean expected = p.trades().isPresent()
                            && (!Standing.enabled() || p.faction().isEmpty() || standing > -25);
                    if (trading != expected) problems.add(id.getPath() + " at " + standing + ": trading=" + trading);
                    if (trading) {
                        var offer = npc.getOffers().getFirst();
                        int before = p.faction().map(f -> Spells.data(player).standing(f)).orElse(0);
                        npc.notifyTrade(offer);
                        if (offer.getUses() < 1) problems.add(id.getPath() + ": use not counted");
                        if (p.faction().orElse(null) == Faction.WAYFARERS && standing == 0) {
                            out.addProperty(id.getPath() + "_standing_after_trade",
                                    before + " -> " + Spells.data(player).standing(Faction.WAYFARERS));
                        }
                    }
                    player.closeContainer();
                    npc.setTradingPlayer(null);
                }
                out.add(id.getPath(), offers);
                out.add(id.getPath() + "_opens", openings);
                npc.discard();
            }
        } finally {
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        return out;
    }
}
