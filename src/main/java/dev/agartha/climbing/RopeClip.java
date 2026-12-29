package dev.agartha.climbing;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.network.RopeClipPayload;
import dev.agartha.registry.AgarthaItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Clipping into rope with the Climbing Clip, worn on the belt (a Curios belt slot; without Curios,
 * carried anywhere in the inventory).
 *
 * <p>The Agartha action key clips into the rope or piton within reach, or unclips. Clipped, the
 * climber is tied to a chain of anchors: the piton (or underside) the rope hangs from, then every
 * piton they set while clipped, which the rope is clipped through. The one holding them is the
 * nearest of those, or of the pitons along the fixed rope they hang on, at or above the harness
 * ({@link #activeAnchor}): the last one their harness passed, going up or down.
 *
 * <p><b>The rope out is real rope.</b> From the last anchor to the harness it is led out of the
 * climber's inventory as they move away (one Expedition Rope a block) and comes back as they come
 * closer. With none left they cannot get farther from the anchor. On a fixed line the clip slides
 * along it and the paid-out length is measured from the active anchor. Setting a piton fixes the
 * rope out so far between the two anchors; unclipping pulls all of it back through.
 *
 * <p><b>A fall</b> (going down off the ground, rope and walls, or off rope when the arms give out;
 * never going up) is stopped after at most {@link #FALL_FACTOR} times the distance to the anchor,
 * with a little damage ({@link #CATCH_DAMAGE} a block past two). It locks the rope at the length out when it began, plus {@link #SLACK} of stretch,
 * and the climber swings in below where it is tied: on a fixed line after only the slack, leading
 * above the last piton as far below it as they were above it. Caught, they hang; holding jump hauls
 * them up the rope (stamina as rope climbing); a Rope Brake in hand rests them (see {@link Climbing}). The client
 * moves its own player, so the rope holds it there; the server leads rope out and in, checks the
 * anchors and forgives the fall distance of a caught fall. The rope is drawn as leads
 * ({@code dev.agartha.client.RopeLineRenderer}).
 */
public final class RopeClip {
    /** Rope stretch: how far past the rope out a fall goes, and what a free climber may stray. */
    public static final double SLACK = 1.5;
    /** Beyond the rope by this much (a teleport, a pearl): the rope pulls free and the climber is unclipped. */
    private static final double TORN_FREE = 8;
    /** How far from the body a rope or piton can be clipped into. */
    public static final double REACH = 1.5;
    /** A clipped fall goes no farther than this times the distance from the harness to the anchor. */
    public static final double FALL_FACTOR = 1.5;
    /** Damage for each block a caught fall went past {@link #CATCH_FREE}, . */
    private static final float CATCH_DAMAGE = 0.9F, CATCH_FREE = 1.5F;
    /** Blocks a tick hauled up the rope while hanging and holding jump. */
    public static final double PRUSIK_SPEED = 0.12;
    /** The harness, above the feet. */
    public static final double HARNESS = 0.9;
    private static final int MAX_ANCHORS = 8;

    public static final class State {
        /** Anchors, oldest first. */
        final List<BlockPos> anchors = new ArrayList<>();
        /** Rope led out from the last anchor (or the fixed line below it) to the harness. */
        int ropeOut;
        /** Rope fixed between the anchors, given back on unclipping. */
        int chainRope;
        /** A fall in progress or a caught climber: the rope is locked at this length from this point. */
        @Nullable Vec3 lockFrom;
        double lockLength;
        boolean hauling;
        /** The rope has come tight and holds the climber (not merely a fall that has begun). */
        boolean caught;
        double clientFloorY;
        /** The lowest the feet may fall in this fall: 1.5 times the distance to the anchor below the start. */
        double floorY;
        /** The server's own view of a fall: where the rope is held while it leads no more out. */
        @Nullable Vec3 heldFrom;
        boolean outOfRopeSaid;
        double lastY = Double.NaN;
        /** The piton (or underside) holding the climber: the last one their harness passed. */
        @Nullable BlockPos active;
        /** The active piton the server last told the clients of. */
        @Nullable BlockPos sentActive;
        /** The harness height when {@link #active} was last looked at, to see what it passed since. */
        @Nullable Vec3 passAt;
        @Nullable ResourceKey<Level> dimension;
        @Nullable Vec3 lastSafe;
        @Nullable BlockPos fixedOrigin;
        @Nullable BlockPos warnedAnchor;
        double fallStartY = Double.NaN;
        boolean shockResolved;

        void clear() {
            anchors.clear();
            ropeOut = chainRope = 0;
            lockFrom = heldFrom = null;
            hauling = caught = false;
            lastY = Double.NaN;
            outOfRopeSaid = false;
            active = null;
            passAt = null;
            lastSafe = null;
            fixedOrigin = null;
            warnedAnchor = null;
            fallStartY = Double.NaN;
            shockResolved = false;
        }
    }

    private static final Map<Player, State> SERVER = new WeakHashMap<>();
    /** The local player's, on the client thread only. */
    private static final State CLIENT = new State();
    /** Whether the local player holds jump; set by the client. */
    public static BooleanSupplier clientJump = () -> false;
    /** Every clipped player the client knows of (entity id to anchors), for drawing their rope. Client thread. */
    public static final Map<Integer, List<BlockPos>> CLIENT_ROPES = new java.util.HashMap<>();
    /** The piton holding each clipped player the client knows of. Client thread. */
    public static final Map<Integer, BlockPos> CLIENT_ACTIVE = new java.util.HashMap<>();

    private RopeClip() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Pre.class, event -> {
            Player player = event.getEntity();
            if (Climbing.enabled(player) && player.level().isClientSide()
                    && player.isLocalPlayer() && !CLIENT.anchors.isEmpty()) {
                tether(player, CLIENT, clientJump.getAsBoolean());
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) unclip(player, null);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) send(player, new State());
        });
        // Logging out keeps the climber clipped in: the state is saved with the player (see save) and
        // taken up again on logging in, with the rope still out of the pack.
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                State state = SERVER.get(player);
                if (state != null) save(player, state);
            }
            SERVER.remove(event.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) restore(player);
        });
        // Someone new sees a clipped climber: tell them where the rope runs.
        NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, event -> {
            if (event.getTarget() instanceof ServerPlayer climber && event.getEntity() instanceof ServerPlayer watcher) {
                State state = SERVER.get(climber);
                if (state != null && !state.anchors.isEmpty()) PacketDistributor.sendToPlayer(watcher, payload(climber, state));
            }
        });
    }

    // ---- State ----

    private static @Nullable State state(Player player) {
        if (player.level().isClientSide()) return player.isLocalPlayer() ? CLIENT : null;
        return SERVER.get(player);
    }

    public static boolean clipped(Player player) {
        if (!Climbing.enabled(player)) return false;
        State state = state(player);
        return state != null && !state.anchors.isEmpty();
    }

    /** The anchors the player is clipped to, oldest first (a copy). */
    public static List<BlockPos> anchors(Player player) {
        State state = state(player);
        return state == null ? List.of() : List.copyOf(state.anchors);
    }

    /** Rope led out from the last anchor to the harness. */
    public static int ropeOut(Player player) {
        State state = state(player);
        return state == null ? 0 : state.ropeOut;
    }

    /** Rope fixed between the anchors. */
    public static int chainRope(Player player) {
        State state = state(player);
        return state == null ? 0 : state.chainRope;
    }

    /** The server holds the rope on them: falling or hanging in the harness (not on rope, wall or
     *  ground). Server only: the client has no view of the server's map (and must not touch it). */
    public static boolean held(Player player) {
        if (player.level().isClientSide()) return false;
        State state = SERVER.get(player);
        return state != null && !state.anchors.isEmpty() && state.heldFrom != null;
    }

    /** Hanging on the rope after a fall (the rope locked and holding them). */
    public static boolean hanging(Player player) {
        if (!Climbing.enabled(player)) return false;
        State state = state(player);
        return state != null && !state.anchors.isEmpty() && state.lockFrom != null && !supported(player);
    }

    /** The rope has caught a fall and holds the climber: past the start of the fall, at the end of
     *  the rope or the fall's floor. A fall that has only just begun is not caught. Either side. */
    public static boolean caught(Player player) {
        if (!Climbing.enabled(player)) return false;
        State state = state(player);
        return state != null && !state.anchors.isEmpty() && state.caught
                && (state.lockFrom != null || state.heldFrom != null) && !supported(player);
    }

    /** Climbing turned off (or off when they died): unclip, giving the rope back (dropped if dead). */
    public static void releaseDisabled(ServerPlayer player) {
        State state = SERVER.get(player);
        if (state != null && !state.anchors.isEmpty()) unclip(player, "message.agartha.clip.off");
    }

    /** The client hears a player's rope from the server: its own moves it, anyone's is drawn. */
    public static void receive(int entityId, boolean self, List<BlockPos> anchors, BlockPos active, int ropeOut, int chainRope) {
        if (anchors.isEmpty()) {
            CLIENT_ROPES.remove(entityId);
            CLIENT_ACTIVE.remove(entityId);
        } else {
            CLIENT_ROPES.put(entityId, List.copyOf(anchors));
            CLIENT_ACTIVE.put(entityId, active.immutable());
        }
        if (!self) return;
        if (anchors.isEmpty() || !anchors.equals(CLIENT.anchors)) {
            CLIENT.clear();
            CLIENT.anchors.addAll(anchors);
        }
        // The server's word on which piton holds them (the client passes pitons itself too, at once).
        if (!anchors.isEmpty()) {
            if (CLIENT.active != null && !CLIENT.active.equals(active)) {
                CLIENT.lockFrom = null;
                CLIENT.caught = false;
            }
            CLIENT.active = active.immutable();
        }
        CLIENT.ropeOut = ropeOut;
        CLIENT.chainRope = chainRope;
    }

    public static void clientReset() {
        CLIENT.clear();
        CLIENT_ROPES.clear();
        CLIENT_ACTIVE.clear();
    }

    /** Worn on the belt with Curios; carried anywhere without it. */
    public static boolean wearsClip(Player player) {
        Item clip = AgarthaItems.CLIMBING_CLIP.get();
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            return !dev.agartha.compat.CuriosCompat.stack(player, clip).isEmpty();
        }
        return player.getInventory().contains(stack -> stack.is(clip));
    }

    // ---- Where the rope runs ----

    /** Where the rope to the harness runs from: the eye of the piton the clip is in (rope led out is
     *  counted from there, up and down as well as across, fixed line or not). */
    public static Vec3 attachPoint(Level level, BlockPos anchor, Vec3 harness) {
        return Vec3.atCenterOf(anchor);
    }

    /** How far to the side of a piton the harness may pass it and still be clipped through it. */
    private static final double PASS_REACH = 2.0;

    /** Keeps the piton holding the climber: the last one their harness passed, up or down, of the
     *  anchors clipped and every piton on the fixed lines they hang on. A fall in progress keeps the
     *  piton it fell from (the rope runs over that one), and passes nothing. Returns the piton. */
    static BlockPos updateActive(Level level, State state, Vec3 harness, boolean falling) {
        Vec3 from = state.passAt;
        state.passAt = harness;
        if (state.active == null || !state.anchors.contains(state.active) && !fixedAnchorHolds(level, state.active)) {
            state.active = state.anchors.getLast();
            return state.active;
        }
        if (falling || from == null || from.equals(harness)) return state.active;
        BlockPos[] passed = {null};
        java.util.function.Consumer<BlockPos> consider = pos -> {
            if (pos.equals(state.active) || !passes(level, pos, from, harness)) return;
            // Several passed in one tick: the one passed last, nearest the harness now.
            if (passed[0] == null || Vec3.atCenterOf(pos).distanceToSqr(harness) < Vec3.atCenterOf(passed[0]).distanceToSqr(harness)) {
                passed[0] = pos;
            }
        };
        network(level, state.anchors, consider);
        if (passed[0] != null) state.active = passed[0];
        return state.active;
    }

    /** Whether the harness, going from {@code from} to {@code to}, passed the piton at {@code pos}: up or
     *  down past its height close beside it, or (a piton with a traverse through it) sideways past it
     *  along the wall, close below or above it. */
    private static boolean passes(Level level, BlockPos pos, Vec3 from, Vec3 to) {
        Vec3 centre = Vec3.atCenterOf(pos);
        double dx = to.x - centre.x, dz = to.z - centre.z;
        if ((from.y < centre.y) != (to.y < centre.y) && dx * dx + dz * dz <= PASS_REACH * PASS_REACH) return true;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof IronPitonBlock) || !IronPitonBlock.wallMounted(state)
                || !state.getValue(IronPitonBlock.LINED)) return false;
        Direction.Axis along = state.getValue(IronPitonBlock.FACING).getClockWise().getAxis();
        Direction.Axis out = along == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        double c = centre.get(along);
        return (from.get(along) < c) != (to.get(along) < c) && Math.abs(to.y - centre.y) <= PASS_REACH
                && Math.abs(to.get(out) - centre.get(out)) <= PASS_REACH;
    }

    /** Every piton (and underside) on the rope the clip runs on: the anchors, the vertical lines
     *  through them and through every piton found, and the traverses through lined pitons. */
    private static void network(Level level, List<BlockPos> anchors, java.util.function.Consumer<BlockPos> out) {
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>(anchors);
        while (!queue.isEmpty() && seen.size() < 64) {
            BlockPos at = queue.poll();
            if (!seen.add(at) || !level.isLoaded(at)) continue;
            out.accept(at);
            java.util.function.Consumer<BlockPos> found = pos -> {
                if (!seen.contains(pos)) queue.add(pos);
            };
            onLine(level, at, found);
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof IronPitonBlock && IronPitonBlock.wallMounted(state)
                    && state.getValue(IronPitonBlock.LINED)) {
                Direction along = state.getValue(IronPitonBlock.FACING).getClockWise();
                for (Direction way : new Direction[] {along, along.getOpposite()}) {
                    BlockPos pos = at.relative(way);
                    if (level.isLoaded(pos) && Traverse.directLink(state, level.getBlockState(pos), way)) {
                        found.accept(pos.immutable());
                        continue;
                    }
                    Direction facing = state.getValue(IronPitonBlock.FACING);
                    for (int n = 0; n <= Traverse.MAX_SPAN && level.isLoaded(pos) && Traverse.matchesLine(level.getBlockState(pos), facing); n++) pos = pos.relative(way);
                    if (!pos.equals(at.relative(way)) && level.isLoaded(pos) && Traverse.alignedPiton(level.getBlockState(pos), facing)) found.accept(pos.immutable());
                }
            }
        }
    }

    private static BlockPos active(State state) {
        return state.active != null ? state.active : state.anchors.getLast();
    }

    /** The pitons (and the underside it hangs from) along the rope line through {@code anchor}. */
    private static void onLine(Level level, BlockPos anchor, java.util.function.Consumer<BlockPos> out) {
        BlockState at = level.getBlockState(anchor);
        boolean floor = at.getBlock() instanceof IronPitonBlock && at.getValue(IronPitonBlock.FLOOR);
        BlockPos pos = floor ? IronPitonBlock.ropeTop(at, anchor) : anchor.below();
        for (int n = 0; n < 160 && level.isLoaded(pos) && onLine(level.getBlockState(pos)); n++, pos = pos.below()) {
            if (level.getBlockState(pos).getBlock() instanceof IronPitonBlock) out.accept(pos.immutable());
        }
        // A floor piton's rope goes over the edge and down only.
        if (floor || at.getBlock() instanceof IronPitonBlock && at.getValue(IronPitonBlock.CEILING)) return;
        pos = anchor.above();
        for (int n = 0; n < 160 && level.isLoaded(pos) && onLine(level.getBlockState(pos)); n++, pos = pos.above()) {
            if (level.getBlockState(pos).getBlock() instanceof IronPitonBlock) out.accept(pos.immutable());
        }
        // Rope hanging straight from an underside: that is the line's top anchor.
        if (level.getBlockState(pos.below()).is(Climbing.ropeBlock()) && Climbing.canHoldRope(level, pos)) out.accept(pos.immutable());
    }

    private static boolean onLine(BlockState state) {
        return Climbing.isRope(state);
    }

    /** The anchor holding {@code player} now (null if not clipped). */
    public static @Nullable BlockPos activeAnchor(Player player) {
        State state = state(player);
        if (state == null || state.anchors.isEmpty()) return null;
        return active(state);
    }

    public static Vec3 harness(Player player) {
        return player.position().add(0, HARNESS, 0);
    }

    /** Expedition Rope in the inventory: what can still be led out (creative: as much as allowed). */
    public static int ropeInHand(Player player) {
        if (player.getAbilities().instabuild) return player.level().getHeight();
        return player.getInventory().countItem(Climbing.ropeItem());
    }

    /** How far the harness may get from where the rope is tied: the rope out and what is left to lead out. */
    private static double reach(Player player, State state) {
        return state.ropeOut + ropeInHand(player) + SLACK;
    }

    // ---- Clipping in and out (server) ----

    /** The Agartha action key. Returns whether it was taken (clipped in or out, or said why not); false
     *  without a clip, so the key can do its other work. */
    public static boolean action(ServerPlayer player) {
        if (!wearsClip(player)) return false;
        State state = SERVER.get(player);
        if (state != null && !state.anchors.isEmpty()) {
            unclip(player, "message.agartha.clip.off");
            player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("climb.unclip"), SoundSource.PLAYERS, 0.8F, 1F);
            return true;
        }
        BlockPos anchor = findAnchor(player.level(), player);
        if (anchor == null) {
            var focus = dev.agartha.registry.AgarthaVrilItems.BONE_FOCUS.get();
            if (player.getMainHandItem().is(focus) || player.getOffhandItem().is(focus)) return false;
            player.sendOverlayMessage(Component.translatable("message.agartha.clip.none"));
            return true;
        }
        clipTo(player, anchor);
        player.sendOverlayMessage(Component.translatable("message.agartha.clip.on"));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("climb.clip"), SoundSource.PLAYERS, 0.8F, 1F);
        return true;
    }

    /** Clips {@code player} to {@code anchor} alone, leading out the rope to reach them. */
    public static void clipTo(ServerPlayer player, BlockPos anchor) {
        State state = SERVER.computeIfAbsent(player, p -> new State());
        if (!state.anchors.isEmpty()) unclip(player, null);
        state.clear();
        state.anchors.add(anchor.immutable());
        state.active = anchor.immutable();
        state.fixedOrigin = anchor.immutable();
        state.lastSafe = player.position();
        state.dimension = player.level().dimension();
        lead(player, state, false);
        send(player, state);
    }

    /** Whether {@code player} could clip their rope through the piton at {@code pos} with rope in hand:
     *  clipped in, the piton within {@link #REACH} and not on their rope already. Either side. */
    public static boolean canClipThrough(Player player, BlockPos pos) {
        State state = state(player);
        return state != null && !state.anchors.isEmpty() && !state.anchors.contains(pos)
                && player.getBoundingBox().inflate(REACH).intersects(new AABB(pos));
    }

    /** A clipped climber used rope on a piton: the rope is clipped through it, and the rope out so far
     *  stays between the last anchor and this one. */
    public static void pitonPlaced(ServerPlayer player, BlockPos pos) {
        State state = SERVER.get(player);
        if (state == null || state.anchors.isEmpty() || state.anchors.getLast().equals(pos)) return;
        state.chainRope += state.ropeOut;
        state.ropeOut = 0;
        state.anchors.remove(pos);
        state.anchors.add(pos.immutable());
        while (state.anchors.size() > MAX_ANCHORS) state.anchors.removeFirst();
        state.active = pos.immutable();
        state.passAt = null;
        state.lockFrom = state.heldFrom = null;
        state.caught = false;
        state.warnedAnchor = null;
        state.fallStartY = Double.NaN;
        state.shockResolved = false;
        lead(player, state, false);
        player.sendOverlayMessage(Component.translatable("message.agartha.clip.through"));
        send(player, state);
    }

    /** Unclips, pulling every length of rope out back into the inventory (what won't fit drops). */
    public static void unclip(ServerPlayer player, @Nullable String message) {
        State state = SERVER.get(player);
        boolean was = state != null && !state.anchors.isEmpty();
        if (was) give(player, state.ropeOut + state.chainRope);
        if (state != null) state.clear();
        if (message != null) player.sendOverlayMessage(Component.translatable(message));
        if (was || message == null) send(player, state == null ? new State() : state);
    }

    private static RopeClipPayload payload(ServerPlayer player, State state) {
        state.sentActive = state.anchors.isEmpty() ? null : active(state);
        return new RopeClipPayload(player.getId(), List.copyOf(state.anchors),
                state.sentActive == null ? BlockPos.ZERO : state.sentActive, state.ropeOut, state.chainRope);
    }

    private static void send(ServerPlayer player, State state) {
        save(player, state);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload(player, state));
    }

    /** Where the clip is kept on the player between sessions. */
    private static final String SAVE_KEY = "agartha:rope_clip";

    /** Keeps the clip in the player's saved data, so it survives logging out and the world closing.
     *  Called whenever it changes (every send), so it is current whenever the player is saved. */
    private static void save(ServerPlayer player, State state) {
        net.minecraft.nbt.CompoundTag data = player.getPersistentData();
        if (state.anchors.isEmpty()) {
            data.remove(SAVE_KEY);
            return;
        }
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putLongArray("anchors", state.anchors.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putLong("active", active(state).asLong());
        if (state.fixedOrigin != null) tag.putLong("fixed_origin", state.fixedOrigin.asLong());
        tag.putInt("rope_out", state.ropeOut);
        tag.putInt("chain_rope", state.chainRope);
        tag.putString("dimension", player.level().dimension().toString());
        if (state.heldFrom != null && validCatch(player, state, state.heldFrom, state.floorY)) {
            tag.putBoolean("caught", true);
            tag.putDouble("catch_x", state.heldFrom.x);
            tag.putDouble("catch_y", state.heldFrom.y);
            tag.putDouble("catch_z", state.heldFrom.z);
            tag.putDouble("catch_floor", state.floorY);
            tag.putDouble("fall_start_y", state.fallStartY);
            tag.putBoolean("shock_resolved", state.shockResolved);
        }
        data.put(SAVE_KEY, tag);
    }

    /** Logging in: clipped in again as when they left, with the rope as it was. */
    private static void restore(ServerPlayer player) {
        net.minecraft.nbt.CompoundTag tag = player.getPersistentData().getCompoundOrEmpty(SAVE_KEY);
        if (tag.isEmpty()) return;
        long[] anchors = tag.contains("anchors") ? tag.getLongArray("anchors").orElse(new long[0]) : new long[0];
        State state = SERVER.computeIfAbsent(player, p -> new State());
        state.clear();
        if (anchors.length == 0 || !tag.contains("dimension")
                || !tag.getStringOr("dimension", "").equals(player.level().dimension().toString())) {
            player.getPersistentData().remove(SAVE_KEY);
            return;
        }
        for (long anchor : anchors) state.anchors.add(BlockPos.of(anchor));
        BlockPos active = BlockPos.of(tag.contains("active") ? tag.getLongOr("active", 0L) : anchors[anchors.length - 1]);
        if (tag.contains("fixed_origin")) state.fixedOrigin = BlockPos.of(tag.getLongOr("fixed_origin", 0L));
        else if (fixedAnchorHolds(player.level(), BlockPos.of(anchors[0]))) state.fixedOrigin = BlockPos.of(anchors[0]);
        state.lastSafe = player.position();
        state.active = state.anchors.contains(active) || anchorHolds(player.level(), active) ? active : state.anchors.getLast();
        state.ropeOut = tag.contains("rope_out") ? tag.getIntOr("rope_out", 0) : 0;
        state.chainRope = tag.contains("chain_rope") ? tag.getIntOr("chain_rope", 0) : 0;
        state.dimension = player.level().dimension();
        state.lastY = player.getY();
        state.passAt = harness(player);
        if (tag.contains("caught") && tag.getBooleanOr("caught", false)) {
            Vec3 from = new Vec3(tag.contains("catch_x") ? tag.getDoubleOr("catch_x", Double.NaN) : Double.NaN,
                    tag.contains("catch_y") ? tag.getDoubleOr("catch_y", Double.NaN) : Double.NaN,
                    tag.contains("catch_z") ? tag.getDoubleOr("catch_z", Double.NaN) : Double.NaN);
            double floor = tag.contains("catch_floor") ? tag.getDoubleOr("catch_floor", Double.NaN) : Double.NaN;
            if (validCatch(player, state, from, floor)) {
                state.heldFrom = from;
                state.caught = true;
                state.floorY = floor;
                state.fallStartY = tag.contains("fall_start_y") ? tag.getDoubleOr("fall_start_y", Double.NaN) : Double.NaN;
                state.shockResolved = tag.contains("shock_resolved") && tag.getBooleanOr("shock_resolved", false);
            }
        }
        send(player, state);
    }

    private static boolean validCatch(ServerPlayer player, State state, Vec3 from, double floor) {
        if (state.anchors.isEmpty() || state.active == null || !Double.isFinite(from.x)
                || !Double.isFinite(from.y) || !Double.isFinite(from.z) || !Double.isFinite(floor)
                || !player.level().isLoaded(state.active) || !anchorHolds(player.level(), state.active)
                || !from.equals(attachPoint(player.level(), state.active, harness(player)))
                || supported(player) || state.ropeOut < 0) return false;
        double distance = harness(player).distanceTo(from);
        double drop = player.getY() - floor;
        return distance <= state.ropeOut + SLACK + 0.65 && drop >= -0.65
                && drop <= Math.max(SLACK, FALL_FACTOR * distance) + 0.65;
    }

    /** Anyone clipped into this line or its anchors, including the player retrieving it. */
    public static boolean usesAny(Level level, java.util.Set<BlockPos> positions) {
        for (var entry : SERVER.entrySet()) {
            Player climber = entry.getKey();
            State state = entry.getValue();
            if (climber.level() != level || !climber.isAlive() || state.anchors.isEmpty()) continue;
            if (positions.contains(active(state)) || state.anchors.stream().anyMatch(positions::contains)) return true;
        }
        return false;
    }

    /** Warn before another climber's anchor or nearby line is removed. */
    public static boolean occupied(Level level, BlockPos pos, Player actor) {
        for (var entry : SERVER.entrySet()) {
            Player climber = entry.getKey();
            State state = entry.getValue();
            if (climber == actor || climber.level() != level || state.anchors.isEmpty()) continue;
            if (state.anchors.contains(pos) || pos.equals(state.active)) return true;
            BlockPos anchor = active(state);
            // The whole run of the fixed line between the anchor and the climber, however long the lead.
            if (anchor.getX() == pos.getX() && anchor.getZ() == pos.getZ()
                    && pos.getY() >= Math.min(anchor.getY(), climber.getY()) - 3
                    && pos.getY() <= Math.max(anchor.getY(), climber.getY()) + 3) return true;
            if (Math.abs(anchor.getY() - pos.getY()) <= 1 && anchor.distManhattan(pos) <= Traverse.MAX_SPAN) return true;
        }
        return false;
    }

    /** The nearest piton with rope set in it within {@link #REACH} of the body: the clip goes into a
     *  piton's eye, so with none in reach (rope alone, an empty piton) there is nothing to clip to. */
    public static @Nullable BlockPos findAnchor(Level level, Player player) {
        AABB box = player.getBoundingBox().inflate(REACH);
        Vec3 centre = player.getBoundingBox().getCenter();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof IronPitonBlock) || !IronPitonBlock.hasRope(state)) continue;
            double distance = centre.distanceToSqr(Vec3.atCenterOf(pos));
            if (distance < bestDistance) {
                bestDistance = distance;
                best = pos.immutable();
            }
        }
        return best;
    }

    private static boolean fixedAnchorHolds(Level level, BlockPos pos) {
        BlockState block = level.getBlockState(pos);
        return block.getBlock() instanceof IronPitonBlock && IronPitonBlock.hasRope(block)
                || !(block.getBlock() instanceof IronPitonBlock) && block.isFaceSturdy(level, pos, Direction.DOWN)
                && Climbing.isRope(level.getBlockState(pos.below()));
    }

    /** A piton, or a block with rope hanging from it. */
    public static boolean anchorHolds(Level level, BlockPos pos) {
        BlockState block = level.getBlockState(pos);
        return block.getBlock() instanceof IronPitonBlock ? block.canSurvive(level, pos) : fixedAnchorHolds(level, pos);
    }

    // ---- The rope holding the climber (the client, for its own player) ----

    /** One tick of the rope holding {@code player}, before they move. Free (on the ground, a rope or
     *  a wall), they may go as far as the rope out and in the inventory reaches. Falling or hanging,
     *  the rope is locked at the length out when the fall began; jump hauls in along it. Past the
     *  rope's length, motion away from where it is tied is taken out, so they swing in under it. */
    public static void tether(Player player, State state, boolean jump) {
        if (state.anchors.isEmpty() || player.getAbilities().flying || player.isPassenger()) return;
        Level level = player.level();
        Vec3 v = player.getDeltaMovement();
        Vec3 harness = harness(player);
        boolean supported = supported(player);
        if (supported) {
            state.lockFrom = null;
            state.caught = false;
        }
        // A haul is a controlled displacement. Don't carry its residual upward speed
        // into a free tick when jump is released or stamina runs out.
        boolean wasHauling = state.hauling && state.lockFrom != null;
        state.hauling = false;
        BlockPos active = updateActive(level, state, harness, state.lockFrom != null);
        Vec3 from;
        double length;
        // Only a fall locks the rope: climbing or jumping up, it leads out as from a hold.
        if (supported || state.lockFrom == null && v.y > -0.05) {
            from = attachPoint(level, active, harness);
            length = reach(player, state);
        } else {
            if (state.lockFrom == null) {
                // The fall begins: the rope locks here, at what is out (or what reaches them now, if
                // the server has not caught up yet).
                BlockPos holding = active;
                state.lockFrom = attachPoint(level, holding, harness);
                state.lockLength = Math.max(state.ropeOut,
                        Math.min(harness.distanceTo(state.lockFrom) - SLACK, state.ropeOut + ropeInHand(player)));
                // However the rope runs, a clipped fall goes no farther than half again the distance
                // to the anchor it is tied to.
                double toAnchor = harness.distanceTo(Vec3.atCenterOf(holding));
                state.clientFloorY = player.getY() - Math.max(SLACK, FALL_FACTOR * toAnchor);
            }
            state.hauling = jump && !Climbing.holdsClimbingGear(player) && Climbing.hasStamina(player) && state.lockLength > 0;
            if (state.hauling) state.lockLength = Math.max(0.0, state.lockLength - PRUSIK_SPEED);
            if (wasHauling && !state.hauling && v.y > 0 && v.y <= PRUSIK_SPEED) {
                v = new Vec3(v.x, 0, v.z);
                player.setDeltaMovement(v);
            }
            from = state.lockFrom;
            if (player.getY() + v.y < state.clientFloorY) {
                // Far enough: the rope comes tight here, and holds them at this length from now on.
                v = new Vec3(v.x, Math.min(0.0, state.clientFloorY - player.getY()), v.z);
                Vec3 at = new Vec3(harness.x + v.x, state.clientFloorY + HARNESS, harness.z + v.z);
                state.lockLength = Math.min(state.lockLength, Math.max(0.0, at.distanceTo(from) - SLACK));
                player.setDeltaMovement(v);
                state.caught = true;
            }
            length = state.lockLength + SLACK;
        }
        Vec3 next = harness.add(v);
        Vec3 out = next.subtract(from);
        double distance = out.length();
        if (distance <= length || distance < 1.0E-4) return;
        // Where this tick would take them, brought back onto the rope's length (no farther in a tick
        // than hauling or a lagging lead allows): an exact hold, so a hanging climber does not bob.
        Vec3 onRope = from.add(out.scale(length / distance));
        Vec3 pull = onRope.subtract(next);
        if (pull.length() > 0.3 + v.length()) pull = pull.normalize().scale(0.3 + v.length());
        v = v.add(pull);
        if (state.lockFrom != null) {
            // The rope takes the weight: a damped swing (the server deals with the fall).
            v = new Vec3(v.x * 0.9, v.y, v.z * 0.9);
            state.caught = true;
        }
        player.setDeltaMovement(v);
    }

    /** Limit the final air-control step to the caught rope radius without applying gravity twice. */
    public static Vec3 limitAirMovement(Player player, Vec3 movement) {
        State state = state(player);
        if (state == null || state.lockFrom == null || player.getAbilities().flying || player.isPassenger())
            return movement;
        Vec3 radial = harness(player).subtract(state.lockFrom);
        double length = state.lockLength + SLACK;
        Vec3 next = radial.add(movement);
        double distance = next.length();
        // Leave large pre-existing overruns to the bounded correction in tether().
        if (distance <= length || radial.lengthSqr() > (length + .001) * (length + .001)) return movement;
        return next.scale(length / distance).subtract(radial);
    }

    /** Holding on or standing: the ground, rope with strength to hold it, an ice wall, water. */
    private static boolean supported(Player player) {
        return player.onGround() || Climbing.onRope(player) && Climbing.hasStamina(player)
                || Climbing.gripsWall(player) || Traverse.holding(player) || player.isInWater();
    }

    /** The damage a caught fall of {@code fallDistance} blocks does. */
    public static float catchDamage(double fallDistance) {
        return Math.max(0F, ((float) fallDistance - CATCH_FREE) * CATCH_DAMAGE);
    }

    /** For validation: one tick of a (fake) server player as its own client would move it. */
    public static void simulate(ServerPlayer player, boolean jump) {
        State state = SERVER.get(player);
        if (state != null && !state.anchors.isEmpty()) tether(player, state, jump);
    }

    // ---- Leading rope out and in (server) ----

    /** Leads rope out of the inventory as the climber gets farther from where the rope is tied, and
     *  takes it back in as they come closer. Returns whether the rope out changed. */
    private static boolean lead(ServerPlayer player, State state, boolean falling) {
        Vec3 harness = harness(player);
        Vec3 from = state.heldFrom != null ? state.heldFrom
                : attachPoint(player.level(), active(state), harness);
        int needed = Math.max(0, Mth.ceil(harness.distanceTo(from) - SLACK));
        if (needed > state.ropeOut) {
            // A locked rope (a fall) leads out nothing more: what stretches is the slack.
            if (state.heldFrom != null) return false;
            int taken = take(player, needed - state.ropeOut);
            state.ropeOut += taken;
            if (state.ropeOut < needed && !state.outOfRopeSaid) {
                state.outOfRopeSaid = true;
                player.sendOverlayMessage(Component.translatable("message.agartha.clip.out_of_rope"));
            }
            return taken > 0;
        }
        if (needed < state.ropeOut) state.outOfRopeSaid = false;
        // Coming back in (or hauling up): the slack is taken in, a length's give so it doesn't flicker.
        // Not while falling on a locked rope: past the piton the rope is still out.
        if (needed < state.ropeOut - 1 && !(falling && state.heldFrom != null)) {
            give(player, state.ropeOut - needed);
            state.ropeOut = needed;
            return true;
        }
        return false;
    }

    /** Takes up to {@code count} rope from the inventory and returns how many (creative: all, free). */
    private static int take(ServerPlayer player, int count) {
        if (player.getAbilities().instabuild) return count;
        int taken = 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && taken < count; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(Climbing.ropeItem())) continue;
            int n = Math.min(stack.getCount(), count - taken);
            stack.shrink(n);
            taken += n;
        }
        return taken;
    }

    private static void give(ServerPlayer player, int count) {
        if (player.getAbilities().instabuild) return;
        while (count > 0) {
            ItemStack coil = new ItemStack(Climbing.ropeItem(), Math.min(count, 64));
            count -= coil.getCount();
            if (player.isAlive()) player.getInventory().placeItemBackInInventory(coil);
            else player.spawnAtLocation(player.level(), coil);
        }
    }

    /** A deterministic gameplay load: longer falls add energy, while more rope reduces the shock.
     * Short slips and static body weight stay far below even the weakest material's limit. */
    /** The load a caught fall puts on the anchor. Mostly the fall factor (fall over the rope that
     *  stretches to catch it, capped at 2), as with real rope, plus a little for the length of the
     *  fall: a long fall on plenty of rope is gentler than a short one on very little, so a failed
     *  piton does not always take the next one with it. Fresh stone (10.9) holds a factor-1.5 fall;
     *  ice (6.8) and snow (5.7) do not. */
    public static double shockLoad(double fallDistance, double ropeLength) {
        double fall = Math.max(0, fallDistance);
        double factor = Math.min(2.0, fall / Math.max(1.0, ropeLength + SLACK));
        return 2 + 4 * factor + 0.1 * fall;
    }

    /** Evaluate only an actual unsupported fall. A warning can precede the arrest; an anchor
     * fails only once the falling climber reaches the end of the tether. */
    private static boolean checkShock(ServerPlayer player, State state, BlockPos anchor, double fall, boolean taut, boolean arrest) {
        Level level = player.level();
        if (state.shockResolved || player.getAbilities().instabuild || !level.isLoaded(anchor)
                || !(level.getBlockState(anchor).getBlock() instanceof IronPitonBlock)) return false;
        double load = shockLoad(fall, state.ropeOut);
        double limit = IronPitonBlock.shockLimit(level, anchor);
        double projectedFall = Double.isNaN(state.fallStartY) ? fall : Math.max(fall, state.fallStartY - state.floorY);
        if ((load >= limit * .70 || shockLoad(projectedFall, state.ropeOut) >= limit)
                && !anchor.equals(state.warnedAnchor)) {
            state.warnedAnchor = anchor.immutable();
            level.playSound(null, anchor, AgarthaSounds.cue("climb.strain"), SoundSource.BLOCKS, 0.9F, 1F);
            player.sendOverlayMessage(Component.translatable("message.agartha.clip.anchor_straining"));
        }
        if (!taut || fall < 2.5) return false;
        if (load >= limit) {
            failAnchor(player, anchor);
            return true;
        }
        if (arrest) {
            state.shockResolved = true;
            BlockState block = level.getBlockState(anchor);
            int wear = block.getValue(IronPitonBlock.WEAR);
            if (load >= limit * .55 && wear < IronPitonBlock.MAX_WEAR) {
                level.setBlock(anchor, block.setValue(IronPitonBlock.WEAR, wear + 1), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                level.playSound(null, anchor, AgarthaSounds.cue("climb.wear"), SoundSource.BLOCKS, .75F, 1F);
                player.sendOverlayMessage(Component.translatable("message.agartha.piton.worn"));
            }
        }
        return false;
    }

    /** Keep the closest reachable surviving protection on the connected rope, if there is enough
     * paid-out rope to reach it. A failed eye is destroyed without dropping a reusable piton. */
    private static void failAnchor(ServerPlayer player, BlockPos failed) {
        Level level = player.level();
        var connected = new java.util.LinkedHashSet<BlockPos>();
        network(level, List.of(failed), connected::add);
        connected.remove(failed);
        var affected = SERVER.entrySet().stream()
                .filter(entry -> entry.getKey() instanceof ServerPlayer climber && climber.level() == level
                        && climber.isAlive() && !entry.getValue().anchors.isEmpty() && failed.equals(active(entry.getValue())))
                .map(entry -> (ServerPlayer) entry.getKey()).toList();
        level.destroyBlock(failed, false);
        level.playSound(null, failed, AgarthaSounds.cue("climb.fail"), SoundSource.BLOCKS, 1.2F, 1F);
        for (ServerPlayer climber : affected) transferAfterFailure(climber, SERVER.get(climber), failed, connected);
    }

    private static void transferAfterFailure(ServerPlayer player, State state, BlockPos failed, java.util.Set<BlockPos> connected) {
        Level level = player.level();
        Vec3 harness = harness(player);
        var candidates = new java.util.LinkedHashSet<>(state.anchors);
        candidates.addAll(connected);
        candidates.remove(failed);
        state.anchors.removeIf(pos -> !anchorHolds(level, pos));
        if (failed.equals(state.fixedOrigin)) state.fixedOrigin = null;
        int available = state.ropeOut + state.chainRope + ropeInHand(player);
        BlockPos backup = candidates.stream().filter(level::isLoaded).filter(pos -> anchorHolds(level, pos))
                .filter(pos -> harness.distanceTo(Vec3.atCenterOf(pos)) <= available + SLACK)
                .min(java.util.Comparator.comparingDouble(pos -> harness.distanceToSqr(Vec3.atCenterOf(pos))))
                .orElse(null);
        if (backup == null) {
            // unclip normally returns rope when the chain is nonempty. The failed eye may have
            // been the only one, so return its paid-out rope before clearing the empty chain.
            if (state.anchors.isEmpty()) {
                give(player, state.ropeOut + state.chainRope);
                state.clear();
                send(player, state);
                player.sendOverlayMessage(Component.translatable("message.agartha.clip.anchor_failed"));
            } else unclip(player, "message.agartha.clip.anchor_failed");
        } else {
            int need = Math.max(0, Mth.ceil(harness.distanceTo(Vec3.atCenterOf(backup)) - SLACK));
            int transfer = Math.min(state.chainRope, Math.max(0, need - state.ropeOut));
            state.chainRope -= transfer;
            state.ropeOut += transfer;
            if (need > state.ropeOut) state.ropeOut += take(player, need - state.ropeOut);
            if (!state.anchors.contains(backup)) state.anchors.add(backup.immutable());
            state.active = backup.immutable();
            state.lockFrom = state.heldFrom = null;
            state.caught = false;
            state.passAt = null;
            state.warnedAnchor = null;
            state.shockResolved = false;
            state.lastSafe = player.position();
            send(player, state);
            player.sendOverlayMessage(Component.translatable("message.agartha.clip.anchor_backup"));
        }
        // Do not forgive the fall or leave the client hanging from a destroyed eye.
        player.setDeltaMovement(player.getDeltaMovement().x, Math.min(-0.25, player.getDeltaMovement().y), player.getDeltaMovement().z);
        player.hurtMarked = true;
    }

    // ---- Server checks ----

    /** One server tick for a clipped player: anchors, leading rope out and in, a caught fall. */
    /** Resolve a caught impact once, using the server's measured fall as well as vanilla's. */
    private static void catchHarness(ServerPlayer player, State state) {
        double distance = player.fallDistance;
        if (!Double.isNaN(state.fallStartY)) distance = Math.max(distance, state.fallStartY - player.getY());
        player.resetFallDistance();
        float damage = catchDamage(distance);
        if (damage > 0) player.hurtServer(player.level(), player.damageSources().fall(), damage);
    }

    public static void check(ServerPlayer player) {
        State state = SERVER.get(player);
        if (state == null || state.anchors.isEmpty()) return;
        Level level = player.level();
        if (!player.isAlive() || state.dimension != level.dimension() || !wearsClip(player)) {
            unclip(player, null);
            return;
        }
        Vec3 heldFromBefore = state.heldFrom;
        double floorBefore = state.floorY, fallStartBefore = state.fallStartY;
        boolean shockBefore = state.shockResolved;
        int before = state.anchors.size();
        state.anchors.removeIf(anchor -> level.isLoaded(anchor) && (!anchorHolds(level, anchor)
                || anchor.equals(state.fixedOrigin) && !fixedAnchorHolds(level, anchor)));
        if (state.anchors.isEmpty()) {
            // The rope comes away with the last anchor: back into the inventory.
            give(player, state.ropeOut + state.chainRope);
            state.clear();
            player.sendOverlayMessage(Component.translatable("message.agartha.clip.lost"));
            send(player, state);
            return;
        }
        double y = player.getY();
        double dy = Double.isNaN(state.lastY) ? 0 : y - state.lastY;
        state.lastY = y;
        // The fall, as the client keeps it: locked once falling off the ground, rope and walls, and
        // free again on them or going up (climbing, or hauling up the rope).
        Vec3 harness = harness(player);
        boolean supported = supported(player);
        BlockPos active = updateActive(level, state, harness, state.heldFrom != null && !supported && dy <= 0.05);
        if (supported || dy > 0.05 && state.heldFrom == null) {
            state.heldFrom = null;
            state.caught = false;
            state.fallStartY = Double.NaN;
            state.shockResolved = false;
            state.warnedAnchor = null;
        } else if (state.heldFrom == null && (dy < -0.05
                || dy <= 0 && harness.y < active.getY() + .5
                && Math.abs(harness.distanceTo(attachPoint(level, active, harness)) - state.ropeOut - SLACK) < 1e-5)) {
            // At full extension the client can arrest even the first gravity step.
            // A short or stationary catch still needs server-side harness support.
            state.heldFrom = attachPoint(level, active, harness);
            Vec3 fallStart = harness.subtract(0, dy, 0);
            if (Double.isNaN(state.fallStartY)) state.fallStartY = y - dy;
            state.floorY = y - dy - Math.max(SLACK, FALL_FACTOR * fallStart.distanceTo(state.heldFrom));
        }
        Vec3 from = state.heldFrom != null ? state.heldFrom : attachPoint(level, active, harness);
        if (harness.distanceTo(from) > reach(player, state) + TORN_FREE) {
            level.playSound(null, player.blockPosition(), AgarthaSounds.cue("climb.rope_snap"), SoundSource.PLAYERS, 0.8F, 1F);
            unclip(player, "message.agartha.clip.ran_out");
            return;
        }
        // Correct a client that exceeds the server's paid-out rope. A previous valid position is
        // safer than snapping radially through an intervening wall.
        double allowed = state.heldFrom == null ? reach(player, state) : state.ropeOut + SLACK;
        double distance = harness.distanceTo(from);
        boolean over = distance > allowed + 0.65 || state.heldFrom != null && y < state.floorY - 0.65;
        if (state.heldFrom != null && !supported && dy <= 0.05) {
            double fall = Math.max(player.fallDistance, Double.isNaN(state.fallStartY) ? 0 : state.fallStartY - y);
            boolean taut = distance >= allowed - 0.25 || y <= state.floorY + 0.25;
            if (checkShock(player, state, active, fall, taut || over, over || dy > -0.02)) return;
        }
        if (over && state.lastSafe != null && state.lastSafe.distanceTo(player.position()) < TORN_FREE
                && level.noCollision(player, player.getBoundingBox().move(state.lastSafe.subtract(player.position())))) {
            Vec3 safe = state.lastSafe;
            if (state.heldFrom == null) player.resetFallDistance();
            else catchHarness(player, state);
            player.snapTo(safe.x, safe.y, safe.z, player.getYRot(), player.getXRot());
            player.teleportTo(safe.x, safe.y, safe.z);
            player.setDeltaMovement(Vec3.ZERO);
            state.fallStartY = Double.NaN;
            state.lastY = safe.y;
            save(player, state);
            return;
        }
        if (over) {
            // No safe correction point (e.g. anchor removed, obstruction or an external teleport).
            // Do not preserve a fictional tether.
            unclip(player, "message.agartha.clip.ran_out");
            return;
        }
        state.lastSafe = player.position();
        // Stopped at the end of the locked rope or the fall's floor: the rope holds them now.
        if (state.heldFrom != null && dy > -0.02 && (distance >= allowed - 0.6 || y <= state.floorY + 0.6)) state.caught = true;
        if (lead(player, state, dy < -0.05) || state.anchors.size() != before || !active.equals(state.sentActive)) send(player, state);
        // The client stops a caught fall; here the fall distance it built up is forgiven once it stops.
        if (!player.onGround() && state.heldFrom != null && dy > -0.02 && player.fallDistance > 0
                && (distance >= allowed - 0.6 || y <= state.floorY + 0.6)) {
            double fallDistance = player.fallDistance;
            if (fallDistance > 2.5) {
                level.playSound(null, player.blockPosition(), AgarthaSounds.cue("climb.rope_tie"), SoundSource.PLAYERS, 1.0F, 1F);
                player.sendOverlayMessage(Component.translatable("message.agartha.clip.caught"));
            }
            // The harness bites: a little damage for a long fall, never a fall's worth.
            catchHarness(player, state);
            state.fallStartY = Double.NaN;
        }
        if (state.heldFrom != heldFromBefore || Double.compare(state.floorY, floorBefore) != 0
                || Double.compare(state.fallStartY, fallStartBefore) != 0 || state.shockResolved != shockBefore)
            save(player, state);
    }
}
