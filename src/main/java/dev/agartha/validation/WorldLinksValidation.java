package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.item.PathfinderCompassItem;
import dev.agartha.npc.OverworldTraders;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.registry.AgarthaSeafaring;
import dev.agartha.world.PolarMawLocator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;

/** What ties Agartha to the vanilla worlds ({@code agartha.validate=world_links}): Nether portals both ways and apart
 *  from the Overworld's, players sent home to the world they came from, compasses that point there from the Nether, strongholds an Eye of Ender finds, and Wandering Traders with Overworld goods. */
final class WorldLinksValidation {
    private WorldLinksValidation() {
    }

    static JsonObject run(ServerLevel agartha) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("portals", portals(agartha, problems));
        out.add("compasses", compasses(agartha, problems));
        out.add("trader", trader(agartha, problems));
        out.add("strongholds", strongholds(agartha, problems));
        out.add("problems", problems);
        return out;
    }

    // ---- Nether portals ----

    /** Builds and lights a frame on a platform at {@code at}; null if the fire does not open it. */
    private static BlockPos light(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(4, 6, 3))) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(4, -1, 3))) level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        for (int x = -1; x <= 2; x++) for (int y = -1; y <= 3; y++) {
            if (x == -1 || x == 2 || y == -1 || y == 3) level.setBlockAndUpdate(at.offset(x, y, 0), Blocks.OBSIDIAN.defaultBlockState());
        }
        level.setBlockAndUpdate(at, Blocks.FIRE.defaultBlockState());
        return level.getBlockState(at).is(Blocks.NETHER_PORTAL) ? at : null;
    }

    /** Sends a pig through the portal at {@code portal}; returns the pig on the far side. */
    private static Entity cross(ServerLevel from, BlockPos portal) {
        Entity pig = EntityType.PIG.create(from, EntitySpawnReason.COMMAND);
        pig.snapTo(portal.getX() + 0.5, portal.getY(), portal.getZ() + 0.5, 0, 0);
        from.addFreshEntity(pig);
        TeleportTransition way = ((NetherPortalBlock) Blocks.NETHER_PORTAL).getPortalDestination(from, pig, portal);
        return way == null ? null : pig.teleport(way);
    }

    private static BlockPos portalAt(Entity entity) {
        for (BlockPos p : BlockPos.betweenClosed(entity.blockPosition().offset(-1, -1, -1), entity.blockPosition().offset(1, 1, 1))) {
            if (entity.level().getBlockState(p).is(Blocks.NETHER_PORTAL)) return p.immutable();
        }
        return null;
    }

    private static JsonObject portals(ServerLevel agartha, JsonArray problems) {
        JsonObject out = new JsonObject();
        ServerLevel overworld = agartha.getServer().overworld();
        BlockPos[] nether = new BlockPos[2];
        ServerLevel[] worlds = {agartha, overworld};
        for (int i = 0; i < 2; i++) {
            ServerLevel world = worlds[i];
            String name = world.dimension().identifier().getPath();
            world.getChunk(50, 50);
            BlockPos lit = light(world, new BlockPos(804, 250, 804));
            if (lit == null) {
                problems.add(name + ": the frame did not light");
                return out;
            }
            Entity there = cross(world, lit);
            if (there == null || there.level().dimension() != Level.NETHER) {
                problems.add(name + ": the portal does not lead to the Nether");
                return out;
            }
            nether[i] = portalAt(there);
            out.addProperty(name + "_to_nether", there.blockPosition().toShortString());
            if (nether[i] == null) {
                problems.add(name + ": no portal where the traveller arrived");
                return out;
            }
            there.discard();
        }
        if (nether[0].distManhattan(nether[1]) < 3) problems.add("both worlds share one Nether portal");
        ServerLevel hell = agartha.getServer().getLevel(Level.NETHER);
        for (int i = 0; i < 2; i++) {
            String name = worlds[i].dimension().identifier().getPath();
            Entity back = cross(hell, nether[i]);
            out.addProperty(name + "_from_nether", back == null ? "none" : back.level().dimension().identifier() + " " + back.blockPosition().toShortString());
            if (back == null || back.level() != worlds[i] || back.blockPosition().distManhattan(new BlockPos(804, 250, 804)) > 4) {
                problems.add(name + ": the way back does not lead to the portal it began at");
            } else {
                // The second trip must use the same Nether portal, not make another.
                Entity again = cross(worlds[i], new BlockPos(804, 250, 804));
                BlockPos at = again == null ? null : portalAt(again);
                if (at == null || at.distManhattan(nether[i]) > 4) problems.add(name + ": the second trip arrived elsewhere, at " + at);
                if (again != null) again.discard();
            }
            if (back != null) back.discard();
        }
        players(worlds, hell, nether, out, problems);
        return out;
    }

    /** A player goes home to the world they came from through either world's portal, also in a boat; one without a
     *  memory follows the portal. */
    private static void players(ServerLevel[] worlds, ServerLevel hell, BlockPos[] nether, JsonObject out, JsonArray problems) {
        for (int from = -1; from < 2; from++) {
            var player = FakePlayerFactory.get(hell, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Traveller"));
            if (from >= 0) EventHooks.firePlayerChangedDimensionEvent(player, worlds[from].dimension(), Level.NETHER);
            // Coming from anywhere else, or going anywhere else, changes nothing.
            EventHooks.firePlayerChangedDimensionEvent(player, Level.END, Level.NETHER);
            if (from >= 0) EventHooks.firePlayerChangedDimensionEvent(player, worlds[1 - from].dimension(), Level.END);
            for (int via = 0; via < 2; via++) {
                String name = (from < 0 ? "unknown" : worlds[from].dimension().identifier().getPath()) + "_player_via_" + worlds[via].dimension().identifier().getPath();
                ServerLevel expected = worlds[from < 0 ? via : from];
                Vec3 at = Vec3.atBottomCenterOf(nether[via]);
                player.snapTo(at.x, at.y, at.z, 0, 0);
                check(name, hell, player, nether[via], expected, out, problems);
                Entity boat = EntityType.OAK_BOAT.create(hell, EntitySpawnReason.COMMAND);
                boat.snapTo(at.x, at.y, at.z, 0, 0);
                board(player, boat);
                if (!boat.hasPassenger(player)) problems.add(name + ": could not board the boat");
                check(name + "_in_boat", hell, boat, nether[via], expected, out, problems);
                board(player, null);
                boat.discard();
            }
        }
    }

    /** Puts a fake player, which refuses to ride, into {@code boat}, or takes it out of the one it is in. */
    private static void board(Entity player, Entity boat) {
        try {
            var vehicle = Entity.class.getDeclaredField("vehicle");
            vehicle.setAccessible(true);
            Entity left = player.getVehicle();
            vehicle.set(player, boat);
            var change = Entity.class.getDeclaredMethod(boat == null ? "removePassenger" : "addPassenger", Entity.class);
            change.setAccessible(true);
            if (boat != null || left != null) change.invoke(boat == null ? left : boat, player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not seat the player", e);
        }
    }

    private static void check(String name, ServerLevel hell, Entity entity, BlockPos portal, ServerLevel expected, JsonObject out, JsonArray problems) {
        TeleportTransition way = ((NetherPortalBlock) Blocks.NETHER_PORTAL).getPortalDestination(hell, entity, portal);
        out.addProperty(name, way == null ? "none" : way.newLevel().dimension().identifier() + " " + BlockPos.containing(way.position()).toShortString());
        if (way == null || way.newLevel() != expected || BlockPos.containing(way.position()).distManhattan(new BlockPos(804, 250, 804)) > 4) {
            problems.add(name + ": does not lead home");
        }
    }

    // ---- Compasses ----

    private static ServerPlayer holder(ServerLevel in, ServerLevel cameFrom, BlockPos at) {
        var player = FakePlayerFactory.get(in, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Pathfinder"));
        if (cameFrom != null) EventHooks.firePlayerChangedDimensionEvent(player, cameFrom.dimension(), Level.NETHER);
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        // Compasses look only every tenth tick, chosen by the holder's id; the clock stands still here.
        player.setId(1_000_000 - (int) (in.getGameTime() % 10));
        return player;
    }

    private static Optional<GlobalPos> needle(ItemStack compass, ServerPlayer holder) {
        compass.getItem().inventoryTick(compass, holder.level(), holder, null);
        LodestoneTracker needle = compass.get(DataComponents.LODESTONE_TRACKER);
        return needle == null ? Optional.empty() : needle.target();
    }

    /** In the Nether, compasses point to an eighth of the way for whoever came from the world they seek in. */
    private static JsonObject compasses(ServerLevel agartha, JsonArray problems) {
        JsonObject out = new JsonObject();
        ServerLevel overworld = agartha.getServer().overworld(), hell = agartha.getServer().getLevel(Level.NETHER);
        BlockPos at = new BlockPos(100, 70, 100);
        for (ServerLevel world : new ServerLevel[] {agartha, overworld}) {
            String name = "polar_from_" + world.dimension().identifier().getPath();
            PolarMawLocator.Result settled = PolarMawLocator.nearest(world, at.multiply(8).atY(70));
            for (int i = 0; i < 2400 && !settled.done(); i++) {
                try { Thread.sleep(25); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                settled = PolarMawLocator.nearest(world, at.multiply(8).atY(70));
            }
            var expected = settled.maw().map(maw -> GlobalPos.of(Level.NETHER,
                    new BlockPos(Math.floorDiv(maw.getX(), 8), maw.getY(), Math.floorDiv(maw.getZ(), 8))));
            var found = needle(new ItemStack(AgarthaItems.POLAR_COMPASS.get()), holder(hell, world, at));
            out.addProperty(name, settled.maw() + " -> " + found);
            if (!settled.done()) problems.add(name + ": the search did not settle");
            if (!found.equals(expected)) problems.add(name + ": points to " + found + ", not " + expected);
        }
        if (needle(new ItemStack(AgarthaItems.POLAR_COMPASS.get()), holder(hell, null, at)).isPresent()) {
            problems.add("a Polar Compass answers a holder who came from nowhere");
        }

        // A bearing taken before the Nether was known to compasses: only the needle has it.
        BlockPos site = new BlockPos(-4001, 90, 2403);
        var compass = new ItemStack(AgarthaSeafaring.TIDE_COMPASS.get());
        compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(Agartha.AGARTHA_LEVEL, site)), false));
        GlobalPos there = GlobalPos.of(Agartha.AGARTHA_LEVEL, site), below = GlobalPos.of(Level.NETHER, new BlockPos(-501, 90, 300));
        ServerPlayer fromAgartha = holder(hell, agartha, at), fromOverworld = holder(hell, overworld, at);
        expect("in the Nether from Agartha", needle(compass, fromAgartha), below, problems);
        expect("in the Nether from the Overworld", needle(compass, fromOverworld), there, problems);
        expect("again from Agartha", needle(compass, fromAgartha), below, problems);
        expect("back in the Overworld", needle(compass, holder(overworld, null, at)), there, problems);
        expect("back in Agartha", needle(compass, holder(agartha, null, at)), there, problems);

        // A new bearing taken in the Nether replaces the old one there and in Agartha.
        BlockPos next = new BlockPos(1608, 40, -816);
        fromAgartha.setItemInHand(InteractionHand.MAIN_HAND, compass);
        try {
            var settle = PathfinderCompassItem.class.getDeclaredMethod("settle", ServerLevel.class, ServerPlayer.class, ItemStack.class, BlockPos.class);
            settle.setAccessible(true);
            settle.invoke(compass.getItem(), agartha, fromAgartha, compass, next);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not set the compass", e);
        }
        expect("set in the Nether", needle(compass, fromAgartha), GlobalPos.of(Level.NETHER, new BlockPos(201, 40, -102)), problems);
        expect("set in the Nether, then in Agartha", needle(compass, holder(agartha, null, at)), GlobalPos.of(Agartha.AGARTHA_LEVEL, next), problems);

        fromOverworld.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaSeafaring.TIDE_COMPASS.get()));
        if (compass.getItem().use(hell, fromOverworld, InteractionHand.MAIN_HAND) != InteractionResult.FAIL) problems.add("a compass seeks for a holder from the Overworld");
        if (compass.getItem().use(hell, fromAgartha, InteractionHand.MAIN_HAND) != InteractionResult.SUCCESS) problems.add("a compass does not seek from the Nether for a holder from Agartha");
        return out;
    }

    private static void expect(String where, Optional<GlobalPos> needle, GlobalPos expected, JsonArray problems) {
        if (!needle.equals(Optional.of(expected))) problems.add("Tide Compass " + where + ": points to " + needle + ", not " + expected);
    }

    // ---- Traders ----

    private static JsonObject trader(ServerLevel agartha, JsonArray problems) {
        JsonObject out = new JsonObject();
        for (ServerLevel level : new ServerLevel[] {agartha, agartha.getServer().overworld()}) {
            boolean here = level == agartha;
            String name = level.dimension().identifier().getPath();
            Set<String> seen = new java.util.TreeSet<>();
            int saplings = 0, own = 0;
            for (int i = 0; i < 40; i++) {
                var trader = EntityType.WANDERING_TRADER.create(level, EntitySpawnReason.EVENT);
                trader.snapTo(804.5, 251, 801.5, 0, 0);
                var offers = trader.getOffers();
                int mine = 0;
                for (var offer : offers) {
                    var item = offer.getResult();
                    seen.add(item.getHoverName().getString());
                    if (item.is(ItemTags.SAPLINGS) || item.is(net.minecraft.world.item.Items.MANGROVE_PROPAGULE)) mine++;
                    if (item.is(net.minecraft.world.item.Items.SPONGE)) own++;
                }
                if (here && offers.size() != 10) problems.add("a trader in Agartha has " + offers.size() + " offers, not 10");
                if (here && mine < 3) problems.add("a trader in Agartha has " + mine + " saplings");
                saplings += mine;
                trader.discard();
            }
            if (!here && own > 0) problems.add("an Overworld trader carries Agartha's wares");
            out.addProperty(name + "_saplings_in_40", saplings);
            out.addProperty(name + "_goods", String.join(", ", seen));
        }
        var sets = agartha.registryAccess().lookupOrThrow(Registries.TRADE_SET);
        for (var key : OverworldTraders.WARES) if (sets.get(key).isEmpty()) problems.add("missing trade set " + key.identifier());
        int spawners = 0;
        try {
            for (var field : ServerLevel.class.getDeclaredFields()) {
                if (!field.getType().equals(java.util.List.class)) continue;
                field.setAccessible(true);
                for (Object o : (java.util.List<?>) field.get(agartha)) {
                    if (o instanceof net.minecraft.world.entity.npc.wanderingtrader.WanderingTraderSpawner) spawners++;
                }
            }
        } catch (ReflectiveOperationException e) {
            problems.add("could not read the spawners: " + e);
        }
        out.addProperty("spawners", spawners);
        if (spawners != 1) problems.add("Agartha has " + spawners + " Wandering Trader spawners");
        return out;
    }

    // ---- Strongholds ----

    /** Follows Eyes of Ender from four places and builds what they find: a full portal frame above the world floor. */
    private static JsonArray strongholds(ServerLevel level, JsonArray problems) {
        JsonArray out = new JsonArray();
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE,
                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "stronghold"))).value();
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos from : new BlockPos[] {BlockPos.ZERO, new BlockPos(6000, 0, 0), new BlockPos(0, 0, 6000), new BlockPos(-6000, 0, -6000)}) {
            JsonObject row = new JsonObject();
            out.add(row);
            row.addProperty("from", from.toShortString());
            long began = System.nanoTime();
            BlockPos at = level.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, from, 100, false);
            row.addProperty("search_ms", (System.nanoTime() - began) / 1_000_000);
            began = System.nanoTime();
            level.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, from.offset(40, 0, 40), 100, false);
            row.addProperty("second_eye_ms", (System.nanoTime() - began) / 1_000_000);
            if (at == null) {
                problems.add("no stronghold found from " + from.toShortString());
                continue;
            }
            row.addProperty("at", at.toShortString());
            row.addProperty("distance", (int) Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ()));
            if (!done.add(at)) continue;
            var start = level.getChunk(at.getX() >> 4, at.getZ() >> 4).getStartForStructure(structure);
            if (start == null || !start.isValid()) {
                problems.add("no start at " + at.toShortString());
                continue;
            }
            row.addProperty("biome", level.getBiome(at.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()))).getRegisteredName());
            row.addProperty("rooms", start.getPieces().size());
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, frames = 0, bricks = 0, spawners = 0, open = 0, cells = 0;
            Set<BlockPos> frameSet = new HashSet<>();
            for (var piece : start.getPieces()) {
                var box = piece.getBoundingBox();
                low = Math.min(low, box.minY());
                high = Math.max(high, box.maxY());
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    var state = level.getBlockState(p);
                    if (state.is(Blocks.END_PORTAL_FRAME) && frameSet.add(p.immutable())) frames++;
                    if (state.is(Blocks.SPAWNER)) spawners++;
                    boolean wall = p.getX() == box.minX() || p.getX() == box.maxX() || p.getZ() == box.minZ() || p.getZ() == box.maxZ();
                    if (!wall) continue;
                    cells++;
                    if (state.isAir()) open++;
                    else if (state.getBlock().getDescriptionId().contains("stone_brick")) bricks++;
                }
            }
            row.addProperty("y", low + ".." + high);
            row.addProperty("portal_frames", frames);
            row.addProperty("spawners", spawners);
            row.addProperty("wall_brick_share", Math.round(100.0 * bricks / Math.max(1, cells)) / 100.0);
            row.addProperty("wall_air_share", Math.round(100.0 * open / Math.max(1, cells)) / 100.0);
            if (low < level.getMinY() + 8) problems.add("the stronghold at " + at.toShortString() + " cuts into the world floor");
            if (frames != 12) problems.add("the stronghold at " + at.toShortString() + " has " + frames + " portal frames");
            else {
                for (BlockPos p : frameSet) level.setBlock(p, level.getBlockState(p).setValue(EndPortalFrameBlock.HAS_EYE, true), 2);
                boolean opens = frameSet.stream().anyMatch(p -> EndPortalFrameBlock.getOrCreatePortalShape().find(level, p) != null);
                row.addProperty("portal_opens", opens);
                if (!opens) problems.add("the portal at " + at.toShortString() + " does not open");
            }
        }
        return out;
    }
}
