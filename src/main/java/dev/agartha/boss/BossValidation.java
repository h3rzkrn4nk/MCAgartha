package dev.agartha.boss;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.entity.CrystalColossus;
import dev.agartha.registry.AgarthaWilds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * The Gale's fight with a real player on a Broken Ring in the open sky: what a minute of each phase costs someone who stands
 * still, how long it lies on the rim, whether markers set ahead of it pin it, and that dying loses the fight, here and against
 * a boss without an arena. Disposable worlds only.
 */
public final class BossValidation {
    private static final int MINUTE = 1200;

    private BossValidation() {}

    public static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        BlockPos ring = new BlockPos(8, level.getMaxBuildHeight() - 40, 8);
        var server = level.getServer();
        server.setDifficulty(Difficulty.NORMAL, true);
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "BossCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        // As if the player had NeoForge and Agartha too: otherwise the first synced value is refused.
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        try {
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            // A player who has just joined can't be hurt for three seconds.
            for (int t = 0; t < 61; t++) player.tick();
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(x, z, true);
            stand(level, player, ring, 6);
            long until = System.nanoTime() + 20_000_000_000L;
            server.managedBlock(() -> {
                level.getChunkSource().tick(() -> true, false);
                // Past the end of its tick, 1.21.1 leaves the chunks' own work alone.
                while (level.getChunkSource().pollTask()) { }
                return level.isPositionEntityTicking(ring) || System.nanoTime() > until;
            });
            if (!level.isPositionEntityTicking(ring)) problems.add("the area never became active, so nothing in it can be found");
            GaleFight.build(level, ring);
            for (String phase : new String[] {GaleFight.CROSSWINDS, "angry", GaleFight.SIGHTING, GaleFight.EYE}) out.add(phase, minute(level, ring, player, phase, problems));
            markers(level, ring, player, out, problems);
            death(level, ring, player, out, problems);
        } finally {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(x, z, false);
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        out.add("problems", problems);
        out.addProperty("ok", problems.isEmpty());
        return out;
    }

    private static void stand(ServerLevel level, ServerPlayer player, BlockPos ring, double x) {
        player.teleportTo(level, ring.getX() + .5 + x, ring.getY() + 1, ring.getZ() + .5, Set.of(), 0F, 0F);
        player.setOnGround(true);
        // No client answers here: until one does, 1.21.1 takes the player for travelling, and nothing hurts them.
        player.hasChangedDimension();
    }

    /** A minute of one phase for someone who stands still, and is healed after every blow. */
    private static JsonObject minute(ServerLevel level, BlockPos ring, ServerPlayer player, String name, JsonArray problems) {
        JsonObject out = new JsonObject();
        GaleFight fight = new GaleFight(level, ring);
        if (!fight.start()) {
            problems.add(name + ": the fight did not start");
            return out;
        }
        boolean angry = name.equals("angry");
        String phase = angry ? GaleFight.CROSSWINDS : name;
        fight.jump(phase, angry ? GaleFight.MAX_HEALTH * .75F : GaleFight.phaseHealth(phase));
        int blows = 0, low = 0, longest = 0;
        float damage = 0;
        for (int t = 0; t < MINUTE; t++) {
            stand(level, player, ring, 6);
            player.invulnerableTime = 0;
            player.setHealth(player.getMaxHealth());
            fight.tick();
            float lost = player.getMaxHealth() - player.getHealth();
            if (lost > 0) blows++;
            damage += lost;
            low = fight.boss().getY() < ring.getY() + 1.5 ? low + 1 : 0;
            longest = Math.max(longest, low);
        }
        out.addProperty("blows", blows);
        out.addProperty("damage", damage);
        out.addProperty("longest_ticks_within_reach", longest);
        fight.end(false);
        GaleFight.build(level, ring);
        if (blows == 0) problems.add(name + ": a minute without a single blow");
        if (phase.equals(GaleFight.CROSSWINDS) && longest < GaleFight.PERCH) problems.add(name + ": the Gale lay within reach for only " + longest + " ticks");
        return out;
    }

    /** Sets the three markers for where the Gale will be, waits for it, and then lets one slip. */
    private static void markers(ServerLevel level, BlockPos ring, ServerPlayer player, JsonObject out, JsonArray problems) {
        int pinned = 0, waited = 0;
        for (int lead = 100; lead <= 1000; lead += 100) {
            GaleFight fight = new GaleFight(level, ring);
            if (!fight.start()) return;
            fight.jump(GaleFight.SIGHTING, GaleFight.phaseHealth(GaleFight.SIGHTING));
            for (int t = 0; t < 60; t++) tick(level, ring, player, fight);
            fight.aimAhead(player, lead);
            for (int t = 0; t < lead + 60; t++) {
                tick(level, ring, player, fight);
                if (!fight.vulnerable()) continue;
                pinned++;
                waited += t;
                break;
            }
            fight.end(false);
        }
        out.addProperty("pinned_of_ten", pinned);
        out.addProperty("average_wait", pinned == 0 ? -1 : waited / pinned);
        if (pinned < 9) problems.add("markers set ahead of the Gale pinned it only " + pinned + " times of 10");
    }

    private static void tick(ServerLevel level, BlockPos ring, ServerPlayer player, GaleFight fight) {
        stand(level, player, ring, 6);
        player.setHealth(player.getMaxHealth());
        fight.tick();
    }

    private static void death(ServerLevel level, BlockPos ring, ServerPlayer player, JsonObject out, JsonArray problems) {
        var phantom = EntityType.PHANTOM.create(level);
        phantom.addTag(ArenaBossFight.BOSS_TAG);
        if (!NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(phantom, level, true)).isCanceled()) problems.add("a boss left behind comes back with its chunk");
        if (NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(phantom, level, false)).isCanceled()) problems.add("a boss can't be summoned");

        GaleFight fight = new GaleFight(level, ring);
        fight.start();
        tick(level, ring, player, fight);
        CrystalColossus colossus = AgarthaWilds.CRYSTAL_COLOSSUS.get().create(level);
        colossus.setPos(ring.getX() - 6, ring.getY() + 1, ring.getZ());
        level.addFreshEntity(colossus);
        colossus.setHealth(40);
        colossus.setTarget(player);
        var gale = fight.boss();
        player.die(level.damageSources().mobAttack(gale));
        player.setHealth(0);
        String result = fight.tick();
        out.addProperty("after_a_death", result);
        if (!result.equals("defeated")) problems.add("the fight goes on after its only fighter died: '" + result + "'");
        fight.end(false);
        if (!gale.isRemoved()) problems.add("the Gale stays after a lost fight");
        if (colossus.getHealth() < colossus.getMaxHealth()) problems.add("the Colossus keeps its wounds after killing its only opponent");
        colossus.discard();
    }
}
