package dev.agartha.validation;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.climbing.Climbing;
import dev.agartha.item.SoundingLineItem;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.world.PolarMawLocator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;


/** {@code -Dagartha.validate=climbing}: sounding depths on the way to a real Polar Maw, a piton
 *  and rope let down its shaft, and the ice-axe grip checks. */
public final class ClimbingValidation {
    private ClimbingValidation() {}

    public static void run(MinecraftServer server) {
        JsonObject out = new JsonObject();
        try {
            ServerLevel level = server.overworld();
            BlockPos origin = new BlockPos(0, 64, 0);
            PolarMawLocator.Result result;
            int calls = 0;
            do {
                result = PolarMawLocator.nearest(level, origin);
                if (!result.done()) Thread.sleep(50);
            } while (!result.done() && ++calls < 20_000);
            if (result.maw().isEmpty()) throw new IllegalStateException("no Maw found");
            BlockPos maw = result.maw().get();
            out.add("maw", pos(maw));
            JsonArray failures = new JsonArray();
            section("sounding", failures, () -> sounding(level, maw, out));
            section("surveyRoute", failures, () -> surveyRoute(level, maw, out));
            section("rope", failures, () -> rope(level, maw, out));
            section("iceAxe", failures, () -> iceAxe(level, out));
            section("freeDescent", failures, () -> freeDescent(level, out));
            section("roughClimbing", failures, () -> roughClimbing(level, out));
            section("clip", failures, () -> clip(level, out));
            section("traverse", failures, () -> traverse(level, out));
            section("floorPiton", failures, () -> floorPiton(level, out));
            section("ropeOnPitonClick", failures, () -> ropeOnPitonClick(level, out));
            section("ropeExtendControls", failures, () -> ropeExtendControls(level, out));
            section("pitonIntoPitch", failures, () -> pitonIntoPitch(level, out));
            section("ceilingPiton", failures, () -> ceilingPiton(level, out));
            section("returnPlatform", failures, () -> returnPlatform(level, out));
            section("junction", failures, () -> junction(level, out));
            section("junctionPlacement", failures, () -> junctionPlacement(level, out));
            section("adjacentWallPitons", failures, () -> adjacentWallPitons(level, out));
            section("anchorFailure", failures, () -> anchorFailure(level, out));
            section("impactDamage", failures, () -> impactDamage(server, level, out));
            section("gearHangFall", failures, () -> gearHangFall(level, out));
            section("lineProtection", failures, () -> lineProtection(level, out));
            out.add("failures", failures);
            out.addProperty("ok", failures.isEmpty());
        } catch (Exception e) {
            Agartha.LOGGER.error("[ClimbingValidation] failed", e);
            out.addProperty("ok", false);
            out.addProperty("error", String.valueOf(e));
        }
        try {
            Path file = Path.of(System.getProperty("agartha.validate.out", "agartha-validation.json"));
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(out));
            Agartha.LOGGER.info("[ClimbingValidation] wrote {}", file.toAbsolutePath());
        } catch (Exception e) {
            Agartha.LOGGER.error("[ClimbingValidation] could not write report", e);
        }
        if (Boolean.parseBoolean(System.getProperty("agartha.validate.stop", "true"))) server.halt(false);
    }

    /** Exercise the item click path; 1.21.1 dispatches rope use through the item. */
    private static net.minecraft.world.InteractionResult useItemOn(ItemStack stack, ServerLevel level,
            net.minecraft.server.level.ServerPlayer player, InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        player.setItemInHand(hand, stack);
        return player.gameMode.useItemOn(player, level, stack, hand, hit);
    }

    private static final java.util.Map<ServerLevel, net.neoforged.neoforge.common.util.FakePlayer> PLAYERS = new java.util.WeakHashMap<>();

    private static net.neoforged.neoforge.common.util.FakePlayer validationPlayer(ServerLevel level) {
        return PLAYERS.computeIfAbsent(level, world -> new net.neoforged.neoforge.common.util.FakePlayer(world,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ClimbingCheck")) {
            // NeoForge's fake network handler discards teleports. Apply correction locally so
            // server tether validation observes the same position change as a connected player.
            @Override public void teleportTo(double x, double y, double z) { moveTo(x, y, z); }
        });
    }

    private static void section(String name, JsonArray failures, Runnable check) {
        try {
            check.run();
            Agartha.LOGGER.info("[ClimbingValidation] PASS {}", name);
        } catch (Exception e) {
            failures.add(name + ": " + e);
            Agartha.LOGGER.error("[ClimbingValidation] FAIL " + name, e);
        } finally {
            for (var player : PLAYERS.values()) {
                dev.agartha.climbing.RopeClip.unclip(player, null);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                player.setShiftKeyDown(false);
                player.setHealth(20);
                player.resetFallDistance();
                Climbing.setStamina(player, Climbing.MAX_STAMINA);
            }
        }
    }

    private static JsonArray pos(BlockPos p) {
        JsonArray a = new JsonArray();
        a.add(p.getX());
        a.add(p.getY());
        a.add(p.getZ());
        return a;
    }

    /** Use a real server player: NeoForge fake players intentionally ignore damage. */
    private static void impactDamage(MinecraftServer server, ServerLevel level, JsonObject out) {
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ClimbImpact"), false);
        var player = new net.minecraft.server.level.ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        try {
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);

            player.hasChangedDimension();
            for (int tick = 0; tick < 60; tick++) player.tick();
            player.setHealth(20);
            player.invulnerableTime = 0;
            player.fallDistance = 7;
            Climbing.catchFall(player);
            out.addProperty("ice_regrab_health", player.getHealth());
            if (player.getHealth() >= 20) throw new IllegalStateException("ice axe regrab ignored fall damage");

            BlockPos rope = new BlockPos(272, level.getMaxBuildHeight() - 40, 0);
            level.getChunk(rope.getX() >> 4, rope.getZ() >> 4, ChunkStatus.FULL, true);
            level.setBlock(rope, ROPE.defaultBlockState(), 3);
            player.moveTo(rope.getX() + .5, rope.getY(), rope.getZ() + .5, 0, 0);
            player.setOnGround(false);
            player.setHealth(20);
            player.invulnerableTime = 0;
            player.fallDistance = 7;
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            out.addProperty("fixed_rope_catch_health", player.getHealth());
            if (player.getHealth() >= 20) throw new IllegalStateException("fixed rope catch ignored fall damage");

            // A short slip onto the rope (under the safe fall distance) costs nothing.
            impact(player, rope.getX() + .5, rope.getY(), rope.getZ() + .5, 0, 2.5F);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            out.addProperty("short_rope_catch_health", player.getHealth());
            if (player.getHealth() < 20) throw new IllegalStateException("short catch on rope hurt");

            // Climbing turned off, the rope is a plain ladder, but catching it still hurts.
            Climbing.toggle(player);
            impact(player, rope.getX() + .5, rope.getY(), rope.getZ() + .5, 0, 7);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            out.addProperty("disabled_rope_catch_health", player.getHealth());
            boolean disabledHurt = player.getHealth() < 20;
            Climbing.toggle(player);
            if (!disabledHurt) throw new IllegalStateException("rope caught a fall for free with climbing off");

            // The other catches, through the real pre-tick (as a falling player's tick runs it).
            BlockPos site = new BlockPos(288, level.getMaxBuildHeight() - 40, 0);
            level.getChunk(site.getX() >> 4, site.getZ() >> 4, ChunkStatus.FULL, true);
            for (int y = -6; y <= 6; y++) for (int z = -1; z <= 6; z++) {
                level.setBlock(site.offset(0, y, z), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(site.offset(1, y, z), Blocks.DEEPSLATE.defaultBlockState(), 3);
            }
            var piton = AgarthaBlocks.IRON_PITON.get().defaultBlockState().setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
            level.setBlock(site, piton.setValue(dev.agartha.climbing.IronPitonBlock.TURNED, true), 3);
            level.setBlock(site.south(4), piton, 3);
            if (!dev.agartha.climbing.Traverse.stretch(level, site, Direction.SOUTH, Direction.WEST, player, new ItemStack(ROPE.asItem(), 8)))
                throw new IllegalStateException("impact traverse fixture failed");
            BlockPos length = site.south(2);
            impact(player, length.getX() + .5, length.getY() + .5 - player.getEyeHeight(), length.getZ() + .5, 0, 7);
            boolean traverseHeld = dev.agartha.climbing.Traverse.holding(player);
            preTick(player);
            out.addProperty("traverse_catch", "held=" + traverseHeld + " health=" + player.getHealth() + " fall=" + player.fallDistance);
            if (!traverseHeld || player.getHealth() >= 20 || player.fallDistance > 0)
                throw new IllegalStateException("traverse caught a fall without its impact damage");

            // Jump held under a rope's end: pulled up onto it, but the fall still counts.
            BlockPos column = site.south(6).below(2);
            level.setBlock(column.above(2), Blocks.DEEPSLATE.defaultBlockState(), 3);
            level.setBlock(column.above(), ROPE.defaultBlockState(), 3);
            level.setBlock(column, ROPE.defaultBlockState(), 3);
            impact(player, column.getX() + .5, column.getY() + .3 - player.getEyeHeight(), column.getZ() + .5, 0, 7);
            // 1.21.1 reads a held jump on the server from upward motion.
            player.setDeltaMovement(0, 0.1, 0);
            preTick(player);
            out.addProperty("rope_overhead_catch_health", player.getHealth());
            if (player.getHealth() >= 20) throw new IllegalStateException("jumping onto rope overhead forgave the fall");

            // Two ice axes facing ice, and bare hands facing cobblestone.
            BlockPos wall = site.below(4).north();
            for (var test : new Object[][] {{Blocks.PACKED_ICE, true}, {Blocks.COBBLESTONE, false}}) {
                level.setBlock(wall.east(), ((net.minecraft.world.level.block.Block) test[0]).defaultBlockState(), 3);
                level.setBlock(wall.east().above(), ((net.minecraft.world.level.block.Block) test[0]).defaultBlockState(), 3);
                boolean axes = (Boolean) test[1];
                player.setItemInHand(InteractionHand.MAIN_HAND, axes ? new ItemStack(AgarthaItems.ICE_AXE.get()) : ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.OFF_HAND, axes ? new ItemStack(AgarthaItems.ICE_AXE.get()) : ItemStack.EMPTY);
                impact(player, wall.getX() + .65, wall.getY(), wall.getZ() + .5, -90F, 7);
                boolean grip = Climbing.gripsWall(player);
                preTick(player);
                String name = axes ? "ice_axe_catch" : "rough_wall_catch";
                out.addProperty(name, "grip=" + grip + " health=" + player.getHealth());
                if (!grip || player.getHealth() >= 20) throw new IllegalStateException(name + " ignored fall damage");
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

            // The climbing toggle is kept through death (a respawn makes a new player from the old).
            Climbing.toggle(player);
            var respawned = new net.minecraft.server.level.ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
            respawned.restoreFrom(player, false);
            boolean kept = !Climbing.enabled(respawned);
            Climbing.toggle(player);
            out.addProperty("climbing_toggle_survives_respawn", kept);
            if (!kept) throw new IllegalStateException("climbing toggle lost on respawn");
        } finally {
            server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
    }

    private static void impact(net.minecraft.server.level.ServerPlayer player, double x, double y, double z, float yaw, float fall) {
        player.moveTo(x, y, z, yaw, 0);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.setOnGround(false);
        player.setHealth(20);
        player.invulnerableTime = 0;
        player.fallDistance = fall;
    }

    /** The start of a player tick, where the climbing catches run. */
    private static void preTick(net.minecraft.server.level.ServerPlayer player) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
    }

    /** Clipped in and stepping off with a piton in hand: the fall goes on until the rope catches it,
     *  and only then does the gear hang hold the climber. */
    private static void gearHangFall(ServerLevel level, JsonObject out) {
        BlockPos p = new BlockPos(304, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(p.getX() >> 4, p.getZ() >> 4, ChunkStatus.FULL, true);
        // Smooth stone: no hand grip, so only the rope can hold the climber.
        for (int y = -10; y <= 6; y++) for (int z = -1; z <= 3; z++) {
            level.setBlock(p.offset(0, y, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(p.offset(1, y, z), Blocks.STONE.defaultBlockState(), 3);
        }
        level.setBlock(p, AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST)
                .setValue(dev.agartha.climbing.IronPitonBlock.THROUGH, true), 3);
        var player = validationPlayer(level);
        dev.agartha.climbing.RopeClip.unclip(player, null);
        player.getInventory().clearContent();
        player.getAbilities().instabuild = false;
        boolean curios = net.neoforged.fml.ModList.get().isLoaded("curios");
        ItemStack clip = new ItemStack(AgarthaItems.CLIMBING_CLIP.get());
        if (curios) dev.agartha.compat.CuriosCompat.equip(player, "belt", clip);
        else player.getInventory().setItem(9, clip);
        player.getInventory().setItem(10, new ItemStack(ROPE.asItem(), 20));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.IRON_PITON.get().asItem(), 2));
        Climbing.setStamina(player, Climbing.MAX_STAMINA);
        double startY = p.getY() + 2;
        player.moveTo(p.getX() + .5, startY, p.getZ() + 1.5, -90F, 0F);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.setOnGround(false);
        dev.agartha.climbing.RopeClip.clipTo(player, p);
        double lowest = startY, lastY = startY;
        int still = 0;
        for (int i = 0; i < 80 && still < 10; i++) {
            preTick(player);
            dev.agartha.climbing.RopeClip.simulate(player, false);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.RopeClip.check(player);
            Climbing.tick(player);
            lowest = Math.min(lowest, player.getY());
            still = Math.abs(player.getY() - lastY) < 0.01 ? still + 1 : 0;
            lastY = player.getY();
        }
        double drop = startY - lowest;
        boolean caught = dev.agartha.climbing.RopeClip.caught(player) && Climbing.gearHang(player);
        out.addProperty("gear_hang_fall", String.format(java.util.Locale.ROOT, "drop=%.2f caught=%s still=%d", drop, caught, still));
        dev.agartha.climbing.RopeClip.unclip(player, null);
        player.getInventory().clearContent();
        if (drop < 1.5) throw new IllegalStateException("holding gear stopped a clipped fall in mid-air (drop " + drop + ")");
        if (!caught || still < 10) throw new IllegalStateException("caught climber did not hang with gear in hand");
    }

    /** Lines in use are protected from other players breaking them; rope hangs over snow but not water. */
    private static void lineProtection(ServerLevel level, JsonObject out) {
        BlockPos p = new BlockPos(320, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(p.getX() >> 4, p.getZ() >> 4, ChunkStatus.FULL, true);
        for (int y = -40; y <= 4; y++) for (int z = -1; z <= 2; z++) {
            level.setBlock(p.offset(0, y, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(p.offset(1, y, z), Blocks.DEEPSLATE.defaultBlockState(), 3);
        }
        var climber = validationPlayer(level);
        var other = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LineBreaker"));
        dev.agartha.climbing.RopeClip.unclip(climber, null);
        climber.getAbilities().instabuild = false;
        var pitonState = AgarthaBlocks.IRON_PITON.get().defaultBlockState().setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        level.setBlock(p, pitonState, 3);
        Climbing.payOut(level, p.below(), climber, new ItemStack(ROPE.asItem(), 6), 6);
        // Not clipped in, on the rope at the fourth length.
        climber.moveTo(p.getX() + .5, p.getY() - 4, p.getZ() + .5, -90F, 0F);
        climber.setOnGround(false);
        var both = java.util.List.of(climber, other);
        boolean above = Climbing.lineInUse(level, p.below(2), level.getBlockState(p.below(2)), other, both);
        boolean anchor = Climbing.lineInUse(level, p, level.getBlockState(p), other, both);
        boolean below = Climbing.lineInUse(level, p.below(6), level.getBlockState(p.below(6)), other, both);
        boolean self = Climbing.lineInUse(level, p.below(2), level.getBlockState(p.below(2)), climber, both);
        out.addProperty("unclipped_climber_line_protected", "above=" + above + " anchor=" + anchor + " below=" + below + " self=" + self);
        if (!above || !anchor || below || self) throw new IllegalStateException("unclipped climber's rope protection wrong");

        // Clipped far down a long lead: the fixed line between climber and anchor stays protected.
        climber.moveTo(p.getX() + .5, p.getY() - 20, p.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.clipTo(climber, p);
        boolean longLead = dev.agartha.climbing.RopeClip.occupied(level, p.below(15), other);
        dev.agartha.climbing.RopeClip.unclip(climber, null);
        out.addProperty("long_lead_line_protected", longLead);
        if (!longLead) throw new IllegalStateException("long lead left the line unprotected");

        // Pay-out over a snow layer replaces it; over water it stops, and says so.
        BlockPos q = p.south(2);
        level.setBlock(q, pitonState, 3);
        level.setBlock(q.below(), Blocks.SNOW.defaultBlockState(), 3);
        boolean snow = Climbing.payOut(level, q.below(), climber, new ItemStack(ROPE.asItem(), 2), 2)
                && Climbing.verticalRope(level.getBlockState(q.below()));
        for (int y = 1; y <= 3; y++) level.setBlock(q.below(y), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(q.below(), Blocks.WATER.defaultBlockState(), 3);
        boolean water = Climbing.payOut(level, q.below(), climber, new ItemStack(ROPE.asItem(), 2), 2);
        level.setBlock(q.below(), Blocks.AIR.defaultBlockState(), 3);
        out.addProperty("rope_over_snow_layer", snow);
        out.addProperty("rope_into_water_refused", !water);
        if (!snow || water) throw new IllegalStateException("rope pay-out over replaceable blocks wrong");
    }

    /** Readings walking straight in toward the Maw from 3,000 blocks east. */
    private static void sounding(ServerLevel level, BlockPos maw, JsonObject out) {
        JsonArray readings = new JsonArray();
        for (int distance : new int[] {3000, 2000, 1500, 1000, 600, 300, 200, 150, 40}) {
            BlockPos at = new BlockPos(maw.getX() + distance, 64, maw.getZ());
            level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.FULL, true);
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, at);
            JsonObject r = new JsonObject();
            r.addProperty("distance", distance);
            r.addProperty("surface_y", surface.getY());
            Optional<BlockPos> near = distance < SoundingLineItem.REACH ? Optional.of(maw) : Optional.empty();
            r.addProperty("fathoms", SoundingLineItem.fathoms(level, surface, near));
            readings.add(r);
        }
        out.add("soundings", readings);
    }

    private static final net.minecraft.world.level.block.Block ROPE = AgarthaBlocks.EXPEDITION_ROPE.get();

    private static BlockPos endBelow(ServerLevel level, BlockPos anchor) {
        BlockPos end = anchor.below();
        while (level.getBlockState(end).is(ROPE)) end = end.below();
        return end;
    }

    private static void surveyRoute(ServerLevel level, BlockPos maw, JsonObject out) {
        for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++)
            level.getChunk((maw.getX() >> 4) + cx, (maw.getZ() >> 4) + cz, ChunkStatus.FULL, true);
        int ice = 0, rock = 0, rough = 0, cobble = 0, anchors = 0, traverses = 0, unsupported = 0, worn = 0, ledges = 0;
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(maw.getX() - 15, level.getMinBuildHeight() + 50, maw.getZ() - 15),
                new BlockPos(maw.getX() + 15, maw.getY() - 2, maw.getZ() + 15))) {
            var state = level.getBlockState(pos);
            if (state.is(AgarthaBlocks.IRON_PITON.get())) {
                anchors++;
                if (!state.canSurvive(level, pos)) unsupported++;
                if (state.getValue(dev.agartha.climbing.IronPitonBlock.WEAR) > 0) worn++;
                // A resting ledge: rock three under the anchor, standing room on it, air under its lip.
                BlockPos lip = pos.below(3);
                if (!level.isEmptyBlock(lip) && level.isEmptyBlock(lip.above()) && level.isEmptyBlock(lip.above(2))
                        && level.isEmptyBlock(lip.below())) ledges++;
            }
            if (dev.agartha.climbing.Traverse.isTraverse(state)) traverses++;
            if (!Direction.Plane.HORIZONTAL.stream().anyMatch(side -> level.isEmptyBlock(pos.relative(side)))) continue;
            if (state.is(Climbing.ICE_AXE_GRIP)) ice++;
            else if (state.is(Blocks.STONE) || state.is(Climbing.HAND_GRIP)) rock++;
            if (state.is(Climbing.HAND_GRIP)) rough++;
            if (state.is(Blocks.COBBLESTONE)) cobble++;
        }
        out.addProperty("maw_ice_faces", ice);
        out.addProperty("maw_rock_faces", rock);
        out.addProperty("maw_rough_handholds", rough);
        out.addProperty("maw_cobblestone_faces", cobble);
        out.addProperty("maw_abandoned_pitons", anchors);
        out.addProperty("maw_abandoned_traverse_lengths", traverses);
        out.addProperty("maw_unsupported_pitons", unsupported);
        out.addProperty("maw_worn_pitons", worn);
        out.addProperty("maw_resting_ledges", ledges);
        if (ice == 0 || rock == 0 || rough == 0 || cobble == 0 || anchors == 0 || unsupported != 0 || worn != anchors || ledges == 0)
            throw new IllegalStateException("Maw lacks usable mixed climbing route");
    }

    /** From the Maw centre walk east at rim height to the first wall; piton below the rim; rope down
     *  pitch by pitch, a new piton under each pitch's end. */
    private static void rope(ServerLevel level, BlockPos maw, JsonObject out) {
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) level.getChunk((maw.getX() >> 4) + cx, (maw.getZ() >> 4) + cz, ChunkStatus.FULL, true);
        }
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, maw.getX() + 24, maw.getZ());
        out.addProperty("rim_surface_y", surfaceY);
        BlockPos air = null;
        for (int y = surfaceY - 4; y > surfaceY - 12 && air == null; y--) {
            BlockPos c = new BlockPos(maw.getX(), y, maw.getZ());
            if (level.getBlockState(c).isAir()) air = c;
        }
        if (air == null) throw new IllegalStateException("no open shaft under the Maw centre near y " + surfaceY);
        BlockPos spot = air;
        int steps = 0;
        while (level.getBlockState(spot.east()).isAir() && steps++ < 24) spot = spot.east();
        out.add("natural_piton_position", pos(spot));
        // The abandoned ropes and ribs can interrupt a single vertical route. Test basic
        // rope mechanics on a separate straight face so lengths and stamina are comparable.
        spot = new BlockPos(maw.getX() + 20, level.getMaxBuildHeight() - 10, maw.getZ());
        for (int d = 0; d <= 103; d++) {
            BlockPos at = spot.below(d);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(at.east(), Blocks.PACKED_ICE.defaultBlockState(), 3);
        }
        out.add("piton", pos(spot));
        out.addProperty("wall", level.getBlockState(spot.east()).getBlock().toString());
        var player = validationPlayer(level);
        player.getAbilities().instabuild = false;
        player.setOnGround(false);
        var piton = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        if (!piton.canSurvive(level, spot)) throw new IllegalStateException("piton cannot hold at " + spot);
        level.setBlock(spot, piton, 3);

        JsonArray pitches = new JsonArray();
        java.util.List<BlockPos> anchors = new java.util.ArrayList<>(java.util.List.of(spot));
        BlockPos anchor = spot;
        for (int pitch = 0; pitch < 8; pitch++) {
            ItemStack coil = new ItemStack(ROPE.asItem(), 64);
            if (!Climbing.payOut(level, anchor.below(), player, coil, Climbing.MAX_PAY_OUT)) break;
            // A second coil does not lengthen a full pitch.
            boolean refused = !Climbing.payOut(level, endBelow(level, anchor), player, new ItemStack(ROPE.asItem(), 64), 64);
            BlockPos end = endBelow(level, anchor);
            JsonObject p = new JsonObject();
            p.addProperty("lengths", anchor.getY() - end.getY() - 1);
            p.addProperty("more_refused", refused);
            pitches.add(p);
            if (anchors.size() >= 3 || !level.getBlockState(end).isAir() || !piton.canSurvive(level, end)) break;
            if (end.getY() < level.getMinBuildHeight() + dev.agartha.world.PolarMawFeature.MAW_FOG_HEIGHT_OFFSET) break;
            level.setBlock(end, piton, 3);
            anchor = end;
            anchors.add(end);
        }
        out.add("pitches", pitches);
        BlockPos bottom = endBelow(level, anchors.getLast());
        out.addProperty("rope_bottom_y", bottom.getY() + 1);
        out.addProperty("world_min_y", level.getMinBuildHeight());
        BlockState first = level.getBlockState(spot);
        out.addProperty("top_piton_roped", first.getValue(dev.agartha.climbing.IronPitonBlock.ROPED));
        out.addProperty("rope_side_under_piton", level.getBlockState(spot.below()).getValue(dev.agartha.climbing.ExpeditionRopeBlock.SIDE).getSerializedName());
        out.addProperty("bottom_knot", level.getBlockState(bottom.above()).getValue(dev.agartha.climbing.ExpeditionRopeBlock.BOTTOM));
        out.addProperty("second_not_knot", !level.getBlockState(spot.below()).getValue(dev.agartha.climbing.ExpeditionRopeBlock.BOTTOM));

        // Climbing state on the rope and on a roped piton between pitches.
        BlockPos onRope = spot.below(5);
        player.moveTo(onRope.getX() + 0.5, onRope.getY(), onRope.getZ() + 0.5, 0F, 0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        out.addProperty("rope_climbable", player.onClimbable());
        if (anchors.size() > 1) {
            BlockPos mid = anchors.get(1);
            player.moveTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5, 0F, 0F);
            out.addProperty("roped_piton_climbable", player.onClimbable());
        }
        slide(player, spot, out);
        stamina(player, spot, out);

        // Breaking the top piton reels in its own pitch; the pitons below keep theirs.
        int before = player.getInventory().countItem(ROPE.asItem());
        AgarthaBlocks.IRON_PITON.get().playerWillDestroy(level, spot, level.getBlockState(spot), player);
        level.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
        out.addProperty("reeled_in_top_pitch", player.getInventory().countItem(ROPE.asItem()) - before);
        if (anchors.size() > 1) {
            BlockPos second = anchors.get(1);
            out.addProperty("second_pitch_still_hangs", level.getBlockState(second.below()).is(ROPE));
            out.addProperty("second_piton_roped_after_top_gone", level.getBlockState(second).getValue(dev.agartha.climbing.IronPitonBlock.ROPED));
        }
        player.getInventory().clearContent();

        // Clicking an occupied pitch keeps it in place. Move away and one click retrieves it.
        BlockPos last = anchors.getLast();
        int lowest = last.getY() - bottom.getY() - 1;
        BlockPos reach = bottom.above();
        player.moveTo(reach.getX() + .5, reach.getY(), reach.getZ() + .5, 0F, 0F);
        player.setOnGround(false);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(reach), Direction.WEST, reach, false);
        level.getBlockState(reach).useWithoutItem(level, player, hit);
        boolean occupiedStayed = level.getBlockState(reach).is(ROPE);
        out.addProperty("occupied_pitch_kept", occupiedStayed);
        if (!occupiedStayed) throw new IllegalStateException("occupied rope was retrieved");
        player.moveTo(bottom.getX() + .5, bottom.getY() - 3, bottom.getZ() + .5, 0F, 0F);
        level.getBlockState(reach).useWithoutItem(level, player, hit);
        boolean recovered = !level.getBlockState(last.below()).is(ROPE);
        out.addProperty("one_click_pulls_down", recovered);
        out.addProperty("pulled_down_lengths", player.getInventory().countItem(ROPE.asItem()) + "/" + lowest);
        out.addProperty("lowest_piton_stays_unroped", level.getBlockState(last).is(AgarthaBlocks.IRON_PITON.get())
                && !level.getBlockState(last).getValue(dev.agartha.climbing.IronPitonBlock.ROPED));
        if (!recovered || player.getInventory().countItem(ROPE.asItem()) != lowest)
            throw new IllegalStateException("one-click pitch recovery failed");
        if (anchors.size() > 2) {
            BlockPos second = anchors.get(1);
            player.moveTo(second.getX() + .5, second.getY() + 2, second.getZ() + 1.5, 0F, 0F);
            boolean fromAbove = Climbing.retrieve(level, second.below(), player) && !level.getBlockState(second.below()).is(ROPE);
            out.addProperty("retrieval_from_above", fromAbove);
            if (!fromAbove) throw new IllegalStateException("unoccupied pitch refused retrieval from above");
        }
        player.getInventory().clearContent();
    }

    /** Real movement: hang on the rope and let {@code travel} run. */
    private static void slide(net.minecraft.server.level.ServerPlayer player, BlockPos spot, JsonObject out) {
        {
            BlockPos start = spot.below(3);
            player.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0F, 0F);
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            player.setOnGround(false);
            double y0 = player.getY();
            // No input: held still on the rope.
            for (int t = 0; t < 20; t++) player.travel(net.minecraft.world.phys.Vec3.ZERO);
            out.addProperty("rope_no_input_moved", Math.round((y0 - player.getY()) * 100) / 100.0);
            // Sneak: slides down (with a Descender, abseils).
            y0 = player.getY();
            player.setShiftKeyDown(true);
            for (int t = 0; t < 20; t++) player.travel(net.minecraft.world.phys.Vec3.ZERO);
            out.addProperty("slide_20_ticks", Math.round((y0 - player.getY()) * 100) / 100.0);
            out.addProperty("slide_speed", Math.round(-player.getDeltaMovement().y * 1000) / 1000.0);
            player.setShiftKeyDown(false);
        }
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }

    /** Climb from low stamina until spent; recover on the ground. */
    private static void stamina(net.minecraft.server.level.ServerPlayer player, BlockPos spot, JsonObject out) {
        player.getInventory().clearContent();
        Climbing.setStamina(player, 5);
        int bareTicks = climbUntilSpent(player, spot);
        out.addProperty("rope_climb_ticks_bare", bareTicks);
        if (bareTicks >= 2000) throw new IllegalStateException("rope stamina did not deplete");
        out.addProperty("spent_rope_climbable", player.onClimbable());
        player.setOnGround(true);
        int recover = 0;
        while (!Climbing.hasStamina(player) && recover++ < 1000) Climbing.tick(player);
        out.addProperty("ground_ticks_to_recover", recover);
        for (int i = 0; i < 100; i++) Climbing.tick(player);
        out.addProperty("stamina_after_rest", Climbing.stamina(player));
    }

    private static int climbUntilSpent(net.minecraft.server.level.ServerPlayer player, BlockPos spot) {
        BlockPos start = spot.below(6);
        player.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0F, 0F);
        player.setOnGround(false);
        Climbing.tick(player);
        Climbing.tick(player);
        int ticks = 0;
        while (Climbing.hasStamina(player) && ticks < 2000) {
            player.setPos(player.getX(), player.getY() + 0.2, player.getZ());
            Climbing.tick(player);
            ticks++;
        }
        return ticks;
    }

    /** Rest to full, then hang still against the wall until the grip gives out. */
    private static int hangTicks(net.minecraft.server.level.ServerPlayer player) {
        double x = player.getX(), y = player.getY(), z = player.getZ();
        player.setOnGround(true);
        for (int i = 0; i < 60; i++) Climbing.tick(player);
        player.setOnGround(false);
        int ticks = 0;
        while (Climbing.gripsWall(player) && ticks < 2000) {
            player.moveTo(x, y, z, -90F, 0F);
            Climbing.tick(player);
            ticks++;
        }
        player.setOnGround(true);
        for (int i = 0; i < 60; i++) Climbing.tick(player);
        player.setOnGround(false);
        return ticks;
    }

    /** Two axes against packed ice: the grip, the alternating swings and how far one pull lifts. */
    private static void iceAxe(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(0, level.getMaxBuildHeight() - 20, 0);
        level.getChunk(0, 0, ChunkStatus.FULL, true);
        for (int dy = -1; dy < 6; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(base.offset(1, dy, 0), Blocks.PACKED_ICE.defaultBlockState(), 3);
        }
        var player = validationPlayer(level);
        player.getAbilities().instabuild = false;
        player.setOnGround(false);
        ItemStack axe = new ItemStack(AgarthaItems.ICE_AXE.get());
        // Against the wall on +x, facing it (east).
        player.moveTo(base.getX() + 0.65, base.getY(), base.getZ() + 0.5, -90F, 0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, axe.copy());
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        out.addProperty("grip_one_axe", Climbing.gripsWall(player));
        out.addProperty("climb_input_one_axe", Climbing.axeClimbInput(player));
        out.addProperty("hang_ticks_one_axe", hangTicks(player));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, axe.copy());
        out.addProperty("grip_offhand_axe", Climbing.gripsWall(player));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        out.addProperty("grip_no_axe", Climbing.gripsWall(player));
        player.setItemInHand(InteractionHand.MAIN_HAND, axe.copy());
        player.setItemInHand(InteractionHand.OFF_HAND, axe.copy());
        out.addProperty("grip_two_axes", Climbing.gripsWall(player));
        out.addProperty("is_ladder_now", player.onClimbable());
        out.addProperty("hang_ticks_two_axes", hangTicks(player));
        player.moveTo(base.getX() + 0.65, base.getY(), base.getZ() + 0.5, 90F, 0F);
        out.addProperty("grip_back_to_wall", Climbing.gripsWall(player));
        player.moveTo(base.getX() + 0.65, base.getY(), base.getZ() + 0.5, -90F, 0F);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get()));
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        boolean pairedWorks = Climbing.twoAxes(player) && Climbing.axeClimbInput(player)
            && Climbing.axeItemHand(player, InteractionHand.OFF_HAND) == InteractionHand.MAIN_HAND;
        out.addProperty("paired_ice_axes_fill_both_hands", pairedWorks);
        if (!pairedWorks) throw new IllegalStateException("paired Ice Axes did not fill both climbing hands");
        player.setItemInHand(InteractionHand.MAIN_HAND, axe.copy());
        player.setItemInHand(InteractionHand.OFF_HAND, axe.copy());

        player.moveTo(base.getX() + .65, base.getY(), base.getZ() + .5, -45F, 0F);
        boolean diagonal = Climbing.gripsWall(player);
        out.addProperty("grip_diagonal", diagonal);
        if (!diagonal) throw new IllegalStateException("diagonal ice grip lost");
        player.moveTo(base.getX() + .65, base.getY(), base.getZ() + .5, -90F, 0F);
        Climbing.setStamina(player, Climbing.SWING_COST - 1);
        boolean lowSwing = Climbing.trySwing(player, InteractionHand.MAIN_HAND, new Climbing.Swings(), 1000);
        out.addProperty("insufficient_stamina_swing_refused", !lowSwing);
        if (lowSwing) throw new IllegalStateException("swing accepted below the swing's stamina cost");
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
        out.addProperty("stamina_persisted_after_logout", Climbing.stamina(player));
        if (Climbing.stamina(player) != Climbing.SWING_COST - 1) throw new IllegalStateException("stamina reset on reconnect");
        Climbing.setStamina(player, Climbing.MAX_STAMINA);

        // Swings: alternate hands, with a pause between them.
        var swings = new Climbing.Swings();
        long t = 1000;
        StringBuilder seq = new StringBuilder();
        seq.append("main:").append(Climbing.trySwing(player, InteractionHand.MAIN_HAND, swings, t));
        seq.append(" off_too_soon:").append(Climbing.trySwing(player, InteractionHand.OFF_HAND, swings, t + 2));
        seq.append(" off:").append(Climbing.trySwing(player, InteractionHand.OFF_HAND, swings, t + 10));
        seq.append(" off_again:").append(Climbing.trySwing(player, InteractionHand.OFF_HAND, swings, t + 20));
        seq.append(" main:").append(Climbing.trySwing(player, InteractionHand.MAIN_HAND, swings, t + 30));
        out.addProperty("swing_sequence", seq.toString());

        // One pull: rise until the climb stops (hanging then holds it there).
        player.moveTo(base.getX() + 0.65, base.getY(), base.getZ() + 0.5, -90F, 0F);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        double y0 = player.getY();
        Climbing.trySwing(player, InteractionHand.MAIN_HAND, new Climbing.Swings(), 0);
        for (int i = 0; i < 30 && player.getDeltaMovement().y > 0; i++) player.travel(net.minecraft.world.phys.Vec3.ZERO);
        out.addProperty("one_pull_rises", Math.round((player.getY() - y0) * 100) / 100.0);

        // The server's accounting for a swing: stamina and wear.
        player.moveTo(base.getX() + 0.65, base.getY(), base.getZ() + 0.5, -90F, 0F);
        player.setOnGround(true);
        for (int i = 0; i < 60; i++) Climbing.tick(player);
        player.setOnGround(false);
        float before = Climbing.stamina(player);
        Climbing.serverSwing(player, InteractionHand.MAIN_HAND);
        out.addProperty("swing_stamina_cost", before - Climbing.stamina(player));
        out.addProperty("swing_wears_main_axe", player.getMainHandItem().getDamageValue());
        // An axe that breaks on a pull leaves the other hand able to hold on.
        ItemStack worn = new ItemStack(AgarthaItems.ICE_AXE.get());
        worn.setDamageValue(worn.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, worn);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
        Climbing.setStamina(player, Climbing.MAX_STAMINA);
        Climbing.serverSwing(player, InteractionHand.MAIN_HAND);
        boolean brokeAndHeld = player.getMainHandItem().isEmpty() && Climbing.gripsWall(player);
        out.addProperty("axe_break_preserves_offhand_grip", brokeAndHeld);
        if (!brokeAndHeld) throw new IllegalStateException("last durability swing or offhand grip failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
        // Clear all ice above the lip, then verify the upward swing receives inward motion.
        for (int dy = 1; dy < 6; dy++) level.setBlock(base.offset(1, dy, 0), Blocks.AIR.defaultBlockState(), 3);
        player.moveTo(base.getX() + .65, base.getY() + .55, base.getZ() + .5, -90F, 0F);
        player.setOnGround(false);
        player.setDeltaMovement(0, .4, 0);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
        boolean mantle = player.getDeltaMovement().x > .1;
        out.addProperty("mantle_clear_lip", mantle);
        if (!mantle) throw new IllegalStateException("mantle did not pull toward a clear ledge");


        for (int dy = -1; dy < 6; dy++) level.setBlock(base.offset(1, dy, 0), Blocks.SNOW_BLOCK.defaultBlockState(), 3);
        out.addProperty("grip_snow", Climbing.gripsWall(player));
        for (int dy = -1; dy < 6; dy++) level.setBlock(base.offset(1, dy, 0), Blocks.STONE.defaultBlockState(), 3);
        out.addProperty("grip_stone", Climbing.gripsWall(player));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }

    /** Free descent pays out from one anchor until the inventory runs out of rope. */
    private static void freeDescent(ServerLevel level, JsonObject out) {
        BlockPos anchor = new BlockPos(240, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(anchor.getX() >> 4, anchor.getZ() >> 4, ChunkStatus.FULL, true);
        for (int dy = -18; dy <= 2; dy++) {
            for (int dz = 0; dz <= 2; dz++) {
                level.setBlock(anchor.offset(0, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(anchor.offset(1, dy, dz), Blocks.PACKED_ICE.defaultBlockState(), 3);
            }
        }
        level.setBlock(anchor, AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST), 3);
        var player = validationPlayer(level);
        player.getInventory().clearContent();
        player.getAbilities().instabuild = false;
        ItemStack clip = new ItemStack(AgarthaItems.CLIMBING_CLIP.get());
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) dev.agartha.compat.CuriosCompat.equip(player, "belt", clip);
        else player.getInventory().setItem(9, clip);
        player.getInventory().setItem(10, new ItemStack(ROPE.asItem(), 16));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get()));
        Climbing.setStamina(player, Climbing.MAX_STAMINA);
        if (!Climbing.payOut(level, anchor.below(), player, new ItemStack(ROPE.asItem()), 1))
            throw new IllegalStateException("free descent anchor could not be roped");
        player.moveTo(anchor.getX() + .6, anchor.getY() - 1, anchor.getZ() + 1.5, -90F, 0F);
        player.setOnGround(false);
        dev.agartha.climbing.RopeClip.clipTo(player, anchor);

        player.moveTo(anchor.getX() + .6, anchor.getY() - 13.75, anchor.getZ() + 1.5, -90F, 0F);
        if (Climbing.onRope(player) || !Climbing.gripsWall(player))
            throw new IllegalStateException("free descent fixture is not gripping the unroped wall");
        dev.agartha.climbing.RopeClip.check(player);
        int lead = dev.agartha.climbing.RopeClip.ropeOut(player);
        if (lead != 12 || !dev.agartha.climbing.RopeClip.clipped(player)
                || player.getInventory().countItem(ROPE.asItem()) != 4)
            throw new IllegalStateException("free descent did not lead twelve lengths of rope");
        player.setDeltaMovement(0, -.2, 0);
        dev.agartha.climbing.RopeClip.simulate(player, false);
        if (player.getDeltaMovement().y > -.19)
            throw new IllegalStateException("client constrained free descent despite spare rope");
        out.addProperty("free_descent_rope_out", lead);

        // The same anchor must hold when all remaining inventory rope is removed.
        player.getInventory().setItem(10, ItemStack.EMPTY);
        dev.agartha.climbing.RopeClip.simulate(player, false);
        if (player.getDeltaMovement().y < -.15)
            throw new IllegalStateException("client failed to limit descent to the available rope");
        player.moveTo(anchor.getX() + .6, anchor.getY() - 15.6, anchor.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.check(player);
        boolean corrected = dev.agartha.climbing.RopeClip.clipped(player)
                && player.getY() >= anchor.getY() - 13.75;
        out.addProperty("server_overshoot_corrected", corrected);
        if (!corrected) throw new IllegalStateException("server failed to enforce available rope");
        dev.agartha.climbing.RopeClip.unclip(player, null);
        if (player.getInventory().countItem(ROPE.asItem()) != lead)
            throw new IllegalStateException("free descent did not return the paid-out rope");
    }

    /** Rough stone can be climbed with both hands empty, only while attached to a belay. */
    private static void roughClimbing(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(112, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(base.getX() >> 4, base.getZ() >> 4, ChunkStatus.FULL, true);
        for (int dy = -10; dy <= 10; dy++) for (int dz = -1; dz <= 2; dz++) {
            level.setBlock(base.offset(0, dy, dz), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(base.offset(1, dy, dz), Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
        var anchor = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        level.setBlock(base, anchor, 3);
        var player = validationPlayer(level);
        player.getInventory().clearContent();
        player.getAbilities().instabuild = false;
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        var clip = new ItemStack(AgarthaItems.CLIMBING_CLIP.get());
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) dev.agartha.compat.CuriosCompat.equip(player, "belt", clip);
        else player.getInventory().setItem(9, clip);
        player.getInventory().setItem(10, new ItemStack(ROPE.asItem(), 24));
        Climbing.payOut(level, base.below(), player, new ItemStack(ROPE.asItem(), 4), 4);
        player.moveTo(base.getX() + .6, base.getY() - 1, base.getZ() + 1.5, -90F, 0F);
        player.setOnGround(false);
        Climbing.setStamina(player, Climbing.MAX_STAMINA);
        boolean unclippedGrip = Climbing.gripsRoughWall(player);
        dev.agartha.climbing.RopeClip.action(player);
        boolean cobbleGrip = Climbing.gripsRoughWall(player);
        out.addProperty("hand_cobble_clipped_and_unclipped", unclippedGrip && cobbleGrip);
        if (!unclippedGrip || !cobbleGrip || !dev.agartha.climbing.RopeClip.clipped(player))
            throw new IllegalStateException("rough handhold grip failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
        boolean heldRefused = !Climbing.gripsRoughWall(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!heldRefused) throw new IllegalStateException("handhold allowed while holding an item");


        Climbing.tick(player);
        Climbing.setStamina(player, 70);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        double start = player.getY();
        var swings = new Climbing.Swings();
        for (int n = 0; n < 20; n++) {
            if ((n == 0 || n == 10) && !Climbing.trySwing(player,
                    n == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, swings, 1000 + n))
                throw new IllegalStateException("rough wall click refused");
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
            dev.agartha.climbing.RopeClip.simulate(player, false);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.RopeClip.check(player);
            Climbing.tick(player);
        }
        double rise = player.getY() - start;
        float climbCost = 70 - Climbing.stamina(player);
        out.addProperty("hand_climb_rise", rise);
        out.addProperty("hand_climb_stamina", climbCost);
        if (rise < 1) throw new IllegalStateException("rough hand climbing failed");

        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.setShiftKeyDown(true);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        start = player.getY();
        float before = Climbing.stamina(player);
        for (int n = 0; n < 20; n++) {
            if (!player.isShiftKeyDown() && Climbing.handsFree(player)) player.setDeltaMovement(0, .051, 0);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
            dev.agartha.climbing.RopeClip.simulate(player, false);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.RopeClip.check(player);
            Climbing.tick(player);
        }
        float slideCost = before - Climbing.stamina(player);
        out.addProperty("hand_slide_drop", start - player.getY());
        out.addProperty("hand_slide_stamina", slideCost);
        if (start - player.getY() < .5 || Math.abs(slideCost - 20 * Climbing.HAND_SLIDE_COST) > .25)
            throw new IllegalStateException("rough hand slide failed");
        player.setShiftKeyDown(false);

        // One hand on the rock, the other holding a piton: hold on (no climbing up, three times the
        // drain), screw the piton in beside you, then clip the rope through it and feed rope in.
        var pitonItem = (dev.agartha.climbing.IronPitonItem) AgarthaBlocks.IRON_PITON.get().asItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(pitonItem, 2));
        boolean pitonGrip = Climbing.gripsRoughWall(player);
        Climbing.tick(player);
        Climbing.setStamina(player, 70);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        // 1.21.1 sends upward movement rather than a separate jump input packet.
        double holdStart = player.getY();
        for (int n = 0; n < 20; n++) {
            if (!player.isShiftKeyDown() && Climbing.handsFree(player)) player.setDeltaMovement(0, .051, 0);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
            dev.agartha.climbing.RopeClip.simulate(player, true);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.RopeClip.check(player);
            Climbing.tick(player);
        }
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        double holdRise = player.getY() - holdStart;
        float holdCost = 70 - Climbing.stamina(player);
        BlockPos wall = BlockPos.containing(player.getX(), player.getY() + 0.2, player.getZ()).east();
        BlockPos set = wall.west();
        var wallHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(wall).add(-.5, 0, 0), Direction.WEST, wall, false);
        pitonItem.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, wallHit));
        pitonItem.finishUsingItem(player.getMainHandItem(), level, player);
        player.stopUsingItem();
        boolean pitonSet = level.getBlockState(set).is(AgarthaBlocks.IRON_PITON.get());
        boolean gripAfterSet = Climbing.gripsRoughWall(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ROPE.asItem(), 6));
        boolean ropeGrip = Climbing.gripsRoughWall(player);
        var ropeHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(set), Direction.WEST, set, false);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, ropeHit);
        boolean clippedThrough = dev.agartha.climbing.RopeClip.anchors(player).contains(set);
        boolean fed = level.getBlockState(set.below()).is(ROPE);
        out.addProperty("hand_gear_hold", String.format(java.util.Locale.ROOT,
                "grip_with_piton=%s jump_rise=%.2f cost=%.2f piton_set=%s grip_after=%s grip_with_rope=%s clipped_through=%s rope_fed=%s",
                pitonGrip, holdRise, holdCost, pitonSet, gripAfterSet, ropeGrip, clippedThrough, fed));
        if (!pitonGrip || holdRise > 0.1 || Math.abs(holdCost - 20 * Climbing.HANG_COST * Climbing.ONE_AXE_FACTOR) > .3
                || !pitonSet || !ropeGrip || !clippedThrough || !fed)
            throw new IllegalStateException("one-handed rock hold with gear failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (BlockPos at = set.below(); level.getBlockState(at).is(ROPE); at = at.below()) level.removeBlock(at, false);
        level.removeBlock(set, false);
        dev.agartha.climbing.RopeClip.check(player);

        // Replace the face beside the climber with deepslate, then smooth stone.
        for (int dy = -4; dy <= 4; dy++)
            level.setBlock(base.offset(1, dy, 1), Blocks.DEEPSLATE.defaultBlockState(), 3);
        boolean deepslate = Climbing.gripsRoughWall(player);
        for (int dy = -4; dy <= 4; dy++)
            level.setBlock(base.offset(1, dy, 1), Blocks.STONE.defaultBlockState(), 3);
        boolean smoothRefused = !Climbing.gripsRoughWall(player);
        out.addProperty("hand_deepslate", deepslate);
        out.addProperty("hand_smooth_stone_refused", smoothRefused);
        if (!deepslate || !smoothRefused) throw new IllegalStateException("rough surface tag mismatch");
        dev.agartha.climbing.RopeClip.unclip(player, null);
        player.getInventory().clearContent();
    }

    /** The Climbing Clip on a test wall in the sky: clip in, a lead fall and a fixed-line fall are
     *  caught, hauling back up, rope running on through a piton, arm's reach, a lost anchor. */
    private static void clip(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(16, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(1, 0, ChunkStatus.FULL, true);
        for (int dy = -24; dy < 20; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 2; dz++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
            }
            for (int dz = -1; dz <= 2; dz++) level.setBlock(base.offset(1, dy, dz), Blocks.PACKED_ICE.defaultBlockState(), 3);
        }
        // Pitons stick out of the wall on +x, so they face west.
        BlockState piton = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        BlockPos p1 = base;
        level.setBlock(p1, piton, 3);
        var player = validationPlayer(level);
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        ItemStack coil = new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 64);
        Climbing.payOut(level, p1.below(), player, coil, 10);

        // Rope runs on through a piton set under its end: no end knot, and the piton is threaded.
        BlockPos p3 = p1.below(9);
        level.setBlock(p3, piton, 3);
        level.setBlock(p3, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(level.getBlockState(p3), level, p3), 3);
        Climbing.payOut(level, p3.below(), player, coil, 3);
        BlockState lastAbove = level.getBlockState(p3.above());
        BlockState p3State = level.getBlockState(p3);
        out.addProperty("rope_into_piton_no_knot", lastAbove.is(AgarthaBlocks.EXPEDITION_ROPE.get())
                && !lastAbove.getValue(dev.agartha.climbing.ExpeditionRopeBlock.BOTTOM));
        out.addProperty("piton_through_and_roped", p3State.getValue(dev.agartha.climbing.IronPitonBlock.THROUGH)
                && p3State.getValue(dev.agartha.climbing.IronPitonBlock.ROPED));

        // Clip in beside the fixed line (in the free column next to it), 40 rope in the pack.
        var RC = new Object() {
            int rope() { return player.getInventory().countItem(AgarthaBlocks.EXPEDITION_ROPE.get().asItem()); }
        };
        boolean curios = net.neoforged.fml.ModList.get().isLoaded("curios");
        ItemStack clip = new ItemStack(AgarthaItems.CLIMBING_CLIP.get());
        String equipped = curios ? dev.agartha.compat.CuriosCompat.equip(player, "belt", clip) : "";
        if (!curios) player.getInventory().setItem(9, clip);
        player.getInventory().add(new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 40));
        out.addProperty("clip_equip", equipped.isEmpty() ? "ok" : equipped);
        // Beside the rope but out of reach of any piton: nothing to clip into.
        player.moveTo(p1.getX() + 0.5, p1.getY() - 5, p1.getZ() + 1.5, -90F, 0F);
        player.setOnGround(true);
        dev.agartha.climbing.RopeClip.action(player);
        out.addProperty("clip_rope_without_piton_refused", !dev.agartha.climbing.RopeClip.clipped(player));
        // At the piton: clipped into it.
        player.moveTo(p1.getX() + 0.5, p1.getY() - 1, p1.getZ() + 1.5, -90F, 0F);
        boolean taken = dev.agartha.climbing.RopeClip.action(player);
        out.addProperty("clip_in", taken && dev.agartha.climbing.RopeClip.anchors(player).equals(java.util.List.of(p1)));
        var other = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ClimbPartner"));
        boolean occupied = dev.agartha.climbing.RopeClip.occupied(level, p1, other);
        out.addProperty("other_climber_anchor_protected", occupied);
        if (!occupied) throw new IllegalStateException("partner's occupied anchor was not protected");
        Climbing.retrieve(level, p1.below(3), other);
        Climbing.retrieve(level, p1.below(3), player);
        boolean clippedLineStayed = level.getBlockState(p1.below(3)).is(ROPE);
        out.addProperty("clipped_line_retrieval_refused", clippedLineStayed);
        if (!clippedLineStayed) throw new IllegalStateException("clipped rope was retrieved");


        out.addProperty("rope_out_beside_fixed_line", dev.agartha.climbing.RopeClip.ropeOut(player));
        // Down the fixed line, 8 below the piton: the rope out is counted from the piton, straight down too.
        player.moveTo(p1.getX() + 0.5, p1.getY() - 8, p1.getZ() + 0.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.check(player);
        out.addProperty("rope_out_8_down_fixed_line", dev.agartha.climbing.RopeClip.ropeOut(player));
        player.moveTo(p1.getX() + 0.5, p1.getY() - 1, p1.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.check(player);
        // Down the roped line past the next piton (p3, under the first pitch), the clip passes to it; back up
        // (still below p1) p3 is still the last passed; on up past p1 again, p1.
        StringBuilder passes = new StringBuilder();
        for (double feet : new double[] {p1.getY() - 5, p3.getY() - 2.5, p1.getY() - 5, p1.getY() + 0.5}) {
            player.moveTo(p1.getX() + 0.5, feet, p1.getZ() + 1.5, -90F, 0F);
            dev.agartha.climbing.RopeClip.check(player);
            BlockPos holding = dev.agartha.climbing.RopeClip.activeAnchor(player);
            passes.append(holding.equals(p1) ? "p1 " : holding.equals(p3) ? "p3 " : holding + " ");
        }
        out.addProperty("clip_passes_down_and_up", passes.toString().trim());
        out.addProperty("rope_out_after_passing", dev.agartha.climbing.RopeClip.ropeOut(player));
        // Back where the reach checks below expect the feet (p1 - 5); that passes p1 no further.
        player.moveTo(p1.getX() + 0.5, p1.getY() - 5, p1.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.check(player);

        out.addProperty("piton_reach_near", dev.agartha.climbing.IronPitonBlock.withinReach(player, p1.below(4)));
        out.addProperty("piton_reach_far", dev.agartha.climbing.IronPitonBlock.withinReach(player, p1.below(4).north(3)));
        // Feet at p1-5 in the column beside the pitons: the block under the feet is in reach, one
        // a block out from the body or above the head is not.
        out.addProperty("piton_reach_under_feet", dev.agartha.climbing.IronPitonBlock.withinReach(player, p1.below(6).south()));
        out.addProperty("piton_reach_one_out", dev.agartha.climbing.IronPitonBlock.withinReach(player, p1.below(4).south(3)));
        out.addProperty("piton_reach_over_head", dev.agartha.climbing.IronPitonBlock.withinReach(player, p1.below(1).south()));

        // Fixed line: the clip locks where the fall begins, and only the slack pays out.
        out.addProperty("fixed_line_fall_drop", -fall(player, p1.getY() - 3.0, p1.getZ() + 1.5, p1, false) - 3.0);

        // Arms give out on the fixed line, clipped in: caught after the stretch, not down the whole rope.
        dev.agartha.climbing.Climbing.setStamina(player, 0);
        out.addProperty("spent_on_fixed_line_drop", -fall(player, p1.getY() - 5.0, p1.getZ() + 0.5, p1, false) - 5.0);
        out.addProperty("spent_hanging", dev.agartha.climbing.RopeClip.hanging(player));
        // A caught harness supports a slow rest without a brake, capped at HARNESS_REST_CAP.
        float spentBefore = Climbing.stamina(player);
        for (int i = 0; i < 40; i++) {
            dev.agartha.climbing.RopeClip.simulate(player, false);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.RopeClip.check(player);
            Climbing.tick(player);
        }
        float noBrakeGain = Climbing.stamina(player) - spentBefore;
        out.addProperty("spent_no_brake_40_ticks_gain", noBrakeGain);
        if (noBrakeGain <= 0 || Climbing.stamina(player) > Climbing.HARNESS_REST_CAP)
            throw new IllegalStateException("harness rest did not recover within its cap");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaItems.ROPE_BRAKE.get()));
        double restY = player.getY(), restMoved = 0;
        for (int i = 0; i < 100; i++) {
            double before = player.getY();
            dev.agartha.climbing.RopeClip.simulate(player, false);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.RopeClip.check(player);
            Climbing.tick(player);
            restMoved = Math.max(restMoved, Math.abs(player.getY() - before));
        }
        out.addProperty("spent_rest_100_ticks", String.format(java.util.Locale.ROOT,
                "stamina=%.1f grip_back=%s most_moved_a_tick=%.3f", Climbing.stamina(player), Climbing.hasStamina(player), restMoved));
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        if (Climbing.stamina(player) < 10) throw new IllegalStateException("Rope Brake did not rest the climber");
        // Still on the fixed line itself: drains without the brake, rests with it.
        {
            StringBuilder line = new StringBuilder();
            for (boolean brake : new boolean[] {false, true}) {
                player.setItemInHand(InteractionHand.OFF_HAND, brake ? new ItemStack(AgarthaItems.ROPE_BRAKE.get()) : ItemStack.EMPTY);
                player.moveTo(p1.getX() + 0.5, p1.getY() - 4, p1.getZ() + 0.5, -90F, 0F);
                player.setOnGround(false);
                player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                Climbing.setStamina(player, 20);
                for (int i = 0; i < 20; i++) {
                    dev.agartha.climbing.RopeClip.simulate(player, false);
                    player.travel(net.minecraft.world.phys.Vec3.ZERO);
                    dev.agartha.climbing.RopeClip.check(player);
                    Climbing.tick(player);
                }
                float change = Climbing.stamina(player) - 20;
                line.append(brake ? " brake " : "no_brake ").append(String.format(java.util.Locale.ROOT, "%+.1f", change));
                if (brake ? change <= 0 : change >= 0) throw new IllegalStateException("rope rest with brake=" + brake + ": " + change);
            }
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            out.addProperty("rope_still_20_ticks", line.toString());
            Climbing.setStamina(player, 0);
        }
        dev.agartha.climbing.Climbing.setStamina(player, dev.agartha.climbing.Climbing.MAX_STAMINA);

        // Leading up the wall above the first piton: rope is led out of the pack.
        player.moveTo(p1.getX() + 0.5, p1.getY() + 5, p1.getZ() + 1.5, -90F, 0F);
        player.setOnGround(true);
        dev.agartha.climbing.RopeClip.check(player);
        out.addProperty("lead_rope_out_5_above", dev.agartha.climbing.RopeClip.ropeOut(player));
        BlockPos p2 = p1.above(6).south(2);
        level.setBlock(p2, piton, 3);
        // Set, the piton is not on the rope yet; rope used on it clips the rope through.
        boolean notYet = !dev.agartha.climbing.RopeClip.anchors(player).contains(p2);
        player.moveTo(p2.getX() + 0.5, p2.getY() - 1, p2.getZ() + 0.5 - 1, -90F, 0F);
        ItemStack mainHeld = player.getMainHandItem().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 4));
        var ropeHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p2), Direction.WEST, p2, false);
        // Sneaking skips the block's own use. The rope item's use must attach and pay out in one click.
        player.setShiftKeyDown(true);
        var used = player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, ropeHit));
        player.setShiftKeyDown(false);
        boolean oneClick = notYet && used.consumesAction() && level.getBlockState(p2.below()).is(ROPE)
                && dev.agartha.climbing.RopeClip.anchors(player).contains(p2);
        out.addProperty("piton_single_click_clips_and_ropes", oneClick);
        if (!oneClick) throw new IllegalStateException("piton did not clip and place rope in one click");
        // Clear this fixture's fixed rope for the subsequent independent free lead-fall check.
        BlockPos bottom = p2.below();
        while (level.getBlockState(bottom.below()).is(ROPE)) bottom = bottom.below();
        for (BlockPos at = bottom; at.getY() < p2.getY(); at = at.above()) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, mainHeld);
        player.moveTo(p1.getX() + 0.5, p1.getY() + 5, p1.getZ() + 1.5, -90F, 0F);
        out.addProperty("clipped_through", dev.agartha.climbing.RopeClip.anchors(player).toString());
        out.addProperty("rope_fixed_between_pitons", dev.agartha.climbing.RopeClip.chainRope(player));
        player.moveTo(p2.getX() + 0.5, p2.getY() + 4, p2.getZ() + 0.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.check(player);
        out.addProperty("lead_rope_out_4_above_p2", dev.agartha.climbing.RopeClip.ropeOut(player));
        out.addProperty("rope_in_pack_leading", RC.rope());
        // Going up off the wall (a swing's kick, a jump) above the piton: the rope leads out, no pull back.
        player.setOnGround(false);
        player.setDeltaMovement(0, 0.4, 0);
        dev.agartha.climbing.RopeClip.simulate(player, false);
        out.addProperty("rising_above_piton_vy", player.getDeltaMovement().y);

        // The lead fall: about as far below the piton as the climber was above it, plus the stretch.
        out.addProperty("lead_fall_feet_vs_p2", fall(player, p2.getY() + 4.0, p2.getZ() + 0.5, p2, true));
        // (A fake player takes no damage: report the fall and what the catch would deal.)
        out.addProperty("lead_fall_distance", Math.round(LAST_FALL * 100) / 100.0);
        out.addProperty("lead_fall_catch_damage", dev.agartha.climbing.RopeClip.catchDamage(LAST_FALL));
        out.addProperty("fall_distance_after_catch", player.fallDistance);
        out.addProperty("hanging_after_catch", dev.agartha.climbing.RopeClip.hanging(player));

        // Hanging: holding jump hauls up the rope, and the rope comes back into the pack.
        double hung = player.getY();
        int ropeBefore = RC.rope();
        int outBefore = dev.agartha.climbing.RopeClip.ropeOut(player);
        for (int i = 0; i < 20; i++) {
            dev.agartha.climbing.RopeClip.simulate(player, true);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.RopeClip.check(player);
        }
        out.addProperty("prusik_20_ticks", Math.round((player.getY() - hung) * 100) / 100.0);
        out.addProperty("prusik_rope_back", RC.rope() - ropeBefore);
        out.addProperty("prusik_rope_out", outBefore + " -> " + dev.agartha.climbing.RopeClip.ropeOut(player));

        // Out of rope: no farther than the rope out reaches.
        int stash = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack st = player.getInventory().getItem(slot);
            if (st.is(AgarthaBlocks.EXPEDITION_ROPE.get().asItem())) { stash += st.getCount(); st.setCount(0); }
        }
        player.moveTo(p2.getX() + 0.5, p2.getY() - 0.9, p2.getZ() + 0.5, -90F, 0F);
        player.setOnGround(true);
        dev.agartha.climbing.RopeClip.check(player);
        int outNow = dev.agartha.climbing.RopeClip.ropeOut(player);
        // At the end of the rope out (plus the stretch), walking on away.
        player.moveTo(p2.getX() + 0.5, p2.getY() - 0.9, p2.getZ() + 0.5 + outNow + dev.agartha.climbing.RopeClip.SLACK + 0.3, -90F, 0F);
        player.setDeltaMovement(0, 0, 0.3);
        dev.agartha.climbing.RopeClip.simulate(player, false);
        out.addProperty("out_of_rope_holds", player.getDeltaMovement().z <= 0.0);
        player.getInventory().add(new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), stash));

        // Return to the fixed line after this out-of-rope test.
        dev.agartha.climbing.RopeClip.unclip(player, null);
        player.moveTo(p1.getX() + .5, p1.getY() - 1, p1.getZ() + 1.5, -90F, 0F);
        player.setOnGround(true);
        dev.agartha.climbing.RopeClip.action(player);
        dev.agartha.climbing.RopeClip.check(player);

        // Free-climbing the ice clipped in (an axe in each hand, off the rope): sneak stops on the axes
        // and rests, where unclipped it slides down on the picks.
        {
            ItemStack mainBefore = player.getMainHandItem().copy(), offBefore = player.getOffhandItem().copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
            player.moveTo(p1.getX() + 0.5, p1.getY() - 1, p1.getZ() + 1.5, -90F, 0F);
            player.setOnGround(true);
            dev.agartha.climbing.RopeClip.check(player);
            dev.agartha.climbing.RopeClip.simulate(player, false);
            Climbing.tick(player);
            player.setOnGround(false);
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            dev.agartha.climbing.Climbing.setStamina(player, 50);
            double startY = player.getY();
            boolean gripped = Climbing.gripsWall(player);
            for (int i = 0; i < 40; i++) {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
                dev.agartha.climbing.RopeClip.simulate(player, false);
                player.travel(net.minecraft.world.phys.Vec3.ZERO);
                dev.agartha.climbing.RopeClip.check(player);
                Climbing.tick(player);
            }
            out.addProperty("clipped_rest_anchor", String.valueOf(dev.agartha.climbing.RopeClip.activeAnchor(player)));
            out.addProperty("clipped_rest_stamina", Climbing.stamina(player));
            out.addProperty("clipped_rest_position", player.position().toString());
            // On the axes there is no hand for a Rope Brake: holding still there is tiring, not a rest.
            if (!dev.agartha.climbing.RopeClip.clipped(player) || Climbing.stamina(player) >= 50)
                throw new IllegalStateException("clipped climber rested on the axes");
            out.addProperty("clipped_axe_no_rest", String.format(java.util.Locale.ROOT, "gripped=%s moved=%.2f stamina 50->%.1f",
                    gripped, player.getY() - startY, Climbing.stamina(player)));
            player.setItemInHand(InteractionHand.MAIN_HAND, mainBefore);
            player.setItemInHand(InteractionHand.OFF_HAND, offBefore);
            dev.agartha.climbing.Climbing.setStamina(player, dev.agartha.climbing.Climbing.MAX_STAMINA);
        }
        // Logging out and in again (or the world closing and opening): still clipped in, as before.
        {
            String before = dev.agartha.climbing.RopeClip.anchors(player) + " active " + dev.agartha.climbing.RopeClip.activeAnchor(player)
                    + " out " + dev.agartha.climbing.RopeClip.ropeOut(player) + " fixed " + dev.agartha.climbing.RopeClip.chainRope(player)
                    + " pack " + RC.rope();
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
            boolean goneWhileOut = !dev.agartha.climbing.RopeClip.clipped(player);
            // As the save would: the player's data written out and read back.
            net.minecraft.nbt.CompoundTag copy = player.getPersistentData().copy();
            for (String key : java.util.List.copyOf(player.getPersistentData().getAllKeys())) player.getPersistentData().remove(key);
            player.getPersistentData().merge(copy);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
            String after = dev.agartha.climbing.RopeClip.anchors(player) + " active " + dev.agartha.climbing.RopeClip.activeAnchor(player)
                    + " out " + dev.agartha.climbing.RopeClip.ropeOut(player) + " fixed " + dev.agartha.climbing.RopeClip.chainRope(player)
                    + " pack " + RC.rope();
            out.addProperty("clip_kept_over_relog", goneWhileOut && before.equals(after));
            if (!before.equals(after)) out.addProperty("clip_relog_diff", before + " | " + after);
        }

        // Unclipping pulls all the rope back: the pack has its 40 again.
        player.moveTo(p1.getX() + 0.5, p2.getY() + 1, p1.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.action(player);
        out.addProperty("unclipped_rope_back", !dev.agartha.climbing.RopeClip.clipped(player) ? RC.rope() : -1);

        // Unclipped on the ice with two axes: no input hangs still (no rest); sneak slides down on the picks.
        {
            ItemStack mainBefore = player.getMainHandItem().copy(), offBefore = player.getOffhandItem().copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
            StringBuilder axeKeys = new StringBuilder();
            for (String key : new String[] {"none", "sneak"}) {
                player.moveTo(p1.getX() + 0.5, p1.getY() - 4, p1.getZ() + 1.5, -90F, 0F);
                player.setOnGround(false);
                player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                dev.agartha.climbing.Climbing.setStamina(player, dev.agartha.climbing.Climbing.MAX_STAMINA);
                boolean sneak = key.equals("sneak");
                player.setShiftKeyDown(sneak);
                double startY = player.getY(), startX = player.getX();
                for (int i = 0; i < 20; i++) {
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
                    player.travel(net.minecraft.world.phys.Vec3.ZERO);
                    Climbing.tick(player);
                }
                axeKeys.append(String.format(java.util.Locale.ROOT, "%s: down %.2f off wall %.2f grip %s; ", key,
                        startY - player.getY(), startX - player.getX(), Climbing.gripsWall(player)));
            }
            player.setShiftKeyDown(false);
            out.addProperty("axe_keys_unclipped", axeKeys.toString().trim());
            player.setItemInHand(InteractionHand.MAIN_HAND, mainBefore);
            player.setItemInHand(InteractionHand.OFF_HAND, offBefore);
        }

        // A deliberate descent consumes strength on both a fixed belay and an unprotected ice wall.
        {
            ItemStack mainBefore = player.getMainHandItem().copy(), offBefore = player.getOffhandItem().copy();
            // Keep an independent coil in the pack: replacing the selected tool slot must
            // not remove the test climber's spare rope.
            ItemStack packBefore = player.getInventory().getItem(10).copy();
            player.getInventory().setItem(10, new ItemStack(ROPE.asItem(), 20));
            for (boolean clipped : new boolean[]{false, true}) {
                for (int axes : new int[]{1, 2}) {
                    dev.agartha.climbing.RopeClip.unclip(player, null);
                    player.moveTo(p1.getX() + .5, p1.getY() - 1, p1.getZ() + 1.5, -90F, 0F);
                    player.setOnGround(true);
                    player.setShiftKeyDown(false);
                    player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    if (clipped) dev.agartha.climbing.RopeClip.clipTo(player, p1);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
                    player.setItemInHand(InteractionHand.OFF_HAND, axes == 2 ? new ItemStack(AgarthaItems.ICE_AXE.get()) : ItemStack.EMPTY);
                    Climbing.tick(player);
                    Climbing.setStamina(player, 50);
                    player.setOnGround(false);
                    player.setShiftKeyDown(true);
                    double startY = player.getY();
                    for (int tick = 0; tick < 20; tick++) {
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
                        if (clipped) dev.agartha.climbing.RopeClip.simulate(player, false);
                        player.travel(net.minecraft.world.phys.Vec3.ZERO);
                        if (clipped) dev.agartha.climbing.RopeClip.check(player);
                        Climbing.tick(player);
                    }
                    float spent = 50 - Climbing.stamina(player);
                    out.addProperty("axe_slide_" + (clipped ? "clipped" : "unclipped") + "_" + axes,
                            String.format(java.util.Locale.ROOT, "down %.2f stamina spent %.2f", startY - player.getY(), spent));
                    if (startY - player.getY() < .5 || Math.abs(spent - 20 * Climbing.SLIDE_COST * (axes == 1 ? Climbing.ONE_AXE_FACTOR : 1)) > .1
                            || clipped && !dev.agartha.climbing.RopeClip.clipped(player))
                        throw new IllegalStateException("axe slide stamina incorrect: " + spent + ", clipped=" + clipped + ", axes=" + axes);
                    player.setShiftKeyDown(false);
                }
            }
            dev.agartha.climbing.RopeClip.unclip(player, null);
            player.getInventory().setItem(10, packBefore);
            player.setItemInHand(InteractionHand.MAIN_HAND, mainBefore);
            player.setItemInHand(InteractionHand.OFF_HAND, offBefore);
            Climbing.setStamina(player, Climbing.MAX_STAMINA);
        }

        // On the fixed line beside the ice wall with an axe in hand, walking forward into the wall: held,
        // not carried up it (only jump climbs); with jump it climbs.
        {
            ItemStack mainBefore = player.getMainHandItem().copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
            player.moveTo(p1.getX() + 0.5, p1.getY() - 5, p1.getZ() + 0.5, -90F, 0F);
            player.setOnGround(false);
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            double startY = player.getY();
            for (int i = 0; i < 20; i++) {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
                player.travel(new net.minecraft.world.phys.Vec3(0, 0, 1));
                Climbing.tick(player);
            }
            double forward = player.getY() - startY;
            startY = player.getY();
            player.setJumping(true);
            for (int i = 0; i < 10; i++) player.travel(net.minecraft.world.phys.Vec3.ZERO);
            player.setJumping(false);
            out.addProperty("rope_forward_vs_jump", String.format(java.util.Locale.ROOT, "forward %.2f jump %.2f",
                    forward, player.getY() - startY));
            player.setItemInHand(InteractionHand.MAIN_HAND, mainBefore);
        }

        // Pulled far away (a teleport): the rope pulls free.
        player.moveTo(p1.getX() + 0.5, p1.getY() - 1, p1.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.action(player);
        player.moveTo(p1.getX() + 0.5, p1.getY() + 120, p1.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.check(player);
        out.addProperty("unclipped_torn_free", !dev.agartha.climbing.RopeClip.clipped(player));

        // Anchor taken away: unclipped.
        player.moveTo(p1.getX() + 0.5, p1.getY() - 1, p1.getZ() + 1.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.action(player);
        boolean back = dev.agartha.climbing.RopeClip.clipped(player);
        level.setBlock(p2, Blocks.AIR.defaultBlockState(), 3);
        for (BlockPos pos = p1; pos.getY() > p1.getY() - 16; pos = pos.below()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        dev.agartha.climbing.RopeClip.check(player);
        out.addProperty("unclipped_anchor_gone", back && !dev.agartha.climbing.RopeClip.clipped(player));
        // The physical piton can remain after an expedition reels away its rope.
        player.setOnGround(true);
        var fixed = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST)
                .setValue(dev.agartha.climbing.IronPitonBlock.ROPED, true);
        level.setBlock(p1, fixed, 3);
        level.setBlock(p1.below(), Climbing.ropeBlock().defaultBlockState(), 3);
        player.moveTo(p1.getX() + .5, p1.getY(), p1.getZ() + .5, -90F, 0F);
        dev.agartha.climbing.RopeClip.clipTo(player, p1);
        level.setBlock(p1.below(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(p1, fixed.setValue(dev.agartha.climbing.IronPitonBlock.ROPED, false)
                .setValue(dev.agartha.climbing.IronPitonBlock.THROUGH, false), 3);
        dev.agartha.climbing.RopeClip.check(player);
        boolean lostRope = !dev.agartha.climbing.RopeClip.clipped(player);
        out.addProperty("unclipped_empty_fixed_anchor", lostRope);
        if (!lostRope) throw new IllegalStateException("empty fixed anchor remained clipped");


        // Screwing a piton in (off hand: the clip is in the main-hand slot): a hold, not a click; let go early and nothing is set; out of reach, nothing starts.
        BlockPos wallAt = base.offset(1, 12, 0), turnAt = base.offset(0, 12, 0);
        player.moveTo(base.getX() + 0.5, base.getY() + 11, base.getZ() - 0.5, -90F, 0F);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaBlocks.IRON_PITON.get().asItem(), 4));
        var pitonItem = (dev.agartha.climbing.IronPitonItem) AgarthaBlocks.IRON_PITON.get().asItem();
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(wallAt).add(-0.5, 0, 0),
                Direction.WEST, wallAt, false);
        var started = pitonItem.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.OFF_HAND, hit));
        out.addProperty("piton_screw_starts", started + " using=" + player.isUsingItem()
                + " at=" + turnAt.equals(dev.agartha.climbing.IronPitonItem.turningAt(player)));
        out.addProperty("piton_not_set_before_turned", level.getBlockState(turnAt).isAir());
        pitonItem.finishUsingItem(player.getOffhandItem(), level, player);
        player.stopUsingItem();
        out.addProperty("piton_set_after_turned", level.getBlockState(turnAt).is(AgarthaBlocks.IRON_PITON.get())
                && player.getOffhandItem().getCount() == 3);
        BlockPos wallBelow = wallAt.below(), turnBelow = turnAt.below();
        hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(wallBelow).add(-0.5, 0, 0),
                Direction.WEST, wallBelow, false);
        pitonItem.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.OFF_HAND, hit));
        pitonItem.releaseUsing(player.getOffhandItem(), level, player, 8);
        player.stopUsingItem();
        out.addProperty("piton_let_go_early_not_set", level.getBlockState(turnBelow).isAir()
                && dev.agartha.climbing.IronPitonItem.turningAt(player) == null);
        BlockPos wallHigh = wallAt.above(4);
        hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(wallHigh).add(-0.5, 0, 0),
                Direction.WEST, wallHigh, false);
        out.addProperty("piton_out_of_reach", pitonItem.useOn(new net.minecraft.world.item.context.UseOnContext(
                player, InteractionHand.OFF_HAND, hit)).toString());
        out.addProperty("piton_pull_out_strength", AgarthaBlocks.IRON_PITON.get().defaultDestroyTime());
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        // A piton with no rope in it (the one just screwed in): nothing to clip into.
        player.moveTo(turnAt.getX() + 0.5, turnAt.getY() - 0.5, turnAt.getZ() - 0.5, -90F, 0F);
        dev.agartha.climbing.RopeClip.action(player);
        out.addProperty("clip_empty_piton_refused", !dev.agartha.climbing.RopeClip.clipped(player));

        // Action key with nothing in reach: taken, says why. Without a clip it passes on.
        player.moveTo(p1.getX() + 0.5, p1.getY() + 15, p1.getZ() + 1.5, -90F, 0F);
        out.addProperty("clip_nothing_in_reach_taken", dev.agartha.climbing.RopeClip.action(player));
        player.getInventory().clearContent();
        out.addProperty("no_clip_passes_key_on", !dev.agartha.climbing.RopeClip.action(player));
    }

    /** Drops the player from feet height {@code y} beside the wall (on the ground at the start if
     *  {@code fromGround}, so the rope out is led first) and returns where their feet come to rest,
     *  relative to {@code ref}'s height. */
    /** The farthest the last {@link #fall} went before the rope caught it (height lost: a server
     *  player's fall distance comes from its client's movement, which a fake player has none of). */
    private static double LAST_FALL;

    private static double fall(net.minecraft.server.level.ServerPlayer player, double y, double z, BlockPos ref, boolean fromGround) {
        player.moveTo(ref.getX() + 0.5, y, z, -90F, 0F);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.resetFallDistance();
        // A tick standing first: any rope lock from before is let go (and, from the ground, rope led out).
        player.setOnGround(true);
        dev.agartha.climbing.RopeClip.check(player);
        dev.agartha.climbing.RopeClip.simulate(player, false);
        player.setOnGround(false);
        LAST_FALL = 0;
        double last = Double.NaN;
        int still = 0;
        for (int i = 0; i < 300 && still < 15; i++) {
            dev.agartha.climbing.RopeClip.simulate(player, false);
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            LAST_FALL = Math.max(LAST_FALL, y - player.getY());
            dev.agartha.climbing.RopeClip.check(player);
            // Swung onto rope: caught, and holding it now.
            if (dev.agartha.climbing.Climbing.onRope(player) && dev.agartha.climbing.Climbing.hasStamina(player)) break;
            still = Math.abs(player.getY() - last) < 0.01 ? still + 1 : 0;
            last = player.getY();
        }
        return Math.round((player.getY() - ref.getY()) * 100) / 100.0;
    }

    /** A junction: one turned piton with a traverse each way, rope hanging below it and rope coming
     *  down into it from above; hanging along the traverse, climbing through, jumping up from under it. */
    /** Exercise real fall arrest on weak and strong supports, with and without backup protection. */
    private static void anchorFailure(ServerLevel level, JsonObject out) {
        BlockPos origin = new BlockPos(176, level.getMaxBuildHeight() - 42, 0);
        var player = validationPlayer(level);
        var rope = AgarthaBlocks.EXPEDITION_ROPE.get().asItem();
        var piton = AgarthaBlocks.IRON_PITON.get();
        var state = piton.defaultBlockState().setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        for (int z = -2; z <= 9; z++) for (int y = -25; y <= 10; y++) {
            level.setBlock(origin.offset(0, y, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(origin.offset(1, y, z), Blocks.DEEPSLATE.defaultBlockState(), 3);
        }
        player.getInventory().clearContent();
        player.getAbilities().instabuild = false;
        // Rope in the pack and a stick in hand: nothing to catch the (rough) wall with.
        player.getInventory().setItem(20, new ItemStack(rope, 64));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            dev.agartha.compat.CuriosCompat.equip(player, "belt", new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
        } else player.getInventory().setItem(9, new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
        Climbing.setStamina(player, Climbing.MAX_STAMINA);
        for (int scenario = 0; scenario < 3; scenario++) {
            BlockPos weak = origin.south(scenario * 3);
            BlockPos backup = weak.south(2);
            level.setBlock(weak.east(), (scenario == 2 ? Blocks.DEEPSLATE : Blocks.DIRT).defaultBlockState(), 3);
            level.setBlock(weak, state, 3);
            level.setBlock(backup, state, 3);
            Climbing.payOut(level, backup.below(), player, new ItemStack(rope, 1), 1);
            player.moveTo(backup.getX() + .5, backup.getY() - .9, backup.getZ() + .5, -90F, 0F);
            player.setOnGround(true);
            if (scenario == 1) {
                dev.agartha.climbing.RopeClip.clipTo(player, backup);
                player.moveTo(weak.getX() + .5, weak.getY() - .9, weak.getZ() + .5, -90F, 0F);
                dev.agartha.climbing.RopeClip.check(player);
                dev.agartha.climbing.RopeClip.pitonPlaced(player, weak);
            } else {
                Climbing.payOut(level, weak.below(), player, new ItemStack(rope, 1), 1);
                player.moveTo(weak.getX() + .5, weak.getY() - .9, weak.getZ() + .5, -90F, 0F);
                dev.agartha.climbing.RopeClip.clipTo(player, weak);
            }
            // Drop beside the fixed line, with no axe or rope to catch by hand.
            player.moveTo(weak.getX() + .5, weak.getY() + 5, weak.getZ() + 1.5, -90F, 0F);
            player.setOnGround(true);
            dev.agartha.climbing.RopeClip.check(player);
            player.setOnGround(false);
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            player.resetFallDistance();
            for (int tick = 0; tick < 100; tick++) {
                dev.agartha.climbing.RopeClip.simulate(player, false);
                player.travel(net.minecraft.world.phys.Vec3.ZERO);
                dev.agartha.climbing.RopeClip.check(player);
                if (!level.getBlockState(weak).is(piton) || player.getY() < weak.getY() - 10) break;
            }
            boolean intact = level.getBlockState(weak).is(piton);
            boolean clipped = dev.agartha.climbing.RopeClip.clipped(player);
            boolean backupHeld = backup.equals(dev.agartha.climbing.RopeClip.activeAnchor(player));
            out.addProperty("shock_scenario_" + scenario, "intact=" + intact + " clipped=" + clipped + " backup=" + backupHeld
                    + " y=" + (player.getY() - weak.getY()));
            if (scenario == 0 && (intact || clipped) || scenario == 1 && (intact || !clipped || !backupHeld)
                    || scenario == 2 && (!intact || !clipped)) throw new IllegalStateException("unexpected shock outcome " + scenario);
            if (scenario == 1) {
                for (int tick = 0; tick < 60; tick++) {
                    dev.agartha.climbing.RopeClip.simulate(player, false);
                    player.travel(net.minecraft.world.phys.Vec3.ZERO);
                    dev.agartha.climbing.RopeClip.check(player);
                }
                boolean caught = dev.agartha.climbing.RopeClip.clipped(player) && level.getBlockState(backup).is(piton)
                        && Math.abs(player.getDeltaMovement().y) < .15;
                out.addProperty("shock_backup_caught", caught);
                if (!caught) throw new IllegalStateException("backup did not arrest the fall");
            }
            dev.agartha.climbing.RopeClip.unclip(player, null);
        }
        if (dev.agartha.climbing.RopeClip.shockLoad(8, 10) >= dev.agartha.climbing.RopeClip.shockLoad(8, 3))
            throw new IllegalStateException("longer rope does not absorb shock");
    }

    /** Reproduce the two reported placement paths and adjacent-eye junctions. */
    private static void junctionPlacement(ServerLevel level, JsonObject out) {
        BlockPos origin = new BlockPos(144, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(origin.getX() >> 4, origin.getZ() >> 4, ChunkStatus.FULL, true);
        for (int y = -20; y <= 8; y++) for (int z = -7; z <= 7; z++) {
            level.setBlock(origin.offset(0, y, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(origin.offset(1, y, z), Blocks.DEEPSLATE.defaultBlockState(), 3);
        }
        var player = validationPlayer(level);
        player.getInventory().clearContent();
        player.getAbilities().instabuild = false;
        var block = AgarthaBlocks.IRON_PITON.get();
        var base = block.defaultBlockState().setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        BlockPos a = origin.north(3), b = origin.south(3), mid = origin;
        level.setBlock(a, base.setValue(dev.agartha.climbing.IronPitonBlock.TURNED, true), 3);
        level.setBlock(b, base, 3);
        var coil = new ItemStack(ROPE.asItem(), 16);
        if (!dev.agartha.climbing.Traverse.stretch(level, a, Direction.SOUTH, Direction.WEST, player, coil))
            throw new IllegalStateException("fixture traverse could not be made");
        player.moveTo(mid.getX() + .5, mid.getY() - 1, mid.getZ() + .5, -90F, 0F);
        var pitonItem = (dev.agartha.climbing.IronPitonItem) block.asItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(pitonItem));
        // A click on the wall behind the narrow strand should insert into the same cell.
        BlockState original = level.getBlockState(mid);
        var wallHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(mid.east()).add(-.5, 0, 0),
                Direction.WEST, mid.east(), false);
        var result = pitonItem.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, wallHit));
        if (dev.agartha.climbing.IronPitonItem.turningAt(player) != null) pitonItem.finishUsingItem(player.getMainHandItem(), level, player);
        player.stopUsingItem();
        var junction = level.getBlockState(mid);
        boolean threaded = result.consumesAction() && junction.is(block)
                && junction.getValue(dev.agartha.climbing.IronPitonBlock.LINE_CW)
                && junction.getValue(dev.agartha.climbing.IronPitonBlock.LINE_CCW)
                && dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(mid.north()))
                && dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(mid.south()))
                && player.getInventory().countItem(ROPE.asItem()) == 0;
        out.addProperty("junction_insert_into_traverse", threaded);
        if (!threaded) throw new IllegalStateException("manual traverse insertion changed the rope supply or lost a connection");
        if (!player.gameMode.destroyBlock(mid) || level.getBlockState(mid) != original
                || player.getInventory().countItem(ROPE.asItem()) != 0) {
            throw new IllegalStateException("pulling the piton did not leave the original traverse intact");
        }

        // Rope paid down from a piton above into the traverse makes the junction (one piton from the pack).
        BlockPos upper = mid.above(2);
        level.setBlock(upper, base, 3);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ROPE.asItem(), 5));
        player.getInventory().setItem(9, new ItemStack(pitonItem));
        var upperHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(upper), Direction.WEST, upper, false);
        useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, upperHit);
        var inserted = level.getBlockState(mid);
        boolean horizontal = inserted.is(block)
                && inserted.getValue(dev.agartha.climbing.IronPitonBlock.LINE_CW)
                && inserted.getValue(dev.agartha.climbing.IronPitonBlock.LINE_CCW)
                && inserted.getValue(dev.agartha.climbing.IronPitonBlock.THROUGH)
                && dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(mid.north()))
                && dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(mid.south()))
                && player.getInventory().countItem(pitonItem) == 0 && player.getInventory().countItem(ROPE.asItem()) == 4;
        out.addProperty("junction_paid_into_traverse", horizontal);
        if (!horizontal) throw new IllegalStateException("rope paid down did not make a junction in the traverse");
        player.getInventory().clearContent();
        // Out of the way of the adjacent-eye checks above it.
        level.setBlock(mid.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(upper, Blocks.AIR.defaultBlockState(), 3);

        // A turned piton with both traverses can pay out a vertical pitch.
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(mid), Direction.WEST, mid, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ROPE.asItem(), 5));
        useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        BlockPos below = mid.below(3);
        player.moveTo(below.getX() + .5, below.getY() - 1, below.getZ() + .5, -90F, 0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(pitonItem));
        // Looking at the upper face of a vertical strand must still use its supporting wall.
        var ropeHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(below),
                Direction.UP, below, false);
        result = pitonItem.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, ropeHit));
        BlockPos turningAt = dev.agartha.climbing.IronPitonItem.turningAt(player);
        if (turningAt != null) pitonItem.finishUsingItem(player.getMainHandItem(), level, player);
        player.stopUsingItem();
        var vertical = level.getBlockState(below);
        boolean verticalInserted = result.consumesAction() && vertical.is(block)
                && dev.agartha.climbing.IronPitonBlock.wallMounted(vertical)
                && vertical.getValue(dev.agartha.climbing.IronPitonBlock.ROPED)
                && vertical.getValue(dev.agartha.climbing.IronPitonBlock.THROUGH)
                && Climbing.verticalRope(level.getBlockState(below.below()));
        out.addProperty("junction_insert_into_vertical", verticalInserted);
        if (!verticalInserted) throw new IllegalStateException("cannot insert piton into vertical rope");

        BlockPos adjacent = origin.above(3), next = adjacent.south();
        level.setBlock(adjacent, base.setValue(dev.agartha.climbing.IronPitonBlock.TURNED, true), 3);
        level.setBlock(next, base, 3);
        player.moveTo(adjacent.getX() + .5, adjacent.getY() - 1, adjacent.getZ() + .5, 0F, 0F);
        coil = new ItemStack(ROPE.asItem(), 8);
        var adjacentHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(adjacent),
                Direction.WEST, adjacent, false);
        result = useItemOn(coil, level, player, InteractionHand.MAIN_HAND, adjacentHit);
        boolean direct = result.consumesAction() && dev.agartha.climbing.IronPitonBlock.lineOn(level.getBlockState(adjacent), Direction.SOUTH)
                && dev.agartha.climbing.IronPitonBlock.lineOn(level.getBlockState(next), Direction.NORTH);
        out.addProperty("junction_adjacent_eyes_link", direct);
        if (!direct) throw new IllegalStateException("adjacent piton refused rope");
        useItemOn(coil, level, player, InteractionHand.MAIN_HAND, adjacentHit);
        boolean fallback = Climbing.verticalRope(level.getBlockState(adjacent.below()));
        out.addProperty("junction_adjacent_fallback_down", fallback);
        if (!fallback) throw new IllegalStateException("sideways piton refused vertical rope");

        // Material capacity measured with full coils and a repeat extension.
        var materials = new net.minecraft.world.level.block.Block[]{Blocks.DIRT, Blocks.ICE, Blocks.COBBLESTONE,
                Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.DEEPSLATE};
        int[] expectedCapacities = {3, 4, 6, 8, 10, 12};
        for (int i = 0; i < materials.length; i++) {
            var material = materials[i];
            BlockPos p = origin.north(6).above(5);
            for (int y = 0; y <= 50; y++) level.setBlock(p.below(y), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(p.east(), material.defaultBlockState(), 3);
            level.setBlock(p, base, 3);
            coil = new ItemStack(ROPE.asItem(), 64);
            Climbing.payOut(level, p.below(), player, coil, 64);
            int capacity = dev.agartha.climbing.IronPitonBlock.ropeCapacity(level, p);
            int paid = 64 - coil.getCount();
            boolean extra = Climbing.payOut(level, p.below(paid + 1), player, coil, 64);
            out.addProperty("pitch_" + material.getDescriptionId(), paid);
            if (capacity != expectedCapacities[i] || paid != capacity || extra)
                throw new IllegalStateException("material capacity incorrect for " + material);
        }
        BlockPos bare = origin.north(6).above(5);
        for (int y = 1; y <= 50; y++) level.setBlock(bare.below(y), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(bare, Blocks.DEEPSLATE.defaultBlockState(), 3);
        ItemStack bareCoil = new ItemStack(ROPE.asItem(), 64);
        Climbing.payOut(level, bare.below(), player, bareCoil, 64);
        int bareCapacity = dev.agartha.climbing.IronPitonBlock.ropeCapacity(level, bare);
        out.addProperty("bare_underside_pitch", 64 - bareCoil.getCount());
        if (bareCapacity != 48 || 64 - bareCoil.getCount() != bareCapacity)
            throw new IllegalStateException("bare underside capacity changed");
        player.getInventory().clearContent();
    }

    private static void adjacentWallPitons(ServerLevel level, JsonObject out) {
        BlockPos upper = new BlockPos(96, level.getMaxBuildHeight() - 50, 0);
        BlockPos lower = upper.below();
        level.getChunk(upper.getX() >> 4, upper.getZ() >> 4, ChunkStatus.FULL, true);
        for (int dy = -8; dy <= 2; dy++) {
            level.setBlock(upper.offset(0, dy, 0), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(upper.offset(1, dy, 0), Blocks.PACKED_ICE.defaultBlockState(), 3);
        }
        var piton = AgarthaBlocks.IRON_PITON.get();
        var facing = dev.agartha.climbing.IronPitonBlock.FACING;
        var roped = dev.agartha.climbing.IronPitonBlock.ROPED;
        var through = dev.agartha.climbing.IronPitonBlock.THROUGH;
        BlockState empty = piton.defaultBlockState().setValue(facing, Direction.WEST);
        level.setBlock(upper, empty, 3);
        level.setBlock(lower, empty, 3);
        var player = validationPlayer(level);
        player.getAbilities().instabuild = false;
        player.moveTo(upper.getX() + .5, upper.getY() - 1, upper.getZ() + .5, -90F, 0F);
        ItemStack rope = new ItemStack(ROPE.asItem(), 5);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(upper),
                Direction.WEST, upper, false);
        var result = useItemOn(rope, level, player, InteractionHand.MAIN_HAND, hit);
        boolean joined = result.consumesAction() && level.getBlockState(upper).getValue(roped)
                && level.getBlockState(lower).getValue(through)
                && level.getBlockState(lower).getValue(roped)
                && Climbing.verticalRope(level.getBlockState(lower.below())) && rope.getCount() < 5;
        out.addProperty("adjacent_wall_pitons_join", joined);
        if (!joined) throw new IllegalStateException("adjacent wall pitons did not join");

        // A blocked lower pitch cannot make an empty eye look connected.
        level.setBlock(lower.below(), Blocks.PACKED_ICE.defaultBlockState(), 3);
        level.setBlock(lower, empty, 3);
        level.setBlock(upper, empty, 3);
        rope = new ItemStack(ROPE.asItem(), 1);
        result = useItemOn(rope, level, player, InteractionHand.MAIN_HAND, hit);
        boolean stayedEmpty = !result.consumesAction() && !level.getBlockState(upper).getValue(roped)
                && !level.getBlockState(lower).getValue(through) && rope.getCount() == 1;
        out.addProperty("adjacent_wall_pitons_blocked_stay_empty", stayedEmpty);
        if (!stayedEmpty) throw new IllegalStateException("blocked adjacent wall pitons connected without rope");
        player.getInventory().clearContent();
    }

    private static void junction(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(80, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(5, 0, ChunkStatus.FULL, true);
        for (int dy = -12; dy < 12; dy++) for (int dz = -6; dz <= 6; dz++) {
            for (int dx = -2; dx <= 0; dx++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(base.offset(1, dy, dz), Blocks.PACKED_ICE.defaultBlockState(), 3);
        }
        BlockState piton = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        BlockPos j = base, k = base.south(4), l = base.north(4), top = base.above(6);
        for (BlockPos pos : new BlockPos[] {j, k, l, top}) level.setBlock(pos, piton, 3);
        var player = validationPlayer(level);
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        Climbing.setStamina(player, Climbing.MAX_STAMINA);
        player.moveTo(j.getX() - 0.5, j.getY() - 1, j.getZ() + 0.5, 0F, 60F);
        var hitJ = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(j), Direction.WEST, j, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.getBlockState(j).useWithoutItem(level, player, hitJ);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 64));
        // Rope on the turned piton three times: a traverse each way, then rope hangs down.
        for (int i = 0; i < 3; i++) useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hitJ);
        // Rope from the piton above comes down into it.
        var hitTop = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(top), Direction.WEST, top, false);
        useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hitTop);
        BlockState js = level.getBlockState(j);
        out.addProperty("junction_four_way", "turned=" + js.getValue(dev.agartha.climbing.IronPitonBlock.TURNED)
                + " lined=" + js.getValue(dev.agartha.climbing.IronPitonBlock.LINED)
                + " roped=" + js.getValue(dev.agartha.climbing.IronPitonBlock.ROPED)
                + " through=" + js.getValue(dev.agartha.climbing.IronPitonBlock.THROUGH)
                + " south=" + dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(j.south()))
                + " north=" + dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(j.north()))
                + " above=" + level.getBlockState(j.above()).is(AgarthaBlocks.EXPEDITION_ROPE.get()));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        // Hanging from the traverse beside it; in its column, on the rope (climbed like rope).
        player.moveTo(j.getX() + 0.5, j.getY() - 1.5, j.getZ() - 1.5, 0F, 0F);
        player.setOnGround(false);
        boolean beside = dev.agartha.climbing.Traverse.holding(player);
        player.moveTo(j.getX() + 0.5, j.getY() - 1.5, j.getZ() + 0.5, 0F, 0F);
        boolean inColumn = !dev.agartha.climbing.Traverse.holding(player) && Climbing.onRope(player) && player.onClimbable();
        // Clipped in at the north piton, along the traverse south past the junction to the south one:
        // each piton passed sideways holds the clip in turn.
        player.getInventory().add(new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
        player.getInventory().add(new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 20));
        player.moveTo(l.getX() + 0.5, l.getY() - 1.5, l.getZ() + 0.5, 0F, 0F);
        dev.agartha.climbing.RopeClip.action(player);
        StringBuilder along = new StringBuilder();
        BlockPos last = null;
        for (double z = l.getZ() + 0.5; z <= k.getZ() + 1.0; z += 0.25) {
            player.moveTo(l.getX() + 0.5, l.getY() - 1.5, z, 0F, 0F);
            dev.agartha.climbing.RopeClip.check(player);
            BlockPos holding = dev.agartha.climbing.RopeClip.activeAnchor(player);
            if (holding != null && !holding.equals(last)) {
                along.append(holding.equals(l) ? "l " : holding.equals(j) ? "j " : holding.equals(k) ? "k " : holding + " ");
                last = holding;
            }
        }
        out.addProperty("junction_clip_passes_sideways", along.toString().trim());
        dev.agartha.climbing.RopeClip.unclip(player, null);

        // Three-way (no rope below): under it on the traverse, jump climbs onto the rope above.
        Climbing.reelIn(level, j.below(), player);
        player.moveTo(j.getX() - 1.5, j.getY() - 1.5, j.getZ() + 0.5, 0F, 0F); // (away first: the block it is in is looked up afresh)
        player.moveTo(j.getX() + 0.5, j.getY() - 1.5, j.getZ() + 0.5, 0F, 0F);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        boolean hangsUnder = dev.agartha.climbing.Traverse.holding(player);
        // 1.21.1 sends upward movement rather than a separate jump input packet.
        player.setJumping(true);
        double startY = player.getY();
        for (int i = 0; i < 30; i++) {
            // Mirror the upward movement packet of a local player holding jump at the junction.
            if (!Climbing.onRope(player)) player.setDeltaMovement(0, .051, 0);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
            player.travel(net.minecraft.world.phys.Vec3.ZERO);
            Climbing.tick(player);
        }
        player.setJumping(false);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        out.addProperty("junction_moves", String.format(java.util.Locale.ROOT,
                "traverse_beside=%s rope_in_column=%s three_way_hangs=%s jump_up=%.2f on_rope_after=%s",
                beside, inColumn, hangsUnder, player.getY() - startY, Climbing.onRope(player)));
        if (!beside || !inColumn || !hangsUnder || player.getY() - startY < .5 || !Climbing.onRope(player))
            throw new IllegalStateException("traverse-to-vertical-rope transfer failed");
        player.getInventory().clearContent();
    }

    /** Place a ceiling piton from below, hang a central rope, clip, retrieve and remove it. */
    private static void ceilingPiton(ServerLevel level, JsonObject out) {
        BlockPos at = new BlockPos(96, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.FULL, true);
        for (int dy = -12; dy <= 2; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            level.setBlock(at.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at.above(), Blocks.STONE.defaultBlockState(), 3);
        var player = validationPlayer(level);
        player.getInventory().clearContent();
        player.getAbilities().instabuild = false;
        player.moveTo(at.getX() + .5, at.getY() - 1.5, at.getZ() + .5, 0F, -80F);
        player.setOnGround(true);
        var piton = AgarthaBlocks.IRON_PITON.get();
        var stack = new ItemStack(piton.asItem());
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at.above()).add(0, -.5, 0),
                Direction.DOWN, at.above(), false);
        var placement = piton.getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(
                level, player, InteractionHand.MAIN_HAND, stack, hit));
        if (placement == null || !placement.getValue(dev.agartha.climbing.IronPitonBlock.CEILING))
            throw new IllegalStateException("roof piton placement refused");
        level.setBlock(at, placement, 3);
        var rope = new ItemStack(ROPE.asItem(), 6);
        player.setItemInHand(InteractionHand.MAIN_HAND, rope);
        var eye = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at),
                Direction.DOWN, at, false);
        useItemOn(rope, level, player, InteractionHand.MAIN_HAND, eye);
        boolean centered = rope.isEmpty() && level.getBlockState(at.below(6)).is(ROPE)
                && level.getBlockState(at.below()).getValue(dev.agartha.climbing.ExpeditionRopeBlock.SIDE)
                    == dev.agartha.climbing.ExpeditionRopeBlock.Side.NONE;
        out.addProperty("ceiling_centered_rope", centered);
        if (!centered) throw new IllegalStateException("roof rope is not centered");
        var clip = new ItemStack(AgarthaItems.CLIMBING_CLIP.get());
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) dev.agartha.compat.CuriosCompat.equip(player, "belt", clip);
        else player.getInventory().setItem(9, clip);
        player.getInventory().setItem(10, new ItemStack(ROPE.asItem(), 12));
        dev.agartha.climbing.RopeClip.action(player);
        boolean clipped = dev.agartha.climbing.RopeClip.clipped(player)
                && at.equals(dev.agartha.climbing.RopeClip.activeAnchor(player));
        out.addProperty("ceiling_clipped", clipped);
        if (!clipped) throw new IllegalStateException("roof piton not clippable");
        player.moveTo(at.getX() + .5, at.getY() - 4, at.getZ() + .5, 0F, 0F);
        player.setOnGround(false);
        dev.agartha.climbing.RopeClip.check(player);
        boolean protectedLine = dev.agartha.climbing.RopeClip.clipped(player) && Climbing.onRope(player);
        out.addProperty("ceiling_rope_descent", protectedLine);
        if (!protectedLine) throw new IllegalStateException("roof line lost while descending");
        dev.agartha.climbing.RopeClip.unclip(player, null);
        player.moveTo(at.getX() + .5, at.getY() - 2, at.getZ() + 1.5, 0F, 0F);
        player.setOnGround(true);
        int before = player.getInventory().countItem(ROPE.asItem());
        Climbing.retrieve(level, at.below(), player);
        boolean recovered = player.getInventory().countItem(ROPE.asItem()) - before == 6
                && level.getBlockState(at.below()).isAir() && level.getBlockState(at).is(piton)
                && !level.getBlockState(at).getValue(dev.agartha.climbing.IronPitonBlock.ROPED);
        out.addProperty("ceiling_rope_retrieved", recovered);
        if (!recovered) throw new IllegalStateException("roof rope recovery failed");

        // Tie a short anchor when there is a solid obstruction immediately below the eye.
        level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
        rope = new ItemStack(ROPE.asItem(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, rope);
        useItemOn(rope, level, player, InteractionHand.MAIN_HAND, eye);
        boolean tied = rope.getCount() == 1 && level.getBlockState(at).getValue(dev.agartha.climbing.IronPitonBlock.THROUGH);
        dev.agartha.climbing.RopeClip.action(player);
        boolean tiedClip = tied && dev.agartha.climbing.RopeClip.clipped(player);
        out.addProperty("ceiling_tied_anchor", tiedClip);
        if (!tiedClip) throw new IllegalStateException("roof tied anchor not clippable");
        dev.agartha.climbing.RopeClip.unclip(player, null);
        before = player.getInventory().countItem(ROPE.asItem());
        level.getBlockState(at).getBlock().playerWillDestroy(level, at, level.getBlockState(at), player);
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        if (player.getInventory().countItem(ROPE.asItem()) - before != 1)
            throw new IllegalStateException("roof tie did not return its rope");
        level.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, placement, 3);
        Climbing.payOut(level, at.below(), player, new ItemStack(ROPE.asItem(), 4), 4);
        level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
        boolean removed = level.getBlockState(at).isAir() && level.getBlockState(at.below(4)).isAir();
        out.addProperty("ceiling_support_removed", removed);
        if (!removed) throw new IllegalStateException("roof rope survived loss of ceiling");
        player.getInventory().clearContent();
    }

    /** The generated return pad is a normal solid block for fall damage and movement. */
    private static void returnPlatform(ServerLevel level, JsonObject out) {
        BlockPos p = new BlockPos(100, level.getMaxBuildHeight() - 40, 0);
        var pad = AgarthaBlocks.SEAM_RING_RIM.get().defaultBlockState().setValue(AgarthaBlocks.SEAM_RING_RIM_IS_PAD, true);
        level.setBlock(p, pad, 3);
        var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
        if (pig == null) throw new IllegalStateException("could not create fall test entity");
        pig.moveTo(p.getX() + .5, p.getY() + 1, p.getZ() + .5, 0, 0);
        level.addFreshEntity(pig);
        float before = pig.getHealth();
        pad.getBlock().fallOn(level, pad, p, pig, 8);
        float damage = before - pig.getHealth();
        pig.setDeltaMovement(0, -1, 0);
        pad.getBlock().updateEntityAfterFallOn(level, pig);
        double rebound = pig.getDeltaMovement().y;
        pig.discard();
        out.addProperty("return_pad_fall_damage", damage);
        out.addProperty("return_pad_rebound", rebound);
        if (damage <= 0 || rebound != 0) throw new IllegalStateException("return pad still cushions falls");
    }

    /** A piton set on top of a ledge: rope over the edge and down the face, clipping in, reeling in. */
    /** Rope used on a fresh wall piton through the real click path: a ray from the eye, then
     *  the game mode's item-on-block handling, as a client click reaches the server. */
    private static void ropeOnPitonClick(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(96, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(6, 0, ChunkStatus.FULL, true);
        var player = validationPlayer(level);
        StringBuilder log = new StringBuilder(), failed = new StringBuilder();
        String[] poses = {"level", "sneaking", "from_above", "from_below", "clipped_elsewhere",
                "already_roped_clipped", "axe_main_rope_off"};
        for (String pose : poses) {
            for (int dy = -20; dy < 6; dy++) for (int dx = -3; dx <= 3; dx++) for (int dz = -2; dz <= 4; dz++) {
                level.setBlock(base.offset(dx, dy, dz), dz < 0 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            dev.agartha.climbing.RopeClip.unclip(player, null);
            player.getInventory().clearContent();
            player.getAbilities().instabuild = false;
            level.setBlock(base, AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                    .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.SOUTH), 3);
            double eyeDy = switch (pose) { case "from_above" -> 1.6; case "from_below" -> -1.2; default -> 0.0; };
            // Stand so the eye is level with (or above/below) the piton, 1.4 blocks out from the wall.
            player.moveTo(base.getX() + 0.5, base.getY() + 0.5 + eyeDy - player.getEyeHeight(), base.getZ() + 1.4, 180F, 0F);
            net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
            net.minecraft.world.phys.Vec3 target = net.minecraft.world.phys.Vec3.atCenterOf(base).add(0, 0.0, 0.1);
            net.minecraft.world.phys.Vec3 dir = target.subtract(eye).normalize();
            float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
            float pitch = (float) Math.toDegrees(-Math.asin(dir.y));
            player.moveTo(player.getX(), player.getY(), player.getZ(), yaw, pitch);
            player.setOnGround(false);
            player.setShiftKeyDown(pose.equals("sneaking"));
            if (pose.equals("clipped_elsewhere") || pose.equals("already_roped_clipped")) {
                BlockPos other = base.offset(-2, 0, 0);
                level.setBlock(other, AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                        .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.SOUTH)
                        .setValue(dev.agartha.climbing.IronPitonBlock.THROUGH, true), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
                dev.agartha.climbing.RopeClip.clipTo(player, other);
            }
            if (pose.equals("already_roped_clipped"))
                Climbing.payOut(level, base.below(), player, new ItemStack(ROPE.asItem(), 1), 1);
            boolean axeMain = pose.equals("axe_main_rope_off");
            player.setItemInHand(axeMain ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 20));
            if (axeMain) player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
            var hit = level.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(),
                    player.getEyePosition().add(player.getLookAngle().scale(4.5)),
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            // As the client does: the main hand first, then the off hand if the main hand did nothing.
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            if (!result.consumesAction()) result = player.gameMode.useItemOn(player, level, player.getOffhandItem(), InteractionHand.OFF_HAND, hit);
            boolean turned = level.getBlockState(base).getValue(dev.agartha.climbing.IronPitonBlock.TURNED);
            int lengths = 0;
            for (BlockPos pos = base.below(); level.getBlockState(pos).is(AgarthaBlocks.EXPEDITION_ROPE.get()); pos = pos.below()) lengths++;
            if (pose.equals("already_roped_clipped")) {
                boolean through = dev.agartha.climbing.RopeClip.anchors(player).contains(base);
                int first = lengths;
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
                lengths = 0;
                for (BlockPos pos = base.below(); level.getBlockState(pos).is(AgarthaBlocks.EXPEDITION_ROPE.get()); pos = pos.below()) lengths++;
                log.append(pose).append(": clipped_through=").append(through).append(" first_click=").append(first)
                        .append(" second_click=").append(lengths).append("; ");
                if (!through || first != 1 || lengths < 2) failed.append(pose).append(' ');
                player.setShiftKeyDown(false);
                continue;
            }
            log.append(pose).append(": hit=").append(hit.getBlockPos().equals(base) ? "piton" : hit.getBlockPos().subtract(base).toShortString())
                    .append('/').append(hit.getDirection()).append(" result=").append(result.getClass().getSimpleName())
                    .append(" lengths=").append(lengths).append(" turned=").append(turned).append("; ");
            if (lengths < (pose.equals("already_roped_clipped") ? 2 : 1) || turned) failed.append(pose).append(' ');
            player.setShiftKeyDown(false);
        }
        dev.agartha.climbing.RopeClip.unclip(player, null);
        player.getInventory().clearContent();
        out.addProperty("rope_on_piton_click", log.toString());
        if (!failed.isEmpty()) throw new IllegalStateException("rope on a piton refused: " + failed);
    }

    /** Rope in hand continues the line from a rope block or an air click while hanging. */
    private static void ropeExtendControls(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(224, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(base.getX() >> 4, base.getZ() >> 4, ChunkStatus.FULL, true);
        var player = validationPlayer(level);
        player.getInventory().clearContent();
        player.getAbilities().instabuild = false;
        var ropeItem = (dev.agartha.climbing.ExpeditionRopeItem) ROPE.asItem();
        var piton = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        for (int y = -15; y <= 2; y++) {
            level.setBlock(base.below(-y), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(base.below(-y).east(), Blocks.DEEPSLATE.defaultBlockState(), 3);
        }
        level.setBlock(base, piton, 3);
        Climbing.payOut(level, base.below(), player, new ItemStack(ROPE.asItem(), 1), 1);
        player.moveTo(base.getX() + .5, base.getY() - 1, base.getZ() + .5, -90F, 0F);
        player.setOnGround(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ROPE.asItem(), 16));
        boolean verticalAir = Climbing.onRope(player) && ropeItem.use(level, player, InteractionHand.MAIN_HAND).getResult().consumesAction()
                && Climbing.verticalRope(level.getBlockState(base.below(2)));
        out.addProperty("rope_extend_vertical_air", verticalAir);
        if (!verticalAir) throw new IllegalStateException("air click did not extend hanging rope");

        BlockPos start = base.south(8), middle = start.south(3), far = middle.south(3), last = far.south(3);
        for (int z = 7; z <= 18; z++) {
            level.setBlock(base.south(z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(base.south(z).east(), Blocks.DEEPSLATE.defaultBlockState(), 3);
        }
        level.setBlock(start, piton.setValue(dev.agartha.climbing.IronPitonBlock.TURNED, true), 3);
        level.setBlock(middle, piton, 3);
        level.setBlock(far, piton, 3);
        level.setBlock(last, piton, 3);
        if (!dev.agartha.climbing.Traverse.stretch(level, start, Direction.SOUTH, Direction.WEST, player,
                new ItemStack(ROPE.asItem(), 16))) throw new IllegalStateException("traverse fixture failed");
        BlockPos firstLength = start.south();
        player.moveTo(firstLength.getX() + .5, firstLength.getY() + .5 - player.getEyeHeight(),
                firstLength.getZ() + .5, 0F, 0F);
        player.setOnGround(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ROPE.asItem(), 16));
        boolean horizontalAir = dev.agartha.climbing.Traverse.holding(player)
                && ropeItem.use(level, player, InteractionHand.MAIN_HAND).getResult().consumesAction()
                && dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(middle.south()));
        out.addProperty("rope_extend_horizontal_air", horizontalAir);
        if (!horizontalAir) throw new IllegalStateException("air click did not extend traverse");
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(middle.south()),
                Direction.WEST, middle.south(), false);
        boolean horizontalClick = ropeItem.useOn(new net.minecraft.world.item.context.UseOnContext(
                player, InteractionHand.MAIN_HAND, hit)).consumesAction()
                && dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(far.south()));
        out.addProperty("rope_extend_horizontal_click", horizontalClick);
        if (!horizontalClick) throw new IllegalStateException("clicking traverse did not extend it");

        BlockPos floor = base.south(22);
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(floor.above(), ROPE.defaultBlockState(), 3);
        level.setBlock(floor.above(2), piton, 3);
        level.setBlock(floor.above(2).east(), Blocks.DEEPSLATE.defaultBlockState(), 3);
        player.moveTo(floor.getX() + .5, floor.getY() + 1, floor.getZ() + .5, 0F, 0F);
        player.setOnGround(false);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        Climbing.tick(player);
        Climbing.setStamina(player, 50);
        Climbing.tick(player);
        boolean groundedNoDrain = Climbing.onRope(player) && Climbing.stamina(player) >= 50;
        out.addProperty("rope_ground_no_stamina_drain", groundedNoDrain);
        if (!groundedNoDrain) throw new IllegalStateException("standing at rope drained stamina");
        player.getInventory().clearContent();
    }

    /** Both insertion and placement beside the pitch leave all six lengths intact. */
    private static void pitonIntoPitch(ServerLevel level, JsonObject out) {
        BlockPos top = new BlockPos(208, level.getMaxBuildHeight() - 30, 0);
        level.getChunk(top.getX() >> 4, 0, ChunkStatus.FULL, true);
        var player = validationPlayer(level);
        var pitonItem = (dev.agartha.climbing.IronPitonItem) AgarthaBlocks.IRON_PITON.get().asItem();
        StringBuilder log = new StringBuilder(), failed = new StringBuilder();
        for (int scenario : new int[] {0, 2, -1, 1}) {
            int side = scenario == 2 ? 0 : scenario;
            InteractionHand hand = scenario == 2 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            for (int dy = -20; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(top.offset(0, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(top.offset(-1, dy, dz), Blocks.COBBLESTONE.defaultBlockState(), 3);
            }
            dev.agartha.climbing.RopeClip.unclip(player, null);
            player.getInventory().clearContent();
            player.getAbilities().instabuild = false;
            level.setBlock(top, AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                    .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.EAST), 3);
            Climbing.payOut(level, top.below(), player, new ItemStack(ROPE.asItem(), 10), 10);
            BlockPos set = top.below(4).south(side);
            BlockPos wall = set.west();
            // Hanging on the rope beside the spot, looking at the wall face behind it.
            player.moveTo(top.getX() + 0.5, top.getY() - 4.6, top.getZ() + (side == 0 ? 1.15 : 0.5), 90F, 20F);
            player.setOnGround(false);
            player.setShiftKeyDown(false);
            if (hand == InteractionHand.OFF_HAND) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.ICE_AXE.get()));
            }
            player.setItemInHand(hand, new ItemStack(pitonItem, 2));
            BlockPos clicked = side == 0 ? set : wall;
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(clicked).add(.5, 0, 0), Direction.EAST, clicked, false);
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            if (hand == InteractionHand.OFF_HAND && !result.consumesAction()) {
                result = player.gameMode.useItemOn(player, level, player.getOffhandItem(), InteractionHand.OFF_HAND, hit);
            }
            BlockPos turning = dev.agartha.climbing.IronPitonItem.turningAt(player);
            if (!result.consumesAction() || !set.equals(turning)) {
                throw new IllegalStateException("right-click did not start piton placement in " + hand);
            }
            if (side == 0 && !level.getBlockState(set).is(ROPE)) {
                throw new IllegalStateException("right-click retrieved the rope instead of setting a piton");
            }
            for (int ticks = pitonItem.getUseDuration(player.getItemInHand(hand), player); ticks > 0; ticks--) {
                pitonItem.onUseTick(level, player, player.getItemInHand(hand), ticks);
            }
            pitonItem.finishUsingItem(player.getItemInHand(hand), level, player);
            player.stopUsingItem();
            int above = 0;
            for (BlockPos at = top.below(); level.getBlockState(at).is(ROPE); at = at.below()) above++;
            int column = 0;
            for (int n = 1; n <= 10; n++) if (level.getBlockState(top.below(n)).is(ROPE)) column++;
            BlockState topState = level.getBlockState(top), setState = level.getBlockState(set);
            log.append(scenario == 2 ? "into_rope_offhand" : side == 0 ? "into_rope" : side < 0 ? "beside_north" : "beside_south")
                    .append(": set=").append(setState.is(AgarthaBlocks.IRON_PITON.get()))
                    .append(" top_roped=").append(topState.is(AgarthaBlocks.IRON_PITON.get()) && topState.getValue(dev.agartha.climbing.IronPitonBlock.ROPED))
                    .append(" lengths_under_top=").append(above).append(" rope_in_column=").append(column).append("; ");
            boolean ok = setState.is(AgarthaBlocks.IRON_PITON.get())
                    && topState.getValue(dev.agartha.climbing.IronPitonBlock.ROPED)
                    && player.getInventory().countItem(pitonItem) == 1
                    && player.getInventory().countItem(ROPE.asItem()) == 0
                    && (side == 0 ? above == 3 && column == 5
                            && setState.getValue(dev.agartha.climbing.IronPitonBlock.THROUGH)
                            && setState.getValue(dev.agartha.climbing.IronPitonBlock.ROPED)
                            : above == 6 && column == 6);
            if (ok && side == 0) {
                ok = Climbing.isRope(setState) && player.gameMode.destroyBlock(set)
                        && player.getInventory().countItem(ROPE.asItem()) == 0;
                for (int n = 1; n <= 6; n++) ok &= Climbing.verticalRope(level.getBlockState(top.below(n)));
            }
            if (!ok) failed.append(scenario).append(' ');
        }
        player.getInventory().clearContent();
        out.addProperty("piton_into_pitch", log.toString());
        if (!failed.isEmpty()) throw new IllegalStateException("rope lost when a piton was set in the pitch: " + failed);
    }

    private static void floorPiton(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(64, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(4, 0, ChunkStatus.FULL, true);
        for (int dy = -20; dy < 4; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -3; dz <= 3; dz++) {
            level.setBlock(base.offset(dx, dy, dz), dy < 0 && dz <= 0 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        var player = validationPlayer(level);
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        // Standing on the ledge behind the spot, looking south toward the drop, clicking the ground.
        player.moveTo(base.getX() + 0.5, base.getY(), base.getZ() - 0.5, 0F, 40F);
        player.setOnGround(true);
        ItemStack pitonStack = new ItemStack(AgarthaBlocks.IRON_PITON.get().asItem());
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(base.below()).add(0, 0.5, 0),
                Direction.UP, base.below(), false);
        BlockState placed = AgarthaBlocks.IRON_PITON.get().getStateForPlacement(
                new net.minecraft.world.item.context.BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, pitonStack, hit));
        out.addProperty("floor_piton_state", String.valueOf(placed));
        if (placed == null) return;
        level.setBlock(base, placed, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 10));
        var ropeHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(base), Direction.NORTH, base, false);
        useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, ropeHit);
        BlockPos top = base.south().below();
        int lengths = 0;
        for (BlockPos pos = top; level.getBlockState(pos).is(AgarthaBlocks.EXPEDITION_ROPE.get()); pos = pos.below()) lengths++;
        BlockState topRope = level.getBlockState(top);
        out.addProperty("floor_rope_over_edge", "lengths=" + lengths + " left=" + player.getMainHandItem().getCount()
                + " piton_roped=" + level.getBlockState(base).getValue(dev.agartha.climbing.IronPitonBlock.ROPED)
                + " top_side=" + (topRope.hasProperty(dev.agartha.climbing.ExpeditionRopeBlock.SIDE)
                        ? topRope.getValue(dev.agartha.climbing.ExpeditionRopeBlock.SIDE) : "-"));
        // Clip in at it on the ledge, then go down the rope: rope out is counted from the floor piton.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.getInventory().add(new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
        player.getInventory().add(new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 20));
        boolean clipped = dev.agartha.climbing.RopeClip.action(player);
        player.moveTo(base.getX() + 0.5, base.getY() - 6, base.getZ() + 1.5, 0F, 0F);
        dev.agartha.climbing.RopeClip.check(player);
        out.addProperty("floor_clip_and_down", "clipped=" + clipped + " on_rope=" + Climbing.onRope(player)
                + " rope_out_6_down=" + dev.agartha.climbing.RopeClip.ropeOut(player));
        dev.agartha.climbing.RopeClip.unclip(player, null);
        // Pulled out: the rope over the edge comes back.
        int before = player.getInventory().countItem(AgarthaBlocks.EXPEDITION_ROPE.get().asItem());
        level.getBlockState(base).getBlock().playerWillDestroy(level, base, level.getBlockState(base), player);
        level.setBlock(base, Blocks.AIR.defaultBlockState(), 3);
        out.addProperty("floor_piton_reel_in", "back=" + (player.getInventory().countItem(AgarthaBlocks.EXPEDITION_ROPE.get().asItem()) - before)
                + " rope_left=" + level.getBlockState(top).is(AgarthaBlocks.EXPEDITION_ROPE.get()));
        // Ground mined out from under a roped floor piton: it drops, and the rope over the edge with it.
        level.setBlock(base, placed, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 5));
        useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, ropeHit);
        level.setBlock(base.below(), Blocks.AIR.defaultBlockState(), 3);
        out.addProperty("floor_ground_gone", "piton_gone=" + level.getBlockState(base).isAir()
                + " rope_gone=" + !level.getBlockState(top.below(2)).is(AgarthaBlocks.EXPEDITION_ROPE.get()));
        // On flat ground (no drop in front): rope used on it ties a length into the eye, which can be
        // clipped into; pulled out, the length comes back.
        player.getInventory().clearContent();
        level.setBlock(base.below(), Blocks.STONE.defaultBlockState(), 3);
        BlockPos flat = base.north(2);
        level.setBlock(flat, placed, 3);
        player.moveTo(flat.getX() + 0.5, flat.getY(), flat.getZ() - 0.5, 0F, 40F);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get().asItem(), 3));
        var flatHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(flat), Direction.NORTH, flat, false);
        // Clicked empty-handed, a floor piton turns toward the next edge (a quarter turn each click).
        StringBuilder turns = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            ItemStack held = player.getMainHandItem().copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            level.getBlockState(flat).useWithoutItem(level, player, flatHit);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            turns.append(level.getBlockState(flat).getValue(dev.agartha.climbing.IronPitonBlock.FACING)).append(' ');
        }
        out.addProperty("floor_piton_turns", turns.toString().trim());
        useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, flatHit);
        boolean tied = level.getBlockState(flat).getValue(dev.agartha.climbing.IronPitonBlock.THROUGH);
        int left = player.getMainHandItem().getCount();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.getInventory().add(new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
        boolean clippedFlat = dev.agartha.climbing.RopeClip.action(player) && dev.agartha.climbing.RopeClip.anchors(player).contains(flat);
        dev.agartha.climbing.RopeClip.unclip(player, null);
        int ropeBefore = player.getInventory().countItem(AgarthaBlocks.EXPEDITION_ROPE.get().asItem());
        level.getBlockState(flat).getBlock().playerWillDestroy(level, flat, level.getBlockState(flat), player);
        level.setBlock(flat, Blocks.AIR.defaultBlockState(), 3);
        out.addProperty("floor_tied_flat", "tied=" + tied + " rope_left=" + left + " clipped=" + clippedFlat
                + " back=" + (player.getInventory().countItem(AgarthaBlocks.EXPEDITION_ROPE.get().asItem()) - ropeBefore));
        player.getInventory().clearContent();
    }

    /** A traverse between two pitons, hanging from it, reeling it in; and a piton screwed in where rope hangs. */
    private static void traverse(ServerLevel level, JsonObject out) {
        BlockPos base = new BlockPos(32, level.getMaxBuildHeight() - 40, 0);
        level.getChunk(2, 0, ChunkStatus.FULL, true);
        for (int dy = -12; dy < 6; dy++) {
            for (int dz = -2; dz <= 10; dz++) {
                for (int dx = -1; dx <= 0; dx++) level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(base.offset(1, dy, dz), Blocks.PACKED_ICE.defaultBlockState(), 3);
                level.setBlock(base.offset(-2, dy, dz), Blocks.PACKED_ICE.defaultBlockState(), 3);
            }
        }
        BlockState piton = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(dev.agartha.climbing.IronPitonBlock.FACING, Direction.WEST);
        BlockPos a = base, b = base.south(4);
        level.setBlock(a, piton, 3);
        level.setBlock(b, piton, 3);
        var player = validationPlayer(level);
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        Climbing.setStamina(player, Climbing.MAX_STAMINA);
        var ropeItem = AgarthaBlocks.EXPEDITION_ROPE.get().asItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ropeItem, 20));
        // Upright (as set): rope used on it hangs down, even looking along the wall at the other piton.
        player.moveTo(a.getX() + 0.5, a.getY() - 1, a.getZ() - 0.5, 0F, 0F);
        var hitA = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(a), Direction.WEST, a, false);
        useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hitA);
        boolean hungDown = level.getBlockState(a.below()).is(AgarthaBlocks.EXPEDITION_ROPE.get())
                && !dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(a.south()));
        Climbing.reelIn(level, a.below(), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ropeItem, 20));
        // Clicked empty: it turns; rope used on it now runs sideways to the other piton (looking down, even).
        ItemStack held = player.getMainHandItem().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.getBlockState(a).useWithoutItem(level, player, hitA);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        boolean turned = level.getBlockState(a).getValue(dev.agartha.climbing.IronPitonBlock.TURNED);
        out.addProperty("piton_turn", "upright_hangs_down=" + hungDown + " turned=" + turned);
        player.moveTo(a.getX() + 0.5, a.getY() - 1, a.getZ() - 0.5, 0F, 80F);
        var used = useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hitA);
        boolean stretched = used.consumesAction() && dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(a.south()));
        int lengths = 0;
        for (int n = 1; n < 4; n++) if (dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(a.south(n)))) lengths++;
        out.addProperty("traverse_stretched", stretched + " lengths=" + lengths + " used=" + (20 - player.getMainHandItem().getCount())
                + " lined=" + level.getBlockState(a).getValue(dev.agartha.climbing.IronPitonBlock.LINED)
                + "/" + level.getBlockState(b).getValue(dev.agartha.climbing.IronPitonBlock.LINED));
        out.addProperty("traverse_not_a_ladder", !Climbing.isRope(level.getBlockState(a.south(2))));

        // Hanging with the head in the rope: no fall, hands along it no faster than they can go.
        player.moveTo(a.getX() + 0.5, a.getY() + 0.5 - player.getEyeHeight() + 0.0, a.getZ() + 2.5, 0F, 0F);
        player.setOnGround(false);
        player.setShiftKeyDown(false);
        out.addProperty("traverse_holding", dev.agartha.climbing.Traverse.holding(player));
        player.setDeltaMovement(0, -0.3, 0.4);
        dev.agartha.climbing.Traverse.hold(player);
        out.addProperty("traverse_hold_velocity", player.getDeltaMovement().toString());
        player.setShiftKeyDown(true);
        out.addProperty("traverse_sneak_lets_go", !dev.agartha.climbing.Traverse.holding(player));
        player.setShiftKeyDown(false);

        // While hanging, right-click cannot take the traverse away.
        player.getInventory().setItem(10, player.getMainHandItem().copy());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos clicked = a.south(2);
        var traverseHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(clicked),
                Direction.WEST, clicked, false);
        level.getBlockState(clicked).useWithoutItem(level, player, traverseHit);
        boolean heldLine = dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(clicked));
        if (!heldLine) throw new IllegalStateException("occupied traverse was retrieved");
        player.moveTo(a.getX() + .5, a.getY() - 1, a.getZ() - .5, 0F, 0F);
        player.setOnGround(true);
        int before = player.getInventory().countItem(ropeItem);
        level.getBlockState(clicked).useWithoutItem(level, player, traverseHit);
        int left = 0;
        for (int n = 1; n < 4; n++) if (dev.agartha.climbing.Traverse.isTraverse(level.getBlockState(a.south(n)))) left++;
        int returned = player.getInventory().countItem(ropeItem) - before;
        boolean anchorsRemain = level.getBlockState(a).is(AgarthaBlocks.IRON_PITON.get())
                && level.getBlockState(b).is(AgarthaBlocks.IRON_PITON.get())
                && !level.getBlockState(a).getValue(dev.agartha.climbing.IronPitonBlock.LINED)
                && !level.getBlockState(b).getValue(dev.agartha.climbing.IronPitonBlock.LINED);
        out.addProperty("traverse_one_click", left == 0 && returned == 3 && anchorsRemain);
        if (left != 0 || returned != 3 || !anchorsRemain) throw new IllegalStateException("one-click traverse recovery failed");

        // Setting a piton directly on a hanging rope keeps the original length in the eye.
        Climbing.payOut(level, a.below(), player, player.getInventory().getItem(10), 6);
        BlockPos mid = a.below(3);
        player.moveTo(mid.getX() + 0.5, mid.getY() - 0.5, mid.getZ() + 1.5, -90F, 0F);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AgarthaBlocks.IRON_PITON.get().asItem(), 2));
        var pitonItem = (dev.agartha.climbing.IronPitonItem) AgarthaBlocks.IRON_PITON.get().asItem();
        before = player.getInventory().countItem(ropeItem);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(mid), Direction.WEST, mid, false);
        var started = pitonItem.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.OFF_HAND, hit));
        pitonItem.finishUsingItem(player.getOffhandItem(), level, player);
        player.stopUsingItem();
        BlockState set = level.getBlockState(mid);
        int ropeBack = player.getInventory().countItem(ropeItem) - before;
        boolean placed = started.consumesAction() && set.is(AgarthaBlocks.IRON_PITON.get())
                && set.getValue(dev.agartha.climbing.IronPitonBlock.THROUGH)
                && set.getValue(dev.agartha.climbing.IronPitonBlock.ROPED)
                && Climbing.verticalRope(level.getBlockState(mid.below())) && ropeBack == 0;
        out.addProperty("piton_into_rope", placed);
        if (!placed) throw new IllegalStateException("offhand piton changed the pitch or rope supply");
        // After reeling in the upper line, pulling the eye recovers the retained length and the lower line.
        int paid = 1;
        for (BlockPos at = mid.below(); Climbing.verticalRope(level.getBlockState(at)); at = at.below()) paid++;
        Climbing.reelIn(level, a.below(), player);
        int afterUpper = player.getInventory().countItem(ropeItem);
        if (!player.gameMode.destroyBlock(mid) || !level.getBlockState(mid).isAir()
                || player.getInventory().countItem(ropeItem) != afterUpper + paid) {
            throw new IllegalStateException("unsupported pitch did not return its remaining rope exactly once");
        }
        player.getInventory().clearContent();
    }
}
