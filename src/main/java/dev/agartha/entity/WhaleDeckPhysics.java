package dev.agartha.entity;

import dev.agartha.network.WhaleDeckWalkPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Standing on a whale's deck ({@link WhaleDeck}). A player's own client walks on it: its movement is
 * collided with the deck in the whale's frame (EntityDeckCollisionMixin) and carried along as the whale
 * moves and turns (the client's tick). It also tells the server where on the deck that is
 * ({@link WhaleDeckWalkPayload}). In the world the two would always be a little apart, each having the whale
 * somewhere else; on the deck they agree. So the server knows what a player stands on and in, keeps them out of
 * walls, carries them on when their game falls silent, and tells everyone else, whose games then show them
 * standing there. Dropped items, mobs and other loose things ({@link #cargo}) are held up and carried by the server.
 */
public final class WhaleDeckPhysics {
    /** How far to look for a whale whose deck could be underfoot (it is over a hundred blocks long). */
    private static final double REACH = 64;
    /**
     * Client: each nearby whale's frame as of the last carry. Movement during a tick is collided with the
     * deck where the player was last carried to, and the carry then follows the whale to where it is now.
     */
    public static final Map<Integer, WhaleDeck.Frame> FRAMES = new HashMap<>();

    /** Loaded whales with a deck, kept by each side for itself, so most entities skip the deck in a glance. */
    private static final java.util.Set<SkyWhale> SERVER_DECKED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()),
            CLIENT_DECKED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** Server: a player on a deck, as their own game last told it. {@code at} is the game time of that. */
    private record Walk(SkyWhale whale, Vec3 local, long at) {}

    private static final Map<UUID, Walk> WALKS = new HashMap<>();
    /** How long a walker's game may say nothing before the server carries them itself. It speaks twice a second at least. */
    private static final int SILENCE = 20;
    /** Farther than this from where they would be on the deck, a player has been taken elsewhere. */
    private static final double ELSEWHERE = 24;

    private WhaleDeckPhysics() {}

    static java.util.Set<SkyWhale> decked(net.minecraft.world.level.Level level) {
        return level.isClientSide() ? CLIENT_DECKED : SERVER_DECKED;
    }

    /**
     * What else the deck holds up and carries, on the server: dropped items, experience, mobs and other
     * loose things. Not players (each player's own game walks the deck), the whale itself, projectiles
     * or anything riding.
     */
    public static boolean cargo(Entity entity) {
        return !(entity instanceof Player) && !(entity instanceof SkyWhale) && !(entity instanceof SkyWhalePart)
                && !(entity instanceof net.minecraft.world.entity.projectile.Projectile) && !entity.isPassenger()
                && !entity.noPhysics && !(entity instanceof net.minecraft.world.entity.Display)
                && !(entity instanceof net.minecraft.world.entity.decoration.HangingEntity);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, event -> {
            if (!(event.getEntity() instanceof ServerPlayer observer)) return;
            if (event.getTarget() instanceof SkyWhale whale) {
                whale.sendDeck(observer);
            } else if (event.getTarget() instanceof ServerPlayer player) {
                Walk walk = walk(player);
                if (walk != null) PacketDistributor.sendToPlayer(observer,
                        new WhaleDeckWalkPayload(player.getId(), walk.whale().getId(), walk.local()));
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> WALKS.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> WALKS.clear());
    }

    // ---- Walkers, on the server ----

    /** A player's game says where on a deck they are now ({@link WhaleDeckWalkPayload}). */
    public static void walked(ServerPlayer player, WhaleDeckWalkPayload payload) {
        Vec3 to = payload.local();
        if (!(player.level().getEntity(payload.whale()) instanceof SkyWhale whale) || !whale.harnessed() || player.isPassenger()
                || !WhaleDeck.aboard(to) || whale.frame().toWorld(to).distanceTo(player.position()) > ELSEWHERE) {
            if (WALKS.remove(player.getUUID()) != null) tell(player, new WhaleDeckWalkPayload(player.getId(), -1, Vec3.ZERO));
            return;
        }
        Walk was = walk(player);
        // Not through walls: unless they were in one already (a door shut on them), they go back to where they were.
        if (was != null && was.whale() == whale && !player.noPhysics && !player.isSleeping()
                && whale.deck().blocks(body(player, to).deflate(0.1)) && !whale.deck().blocks(body(player, was.local()).deflate(0.1))) {
            PacketDistributor.sendToPlayer(player, new WhaleDeckWalkPayload(player.getId(), whale.getId(), was.local()));
            return;
        }
        WALKS.put(player.getUUID(), new Walk(whale, to, player.level().getGameTime()));
        tell(player, new WhaleDeckWalkPayload(player.getId(), whale.getId(), to));
    }

    private static void tell(ServerPlayer player, WhaleDeckWalkPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntity(player, payload);
    }

    private static @Nullable Walk walk(Entity player) {
        Walk walk = WALKS.get(player.getUUID());
        if (walk == null) return null;
        SkyWhale whale = walk.whale();
        if (whale.isRemoved() || whale.level() != player.level() || !player.isAlive() || player.isPassenger()
                || whale.frame().toWorld(walk.local()).distanceTo(player.position()) > ELSEWHERE) {
            WALKS.remove(player.getUUID());
            if (player instanceof ServerPlayer server) tell(server, new WhaleDeckWalkPayload(player.getId(), -1, Vec3.ZERO));
            return null;
        }
        return walk;
    }

    /** Takes along the walkers whose own games have stopped doing it, or they would be left hanging in the air. */
    static void carryWalkers(SkyWhale whale) {
        if (WALKS.isEmpty()) return;
        for (Player player : java.util.List.copyOf(whale.level().players())) {
            Walk walk = walk(player);
            if (walk == null || walk.whale() != whale || whale.level().getGameTime() - walk.at() < SILENCE) continue;
            Vec3 at = whale.frame().toWorld(walk.local());
            player.setPos(at.x, at.y, at.z);
            if (player instanceof ServerPlayer server) server.connection.resetPosition();
        }
    }

    private static AABB body(Entity entity, Vec3 feet) {
        double half = entity.getBbWidth() / 2;
        return new AABB(feet.x - half, feet.y, feet.z - half, feet.x + half, feet.y + entity.getBbHeight(), feet.z + half);
    }

    /** Where {@code entity} is in a whale's frame: for walkers on the server, where their own game has them. */
    public static Vec3 local(Entity entity, SkyWhale whale) {
        if (entity instanceof ServerPlayer) {
            Walk walk = walk(entity);
            if (walk != null && walk.whale() == whale) return walk.local();
        }
        return frame(whale).toLocal(entity.position());
    }

    // ---- Plots, seen from the deck ----

    /** Where a player on a deck is in the plot that holds {@code pos}; null if it is in none, or not in their whale's. */
    public static @Nullable Vec3 inPlot(Player player, BlockPos pos) {
        int index = WhalePlots.index(pos.getX(), pos.getZ());
        if (index < 0) return null;
        for (SkyWhale whale : decked(player.level())) {
            if (whale.plotIndex() != index || whale.level() != player.level()) continue;
            return local(player, whale).subtract(0, WhaleDeck.DECK_Y, 0).add(Vec3.atLowerCornerOf(WhalePlots.origin(index)));
        }
        return null;
    }

    /** Where someone lies in the bed whose head is at {@code cell}. */
    static Vec3 bedMiddle(SkyWhale whale, BlockPos cell) {
        return frame(whale).toWorld(new Vec3(cell.getX() + .5, WhaleDeck.DECK_Y + cell.getY() + .6875, cell.getZ() + .5));
    }

    /** Where someone lies, and which way their bed points in the world. */
    public record Lying(Vec3 at, float yaw) {}

    /** The deck bed that {@code sleepingPos} (the block of the world a sleeper's bed was in) stands for, if any. */
    public static @Nullable Lying lying(Entity sleeper, BlockPos sleepingPos) {
        Lying best = null;
        double near = 1.5 * 1.5;
        for (SkyWhale whale : decked(sleeper.level())) {
            if (whale.level() != sleeper.level() || whale.distanceToSqr(Vec3.atCenterOf(sleepingPos)) > REACH * REACH) continue;
            for (WhaleDeck.Cell cell : whale.deck().cells()) {
                if (!(cell.state().getBlock() instanceof BedBlock) || cell.state().getValue(BedBlock.PART) != BedPart.HEAD) continue;
                Vec3 at = bedMiddle(whale, cell.pos());
                double distance = at.distanceToSqr(Vec3.atCenterOf(sleepingPos));
                if (distance >= near) continue;
                near = distance;
                best = new Lying(at, cell.state().getValue(BedBlock.FACING).toYRot() + frame(whale).yaw());
            }
        }
        return best;
    }

    /** The decked whale whose deck {@code entity} is over, if any. */
    public static @Nullable SkyWhale under(Entity entity) {
        if (entity.isPassenger()) return null;
        if (entity instanceof ServerPlayer) {
            Walk walk = walk(entity);
            if (walk != null) return walk.whale();
        }
        var decked = decked(entity.level());
        if (decked.isEmpty()) return null;
        for (SkyWhale whale : decked) {
            if (whale.isRemoved() || whale.level() != entity.level() || !whale.harnessed()
                    || whale.distanceToSqr(entity) > REACH * REACH) continue;
            if (WhaleDeck.aboard(frame(whale).toLocal(entity.position()))) return whale;
        }
        return null;
    }

    public static WhaleDeck.Frame frame(SkyWhale whale) {
        WhaleDeck.Frame frame = whale.level().isClientSide() ? FRAMES.get(whale.getId()) : null;
        return frame != null ? frame : whale.frame();
    }

    /**
     * The client player's movement after the world's blocks have had their say ({@code collided}), now
     * also stopped by the deck they are on.
     */
    public static Vec3 collide(Entity entity, Vec3 collided) {
        if (entity.noPhysics || collided.lengthSqr() == 0) return collided;
        // A player is walked by their own game (the server checks where that leaves them, see walked); loose
        // things on both sides (the client's guess at a dropped item's fall must agree with the server's).
        if (entity instanceof Player ? !entity.level().isClientSide() : !cargo(entity)) return collided;
        SkyWhale whale = under(entity);
        if (whale == null) return collided;
        WhaleDeck.Frame frame = frame(whale);
        Vec3 feet = frame.toLocal(entity.position());
        Vec3 local = whale.deck().collide(body(entity, feet), frame.direction(collided, true), entity.maxUpStep(), entity.onGround());
        return frame.direction(local, false);
    }

    /** Server: whether a player who seems to hover is in fact standing on a deck. */
    public static boolean standing(Entity entity) {
        return under(entity) != null;
    }
}
