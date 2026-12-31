package dev.agartha.climbing;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.quest.QuestEvents;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaItems;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Climbing gear for the Maws and the cold country.
 *
 * <ul>
 *   <li><b>Expedition Rope</b> hangs from an underside, an Iron Piton or more rope and is climbed like a
 *       ladder. Placing or using a coil pays it out downward, up to {@link #MAX_PAY_OUT} lengths a go and
 *       {@link #MAX_PITCH} for a piton on ordinary stone; a piton set under the end starts the next pitch.</li>
 *   <li><b>Bare hands</b> grip rough rock without clipping in. Alternate attack and use to pull up;
 *       sneak slides down. Space does not automatically climb a wall.</li>
 *   <li><b>Paired Ice Axes</b> can be worn in Curios' Climbing Tools slot, leaving both hands free.
 *       Facing ice presents a pick in each hand; on rock the hands stay bare. Holding a piton or rope
 *       pauses vertical movement while leaving that item usable.</li>
 *   <li><b>Ice Axe</b>, one in each hand: facing ice ({@code #agartha:ice_axe_grip}) off the ground, the
 *       climber hangs. Attack swings the main-hand axe and use the off-hand one, each pulling the
 *       climber up about a block; the hands must alternate. Sneak slides down on the picks.</li>
 * </ul>
 * The same keys mean the same on rope and ice: no input holds still, sneak goes down, up is jump on
 * rope and the swings on ice; clipped in and still, the climber rests (the harness takes the weight).
 * <ul>
 * </ul>
 * Holding on to rope or an ice wall costs stamina, which only the ground restores; spent, the player
 * lets go. The server keeps it and sends it to its player ({@code ClimbingStaminaPayload}), whose
 * client predicts with it and draws the bar.
 * Grip catches resolve accumulated fall impact before clearing fall distance. Climbing is decided
 * on both sides from synced state (blocks and held items), so the client predicts it without packets;
 * see {@code LivingEntityClimbingMixin}. Wear and quest events are counted on the server.
 */
public final class Climbing {
    public static final int MAX_PAY_OUT = 64;
    /** Default lengths one piton can hold. Past that, set another piton in the
     *  gap under the rope's end and pay out from it: the next pitch. */
    public static final int MAX_PITCH = 8;
    public static final TagKey<Block> ICE_AXE_GRIP =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "ice_axe_grip"));
    public static final TagKey<Block> HAND_GRIP =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "hand_grip"));
    /** A single unbroken descent on rope this long fires {@link QuestEvents#ROPE_DESCENT}. */
    public static final int LONG_DESCENT = 32;
    private static final Map<Player, Tally> TALLIES = new WeakHashMap<>();
    private static final String STAMINA_KEY = "agartha:climbing_stamina";
    private static final String REST_COUNT_KEY = "agartha:climbing_rest_count";
    private static final String REST_ACTIVE_KEY = "agartha:climbing_rest_active";
    private static final String EXHAUSTED_KEY = "agartha:climbing_exhausted";
    private static final String CLIMBING_DISABLED_KEY = "agartha:climbing_disabled";
    public static volatile boolean clientEnabled = true;
    private static final Map<Player, Integer> GRACE = java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static Tally tally(ServerPlayer player) {
        return TALLIES.computeIfAbsent(player, p -> {
            Tally t = new Tally();
            t.stamina = Math.clamp(player.getPersistentData().contains(STAMINA_KEY)
                    ? player.getPersistentData().getFloat(STAMINA_KEY) : MAX_STAMINA, 0F, MAX_STAMINA);
            t.exhausted = (player.getPersistentData().contains(EXHAUSTED_KEY)
                    && player.getPersistentData().getBoolean(EXHAUSTED_KEY)) || t.stamina == 0;
            t.restCount = Math.clamp(player.getPersistentData().contains(REST_COUNT_KEY)
                    ? player.getPersistentData().getInt(REST_COUNT_KEY) : 0, 0, 3);
            t.restActive = player.getPersistentData().contains(REST_ACTIVE_KEY)
                    && player.getPersistentData().getBoolean(REST_ACTIVE_KEY) && t.restCount > 0;
            return t;
        });
    }

    private static final class Tally {
        double lastY = Double.NaN, descent;
        double fallStartY = Double.NaN;
        Vec3 lastPosition;
        final Swings swings = new Swings();
        boolean descentReported;
        int scrapeCooldown;
        float stamina = MAX_STAMINA;
        boolean exhausted;
        int restCount;
        boolean restActive;
        int nonRestTicks;
        /** What the client was last told: whole stamina points and the exhausted flag (-1: nothing yet,
         *  so a new or respawned player's client hears its stamina on the first tick). */
        int sentStamina = -1;
        boolean sentExhausted;
        /** What the player's saved data last held, so it is rewritten only when something changes. */
        int savedStamina = -1, savedRestCount = -1;
        boolean savedRestActive, savedExhausted;
    }

    // ---- Climbing stamina (ice axe and rope) ----
    /** Full stamina: about 21 ice-axe swings or many rope pitches. */
    public static final float MAX_STAMINA = 130F;
    /** On an ice wall: per swing (a block up), and per tick hanging or sliding (sneak). */
    public static final float SWING_COST = 6F;
    public static final float HANG_COST = 0.35F, SLIDE_COST = 0.6F;
    /** Per tick sliding down rough rock by hand (strokes up cost {@link #SWING_COST}). */
    public static final float HAND_SLIDE_COST = 0.4F;
    private static final double HAND_SLIDE_SPEED = 0.10;
    /** Hanging from a single axe (the other hand free for a piton or rope) costs this many times more. */
    public static final float ONE_AXE_FACTOR = 3F;
    /** Per tick on rope: climbing up, hanging still, sliding down. */
    private static final float ROPE_CLIMB_COST = 0.25F, ROPE_HANG_COST = 0.1F, ROPE_SLIDE_COST = 0.05F;
    /** Per tick resting still in the harness, up to the current rest ceiling. */
    public static final float ROPE_REST = 0.35F;
    /** Recovery ceiling while suspended in the clipped harness. */
    public static final float HARNESS_REST_CAP = 40F;
    /** Per tick hanging from a traverse, moving or not: about 12 seconds from full. */
    private static final float TRAVERSE_COST = 0.55F;
    /** Per tick back on the ground; nowhere else restores stamina. */
    private static final float GROUND_REST = 2.0F;
    /** Once spent, the axe will not grip again until stamina is back to this. */
    public static final float RECOVERED = 25F;
    /** The local player's stamina, as the server last reported it (client side only). */
    public static volatile float clientStamina = MAX_STAMINA;
    public static volatile boolean clientExhausted;

    private Climbing() {}

    public static void register() {
        // During PlayerTickEvent.Post, doTick() has applied a speculative gravity
        // step. The connection restores the accepted player position afterwards.
        // Check the tether and charge stamina only against that restored position.
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, event -> {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (!enabled(player)) {
                    // Climbing off: no clip is kept (its rope comes back, or drops if they died).
                    RopeClip.releaseDisabled(player);
                    continue;
                }
                RopeClip.check(player);
                if (!player.isSpectator()) tick(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(Climbing::onPlayerTickPre);
        RopeClip.register();
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent.class, event -> {
            if (event.getLevel() instanceof ServerLevel level
                    && (event.getState().is(ropeBlock()) || event.getState().is(AgarthaBlocks.IRON_PITON.get()))
                    && (RopeClip.occupied(level, event.getPos(), event.getPlayer())
                        || lineInUse(level, event.getPos(), event.getState(), event.getPlayer()))) {
                event.setCanceled(true);
                if (event.getPlayer() instanceof ServerPlayer player)
                    player.sendSystemMessage(Component.translatable("message.agartha.climbing.occupied"));
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            // Logging out runs before the player is saved: keep the exact stamina, not the last whole point.
            Tally tally = TALLIES.remove(e.getEntity());
            if (tally != null && e.getEntity() instanceof ServerPlayer player) save(player, tally, true);
            GRACE.remove(e.getEntity());
        });
        // A respawned (or End-returned) player is a new ServerPlayer: tell its client the setting again.
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) sync(player);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            TALLIES.remove(e.getEntity()); GRACE.remove(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) sync(player);
        });
    }

    /** Whether climbing behavior is enabled for this player. A client only knows its own player's setting. */
    public static boolean enabled(Player player) {
        if (player.level().isClientSide()) return clientEnabled || !player.isLocalPlayer();
        var data = player.getPersistentData();
        // Older saves kept the flag outside PlayerPersisted, which NeoForge drops on respawn: move it.
        if (data.contains(CLIMBING_DISABLED_KEY)) {
            boolean legacy = data.getBoolean(CLIMBING_DISABLED_KEY);
            data.remove(CLIMBING_DISABLED_KEY);
            if (legacy) persisted(player).putBoolean(CLIMBING_DISABLED_KEY, true);
        }
        return !data.getCompound(Player.PERSISTED_NBT_TAG).getBoolean(CLIMBING_DISABLED_KEY);
    }

    /** The part of the player's saved data that survives death and returning from the End. */
    private static net.minecraft.nbt.CompoundTag persisted(Player player) {
        var data = player.getPersistentData();
        if (data.get(Player.PERSISTED_NBT_TAG) instanceof net.minecraft.nbt.CompoundTag kept) return kept;
        var kept = new net.minecraft.nbt.CompoundTag();
        data.put(Player.PERSISTED_NBT_TAG, kept);
        return kept;
    }

    /** Toggle the saved player setting and sync it to the client. Turning climbing off unclips. */
    public static boolean toggle(ServerPlayer player) {
        boolean enabled = !enabled(player);
        if (enabled) persisted(player).remove(CLIMBING_DISABLED_KEY);
        else {
            persisted(player).putBoolean(CLIMBING_DISABLED_KEY, true);
            RopeClip.releaseDisabled(player);
        }
        sync(player);
        return enabled;
    }

    public static void sync(ServerPlayer player) {
        // A connection without Agartha's channels (a validation fake player) can't take the payload.
        if (!player.connection.hasChannel(dev.agartha.network.ClimbingEnabledPayload.TYPE)) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                player, new dev.agartha.network.ClimbingEnabledPayload(enabled(player)));
    }

    // ---- Ice axes: two in hand, a block a swing ----

    /** Upward speed of one pull: with gravity and drag it lifts the climber about one block. */
    public static final double PULL_VELOCITY = 0.4;
    /** Fastest sliding while gripping with sneak held (blocks a tick). */
    private static final double GRIP_SLIDE = 0.12;
    /** Ticks between swings: the client waits this long, the server a little less (packets arrive unevenly). */
    public static final int SWING_COOLDOWN = 8, SERVER_SWING_COOLDOWN = 5;
    /** How far past the body the facing ice may be and still be struck (blocks). */
    private static final double REACH = 0.45, SERVER_REACH = 0.50;
    /** The local player's swings (client side only). */
    public static final Swings CLIENT_SWINGS = new Swings();

    /** Which axe swung last (0 none, 1 main hand, 2 off hand) and when. */
    public static final class Swings {
        int lastHand;
        long lastTick = -1000;

        /** The hand that swung last: 0 none (on the ground), 1 main, 2 off. */
        public void resetHand() { lastHand = 0; }
        public void reconcile(int hand, int cooldown, long now) {
            lastHand = hand;
            lastTick = now - (SWING_COOLDOWN - cooldown);
        }
        public void reset() { lastHand = 0; lastTick = -1000; }

        public int lastHand() {
            return lastHand;
        }

        public long lastTick() {
            return lastTick;
        }
    }

    private static boolean axeItem(ItemStack stack) {
        return stack.is(AgarthaItems.ICE_AXE.get()) || stack.is(AgarthaItems.PAIRED_ICE_AXES.get());
    }

    private static InteractionHand pairedAxeHand(Player player) {
        if (player.getMainHandItem().is(AgarthaItems.PAIRED_ICE_AXES.get())) return InteractionHand.MAIN_HAND;
        if (player.getOffhandItem().is(AgarthaItems.PAIRED_ICE_AXES.get())) return InteractionHand.OFF_HAND;
        return null;
    }

    /** Worn tools are functional equipment, rather than a second inventory or cosmetic slot. */
    public static ItemStack wornAxes(Player player) {
        if (!net.neoforged.fml.ModList.get().isLoaded("curios")) return ItemStack.EMPTY;
        return dev.agartha.compat.CuriosCompat.stack(player, AgarthaItems.PAIRED_ICE_AXES.get());
    }

    /** The worn picks occupy the hands only while both real hands are free on ice. */
    public static boolean wornPicksVisible(Player player) {
        return enabled(player) && handHold(player) && !wornAxes(player).isEmpty() && free(player) && !onRope(player)
                && facesIce(player, player.level().isClientSide() ? REACH : SERVER_REACH);
    }

    private static ItemStack shownPick;

    /** What a hand is drawn holding: Paired Ice Axes are one ice axe in each hand (an empty other hand
     *  takes the second), and worn axes put a pick in each empty hand while they are in use on ice. */
    public static ItemStack displayedHandItem(Player player, ItemStack stack) {
        boolean pick = stack.is(AgarthaItems.PAIRED_ICE_AXES.get())
                || stack.isEmpty() && (pairedAxeHand(player) != null || wornPicksVisible(player));
        if (!pick) return stack;
        if (shownPick == null) shownPick = new ItemStack(AgarthaItems.ICE_AXE.get());
        return shownPick;
    }

    public static boolean virtualIceAxes(Player player) {
        return handsFree(player) && wornPicksVisible(player);
    }

    /** Holding climbing gear reserves a hand: freeze vertical movement until it is stowed. */
    public static boolean holdsClimbingGear(Player player) {
        return climbingGear(player.getMainHandItem()) || climbingGear(player.getOffhandItem());
    }

    public static boolean gearHang(Player player) {
        return holdsClimbingGear(player) && !player.onGround() && free(player) && hasStamina(player)
                // In the harness only once the rope has actually caught the fall: a fall that has just
                // begun is not stopped in mid-air by holding gear.
                && (gripsWall(player) || onRope(player) || RopeClip.caught(player) || Traverse.holding(player));
    }

    public static boolean iceToolsActive(Player player) {
        return enabled(player) && twoAxes(player) && free(player) && !onRope(player)
                && facesIce(player, player.level().isClientSide() ? REACH : SERVER_REACH);
    }

    public static boolean twoAxes(Player player) {
        if (holdsClimbingGear(player)) return false;
        return handsFree(player) && !wornAxes(player).isEmpty() || pairedAxeHand(player) != null
                || player.getMainHandItem().is(AgarthaItems.ICE_AXE.get())
                && player.getOffhandItem().is(AgarthaItems.ICE_AXE.get());
    }

    private static boolean anyAxe(Player player) {
        return axeItem(player.getMainHandItem()) || axeItem(player.getOffhandItem())
                || handHold(player) && !wornAxes(player).isEmpty();
    }

    /** The hand whose item supplies durability for a virtual left/right axe swing. */
    public static InteractionHand axeItemHand(Player player, InteractionHand swingHand) {
        InteractionHand paired = pairedAxeHand(player);
        if (paired != null) return paired;
        return swingHand;
    }

    public static ItemStack axeStackForHand(Player player, InteractionHand swingHand) {
        if (virtualIceAxes(player)) return new ItemStack(AgarthaItems.ICE_AXE.get());
        return player.getItemInHand(axeItemHand(player, swingHand));
    }

    private static boolean free(Player player) {
        return !player.getAbilities().flying && !player.isPassenger() && !player.isSpectator();
    }

    /** Empty-hand rock strokes or tool-assisted ice strokes. Crouch on the ground to mine normally. */
    public static boolean axeClimbInput(Player player) {
        if (!enabled(player) || !free(player) || player.onGround() && player.isShiftKeyDown()) return false;
        double reach = player.level().isClientSide() ? REACH : SERVER_REACH;
        return twoAxes(player) && facesIce(player, reach)
                || handsFree(player) && contact(player, reach, true, HAND_GRIP) != null;
    }

    /** One wall-climbing stroke in {@code hand}: valid rock/ice grip, stamina, the other hand
     *  swung last unless starting from the ground, and the pause since the last stroke. The climber is
     *  pulled up about a block. Returns whether it struck. */
    public static boolean trySwing(Player player, InteractionHand hand, Swings swings, long now) {
        if (!enabled(player)) return false;
        int code = hand == InteractionHand.MAIN_HAND ? 1 : 2;
        int cooldown = player.level().isClientSide() ? SWING_COOLDOWN : SERVER_SWING_COOLDOWN;
        if (now < swings.lastTick) swings.reset();
        float strength = player.level().isClientSide() ? clientStamina : stamina(player);
        if (!axeClimbInput(player) || !hasStamina(player)
                || !player.getAbilities().instabuild && strength < SWING_COST
                || now - swings.lastTick < cooldown) return false;
        if (!player.onGround() && swings.lastHand == code) return false;
        swings.lastHand = code;
        swings.lastTick = now;
        net.minecraft.world.phys.Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x, PULL_VELOCITY, v.z);
        acquireSupport(player, FallImpactPolicy.NORMAL);
        return true;
    }

    /** The server's side of a swing the client made: stamina, wear, the strike's sound and chips. */
    public static void serverSwing(ServerPlayer player, InteractionHand hand) {
        serverSwing(player, hand, 0);
    }

    public static void serverSwing(ServerPlayer player, InteractionHand hand, int sequence) {
        Tally tally = tally(player);
        if (!trySwing(player, hand, tally.swings, player.level().getGameTime())) {
            sendSwing(player, tally, sequence, false);
            return;
        }
        player.swing(hand);
        if (!player.getAbilities().instabuild) {
            tally.stamina -= SWING_COST;
            player.causeFoodExhaustion(0.05F);
            if (tally.stamina <= 0) exhaust(player, tally);
            if (facesIce(player, SERVER_REACH)) {
                if (handsFree(player) && !wornAxes(player).isEmpty()) {
                    dev.agartha.compat.CuriosCompat.hurt(player, AgarthaItems.PAIRED_ICE_AXES.get(), 1);
                } else {
                    InteractionHand axeHand = axeItemHand(player, hand);
                    player.getItemInHand(axeHand).hurtAndBreak(1, player, LivingEntity.getSlotForHand(axeHand));
                }
            }
        }
        BlockPos ice = struck(player);
        boolean rock = ice == null;
        if (rock) ice = contact(player, SERVER_REACH, true, HAND_GRIP);
        ServerLevel level = (ServerLevel) player.level();
        level.playSound(null, player.blockPosition(), rock ? AgarthaSounds.cue("climb.pick_rock") : AgarthaSounds.cue("climb.pick_ice"), SoundSource.PLAYERS, 0.9F,
                hand == InteractionHand.MAIN_HAND ? 0.9F : 1.05F);
        if (ice != null) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                    net.minecraft.core.particles.ParticleTypes.BLOCK, level.getBlockState(ice)),
                    player.getX(), player.getEyeY(), player.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
        }
        sync(player, tally);
        sendSwing(player, tally, sequence, true);
    }

    private static void sendSwing(ServerPlayer player, Tally tally, int sequence, boolean accepted) {
        long elapsed = player.level().getGameTime() - tally.swings.lastTick;
        int remaining = (int) Math.clamp(SWING_COOLDOWN - elapsed, 0, SWING_COOLDOWN);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new dev.agartha.network.IceAxeStatePayload(sequence, tally.swings.lastHand, remaining, accepted));
    }

    /** Holding the jump key (the server's last input from the client; the local player's own). */
    public static boolean holdsJump(Player player) {
        if (player instanceof ServerPlayer server) return server.getDeltaMovement().y > 0.05;
        return player.level().isClientSide() && player.isLocalPlayer() && RopeClip.clientJump.getAsBoolean();
    }

    /** Hanging: while gripping, a fall is stopped; sneak slides down slowly on the picks. Runs for the local player on the client, which moves it, and on the server,
     *  which keeps its fall distance. */
    private static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (!enabled(player) || player.level().isClientSide() && !player.isLocalPlayer()) return;
        Traverse.hold(player);
        if (gearHang(player)) {
            if (gripsWall(player) || onRope(player) || Traverse.holding(player)) { acquireSupport(player, FallImpactPolicy.NORMAL); }
            Vec3 held = player.getDeltaMovement();
            player.setDeltaMovement(held.x, 0, held.z);
            return;
        }
        boolean contact = anyAxe(player) && free(player) && !player.onGround() && hasStamina(player)
                && liveContact(player);
        if (contact) GRACE.put(player, 3);
        else GRACE.computeIfPresent(player, (p, ticks) -> Math.max(0, ticks - 1));
        if (gripsRoughWall(player) && !onRope(player)) {
            acquireSupport(player, FallImpactPolicy.NORMAL);
            Vec3 v = player.getDeltaMovement();
            if (v.y > 0 && tryMantle(player, HAND_GRIP)) return;
            double floor = player.isShiftKeyDown() ? -HAND_SLIDE_SPEED : 0;
            if (v.y < floor) player.setDeltaMovement(v.x, floor, v.z);
            return;
        }
        // (Holding gear on a wall was handled above by gearHang.)
        if (!gripsIceWall(player)) return;
        acquireSupport(player, FallImpactPolicy.NORMAL);
        if (player.getDeltaMovement().y > 0 && tryMantle(player, ICE_AXE_GRIP)) return;
        Vec3 v = player.getDeltaMovement();
        // As on rope: no input holds still, sneak slides down (on the picks).
        double floor = player.isShiftKeyDown() ? -GRIP_SLIDE : 0.0;
        if (v.y < floor) player.setDeltaMovement(v.x, floor, v.z);
    }

    public enum FallImpactPolicy { NORMAL, HARNESS }

    /** Acquiring support resolves an accumulated fall once, then consumes it on both sides. */
    public static void acquireSupport(Player player, FallImpactPolicy policy) {
        double distance = player.fallDistance;
        if (player instanceof ServerPlayer server) {
            Tally tally = tally(server);
            if (!Double.isNaN(tally.fallStartY))
                distance = Math.max(distance, Math.max(0, tally.fallStartY - player.getY()));
            tally.fallStartY = Double.NaN;
        }
        player.resetFallDistance();
        if (!(player instanceof ServerPlayer server) || distance <= 0) return;
        // A normal catch hurts only past the safe fall distance, so the per-tick catches of a slide or
        // a hang do not fire a fall event every tick.
        if (policy == FallImpactPolicy.NORMAL
                && distance <= server.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SAFE_FALL_DISTANCE)) return;
        if (policy == FallImpactPolicy.HARNESS) {
            float damage = RopeClip.catchDamage(distance);
            if (damage > 0) server.hurt(server.damageSources().fall(), damage);
        } else {
            server.causeFallDamage((float) distance, 1F, server.damageSources().fall());
        }
    }

    /** Compatibility entry point for callers that catch a fall on a hand grip or fixed rope. */
    public static void catchFall(Player player) {
        acquireSupport(player, FallImpactPolicy.NORMAL);
    }

    /** Bare hands on rock: both hands empty climbs; one hand empty and the other holding a piton or
     *  rope only holds on (more tiring), so a piton can be set, clipped and roped mid-wall. */
    static boolean handHold(Player player) {
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        return main.isEmpty() && (off.isEmpty() || climbingGear(off)) || off.isEmpty() && climbingGear(main);
    }

    public static boolean holdsBrake(Player player) {
        return player.getMainHandItem().is(dev.agartha.registry.AgarthaItems.ROPE_BRAKE.get())
                || player.getOffhandItem().is(dev.agartha.registry.AgarthaItems.ROPE_BRAKE.get());
    }

    public static boolean handsFree(Player player) {
        return player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
    }

    private static boolean climbingGear(ItemStack stack) {
        return stack.is(ropeItem()) || stack.is(AgarthaBlocks.IRON_PITON.get().asItem());
    }

    public static Block ropeBlock() {
        return AgarthaBlocks.EXPEDITION_ROPE.get();
    }

    public static Item ropeItem() {
        return AgarthaBlocks.EXPEDITION_ROPE.get().asItem();
    }

    // ---- Rope ----

    /** Whether rope can hang below {@code above}: more rope, a piton, or a sturdy underside. */
    public static boolean canHoldRope(LevelReader level, BlockPos above) {
        BlockState state = level.getBlockState(above);
        return verticalRope(state) || state.is(AgarthaBlocks.IRON_PITON.get()) && !state.getValue(IronPitonBlock.FLOOR)
                || state.isFaceSturdy(level, above, Direction.DOWN);
    }

    record Pitch(int capacity, int remaining) {}

    /** A placement and a coil extension both obey the same support material limit. */
    static Pitch pitchAt(LevelReader level, BlockPos start) {
        int lengths = 0;
        BlockPos top = start;
        while (verticalRope(level.getBlockState(top.above()))) { top = top.above(); lengths++; }
        Direction floor = IronPitonBlock.floorFacing(level, top);
        BlockPos anchor = floor == null ? top.above() : top.above().relative(floor.getOpposite());
        int capacity = IronPitonBlock.ropeCapacity(level, anchor);
        return new Pitch(capacity, Math.max(0, capacity - lengths));
    }

    /** Pays rope out downward from {@code start} (the first empty length) while there is air, rope
     *  in {@code stack} and lengths left of {@code max}. Returns whether any was paid out. */
    public static boolean payOut(Level level, BlockPos start, Player player, ItemStack stack, int max) {
        if (!canHoldRope(level, start.above()) && IronPitonBlock.floorFacing(level, start) == null) return false;
        Pitch pitch = pitchAt(level, start);
        int capacity = pitch.capacity();
        if (pitch.remaining() <= 0) {
            if (Traverse.isTraverse(level.getBlockState(start))) return Traverse.autoJunction(level, start, player);
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable("message.agartha.rope.pitch_full", capacity));
            return false;
        }
        max = Math.min(max, pitch.remaining());
        boolean free = player.getAbilities().instabuild;
        // Down a Maw the rope ends at the top of the fog: below it the crossing takes over.
        boolean maw = dev.agartha.world.PolarMawFeature.mawViewRadius(level.getBlockState(start.atY(level.getMinBuildHeight()))) != 0;
        int fogTop = level.getMinBuildHeight() + dev.agartha.world.PolarMawFeature.MAW_FOG_HEIGHT_OFFSET;
        int placed = 0;
        BlockPos pos = start;
        while (placed < max && (free || !stack.isEmpty()) && level.isInWorldBounds(pos)
                && !(maw && pos.getY() < fogTop) && ropeOpen(level.getBlockState(pos))) {
            if (!level.isClientSide()) {
                level.setBlock(pos, ((ExpeditionRopeBlock) ropeBlock()).stateAt(level, pos), Block.UPDATE_ALL);
                if (!free) stack.shrink(1);
            }
            placed++;
            pos = pos.below();
        }
        boolean joined = Traverse.autoJunction(level, pos, player);
        if (placed == 0) {
            // Nothing new paid out, but a junction set where the rope already ends is still work done.
            if (!joined && player instanceof ServerPlayer sp)
                sp.sendSystemMessage(Component.translatable("message.agartha.rope.blocked"));
            return joined;
        }
        if (level instanceof ServerLevel server) {
            server.playSound(null, start, AgarthaSounds.cue("climb.rope_tie"), SoundSource.BLOCKS, 1.0F, 1F);
            if (placed > 4) server.playSound(null, start, AgarthaSounds.cue("climb.rope_drop"), SoundSource.BLOCKS, 0.9F, 1F);
            String key = joined ? "message.agartha.rope.junction_paid"
                    : maw && pos.getY() < fogTop ? "message.agartha.rope.fog"
                    : !ropeOpen(level.getBlockState(pos)) ? "message.agartha.rope.reached"
                    : placed >= pitch.remaining() ? "message.agartha.rope.pitch_end" : "message.agartha.rope.paid_out";
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable(key, placed, capacity));
        }
        return true;
    }

    /** Where a length of rope can hang: air, or something rope simply replaces (a snow layer, grass,
     *  vines), but not water or lava, which it would destroy. */
    public static boolean ropeOpen(BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /** Someone not clipped in is on the rope or traverse that breaking {@code pos} would take away:
     *  on the rope hanging from it, or hanging from a traverse it holds. */
    public static boolean lineInUse(Level level, BlockPos pos, BlockState state, Player actor) {
        return lineInUse(level, pos, state, actor, level.players());
    }

    /** As above, among {@code players} (validation passes fake players, which are not in the level). */
    public static boolean lineInUse(Level level, BlockPos pos, BlockState state, Player actor, Iterable<? extends Player> players) {
        java.util.Set<BlockPos> horizontal = new java.util.HashSet<>();
        BlockPos columnTop = pos;
        if (Traverse.isTraverse(state)) {
            horizontal.addAll(Traverse.line(level, pos));
        } else if (state.getBlock() instanceof IronPitonBlock) {
            if (state.getValue(IronPitonBlock.FLOOR)) columnTop = IronPitonBlock.ropeTop(state, pos);
            if (IronPitonBlock.wallMounted(state)) {
                Direction along = state.getValue(IronPitonBlock.FACING).getClockWise();
                for (Direction way : new Direction[] {along, along.getOpposite()}) {
                    if (Traverse.isTraverse(level.getBlockState(pos.relative(way))))
                        horizontal.addAll(Traverse.line(level, pos.relative(way)));
                }
                if (!horizontal.isEmpty()) horizontal.add(pos);
            }
        }
        for (Player other : players) {
            if (other == actor || other.isSpectator() || !other.isAlive() || other.getAbilities().flying) continue;
            if (!Traverse.isTraverse(state) && onRope(other) && hangsBelow(level, other.blockPosition(), columnTop, pos)) return true;
            if (!horizontal.isEmpty() && Traverse.holding(other)) {
                BlockPos head = BlockPos.containing(other.getX(), other.getEyeY(), other.getZ());
                if (horizontal.contains(head) || horizontal.contains(head.above())) return true;
            }
        }
        return false;
    }

    /** {@code at} is on an unbroken run of rope from {@code top} down (the block being broken counts). */
    private static boolean hangsBelow(Level level, BlockPos at, BlockPos top, BlockPos broken) {
        if (at.getX() != top.getX() || at.getZ() != top.getZ() || at.getY() > top.getY()) return false;
        for (BlockPos p = at; p.getY() <= top.getY(); p = p.above()) {
            if (!p.equals(broken) && !isRope(level.getBlockState(p))) return false;
        }
        return true;
    }

    /** A player broke the rope's anchor or a length: the rope from {@code top} down comes up with it. */
    public static void reelIn(Level level, BlockPos top, Player player) {
        if (level.isClientSide() || !verticalRope(level.getBlockState(top))) return;
        BlockPos end = top;
        while (verticalRope(level.getBlockState(end.below()))) end = end.below();
        int count = 0;
        // Bottom first, so no length is left hanging from nothing for a tick.
        for (BlockPos pos = end; pos.getY() <= top.getY(); pos = pos.above()) {
            // The top one tells its anchor (a piton drops its knot); the rest go quietly.
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    pos.getY() == top.getY() ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            count++;
        }
        if (!player.getAbilities().instabuild) {
            int left = count;
            while (left > 0) {
                ItemStack coil = new ItemStack(ropeItem(), Math.min(left, 64));
                left -= coil.getCount();
                player.getInventory().placeItemBackInInventory(coil);
            }
        }
        level.playSound(null, top, AgarthaSounds.cue("climb.rope_drop"), SoundSource.BLOCKS, 0.8F, 1F);
    }

    // ---- Who is climbing what (both sides) ----

    private static boolean holds(LivingEntity entity, Item item) {
        return entity.getMainHandItem().is(item) || entity.getOffhandItem().is(item);
    }

    public static boolean onRope(LivingEntity entity) {
        return entity instanceof Player player && enabled(player) && isRope(entity.getInBlockState());
    }

    /** Rope, or a piton with rope through it (climbed past like rope). */
    public static boolean verticalRope(BlockState state) {
        return state.is(ropeBlock()) && !state.getValue(ExpeditionRopeBlock.TRAVERSE);
    }

    public static boolean isRope(BlockState state) {
        return verticalRope(state)
                || state.getBlock() instanceof IronPitonBlock && !state.getValue(IronPitonBlock.FLOOR)
                && (state.getValue(IronPitonBlock.STRAND) == IronPitonBlock.Strand.VERTICAL
                    || state.getValue(IronPitonBlock.ROPED) || IronPitonBlock.wallMounted(state) && state.getValue(IronPitonBlock.THROUGH));
    }



    /** Either a supported bare-hand grip or an ice-axe grip. */
    public static boolean gripsWall(LivingEntity entity) {
        return entity instanceof Player player && enabled(player)
                && (gripsIceWall(entity) || gripsRoughWall(player));
    }

    public static boolean gripsRoughWall(Player player) {
        if (!enabled(player) || player.onGround() || !free(player) || !hasStamina(player)
                || !handHold(player)) return false;
        return contact(player, player.level().isClientSide() ? REACH : SERVER_REACH, true, HAND_GRIP) != null;
    }

    /** Hanging on ice. One axe is enough to hang on; climbing takes both. */
    private static boolean gripsIceWall(LivingEntity entity) {
        if (!(entity instanceof Player player) || !enabled(player) || player.onGround() || !anyAxe(player)
                || !free(player) || !hasStamina(player)) return false;
        return liveContact(player) || RopeClip.clipped(player) && nearbyIce(player)
                || GRACE.getOrDefault(player, 0) > 0 && facesIce(player, REACH + .30);
    }

    /** Whether the player still has the strength to hold on. Remote players on a client: the server decides. */
    public static boolean hasStamina(Player player) {
        if (player.level().isClientSide()) return !player.isLocalPlayer() || !clientExhausted;
        Tally tally = player instanceof ServerPlayer server ? tally(server) : TALLIES.get(player);
        return tally == null || !tally.exhausted;
    }

    private static boolean facesIce(Player player, double reach) {
        return iceInFront(player, reach) != null;
    }

    private static BlockPos struck(Player player) {
        return iceInFront(player, SERVER_REACH);
    }

    /** The first full ice block ({@code #agartha:ice_axe_grip}) within {@code reach} of the body on the
     *  side the player faces, from the feet up to the head; null if none. */
    private static boolean liveContact(Player p) {
        return iceInFront(p, p.level().isClientSide() ? REACH : SERVER_REACH) != null;
    }

    private static boolean nearbyIce(Player player) {
        return contact(player, REACH, false, ICE_AXE_GRIP) != null;
    }

    private static BlockPos iceInFront(Player player, double reach) {
        return contact(player, reach, true, ICE_AXE_GRIP);
    }

    /** Test actual horizontal separation from full ice faces, with continuous yaw. */
    private static BlockPos contact(Player player, double reach, boolean facing, TagKey<Block> grip) {
        AABB box = player.getBoundingBox();
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        Level level = player.level();
        BlockPos best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX - reach, box.minY + 0.01, box.minZ - reach),
                BlockPos.containing(box.maxX + reach, box.maxY - 0.01, box.maxZ + reach))) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!state.is(grip) || !state.isCollisionShapeFullBlock(level, pos)) continue;
            double dx = Math.clamp(player.getX(), pos.getX(), pos.getX() + 1.0) - player.getX();
            double dz = Math.clamp(player.getZ(), pos.getZ(), pos.getZ() + 1.0) - player.getZ();
            double distance = Math.hypot(dx, dz);
            double gapX = Math.max(0, Math.max(pos.getX() - box.maxX, box.minX - pos.getX() - 1));
            double gapZ = Math.max(0, Math.max(pos.getZ() - box.maxZ, box.minZ - pos.getZ() - 1));
            if (Math.hypot(gapX, gapZ) > reach || distance < 1E-5
                    || facing && (dx * look.x + dz * look.z) / distance < 0.35) continue;
            Vec3 from = new Vec3(player.getX(), Math.clamp(pos.getY() + .5, box.minY + .01, box.maxY - .01), player.getZ());
            Vec3 to = new Vec3(player.getX() + dx * 1.01, from.y, player.getZ() + dz * 1.01);
            var hit = level.clip(new net.minecraft.world.level.ClipContext(from, to,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) continue;
            if (distance < bestDistance) { bestDistance = distance; best = pos.immutable(); }
        }
        return best;
    }

    /** Pull onto a clear ledge only when an upward swing reaches its lip. */
    private static boolean tryMantle(Player p, TagKey<Block> grip) {
        BlockPos wall = contact(p, REACH, true, grip);
        if (wall == null || grip == ICE_AXE_GRIP && !twoAxes(p)) return false;
        double top = wall.getY() + 1.0;
        if (top - p.getY() > 0.65 || top < p.getY() - 0.05) return false;
        Vec3 toward = new Vec3(wall.getX() + .5 - p.getX(), 0, wall.getZ() + .5 - p.getZ()).normalize();
        AABB destination = p.getBoundingBox().move(toward.x * .65, top - p.getY() + .02, toward.z * .65);
        if (!p.level().noCollision(p, destination)) return false;
        p.setDeltaMovement(toward.x * .22, Math.max(.22, p.getDeltaMovement().y), toward.z * .22);
        return true;
    }

    // ---- Wear, sounds and quest events (server) ----

    /** One server tick of climbing for {@code player}: stamina, wear, sounds and quest events. */
    public static void tick(ServerPlayer player) {
        Tally tally = tally(player);
        double y = player.getY();
        double dy = Double.isNaN(tally.lastY) ? 0 : y - tally.lastY;
        double horizontal = tally.lastPosition == null ? 0 : Math.hypot(player.getX() - tally.lastPosition.x, player.getZ() - tally.lastPosition.z);
        tally.lastPosition = player.position();
        tally.lastY = y;
        if (Math.abs(dy) > 4 || horizontal > 4) {
            tally.fallStartY = dy < -4 && horizontal <= 4 ? y - dy : Double.NaN;
            tally.descent = 0; tally.descentReported = false; tally.swings.reset();
            return;
        }
        if (player.onGround() || player.isInWater() || dy > 0.05) {
            tally.fallStartY = Double.NaN;
        } else if (dy < -0.01 && Double.isNaN(tally.fallStartY)) {
            tally.fallStartY = y - dy;
        }
        if (tally.scrapeCooldown > 0) tally.scrapeCooldown--;

        boolean rope = onRope(player);
        if (rope && dy < 0) {
            tally.descent -= dy;
            if (!tally.descentReported && tally.descent >= LONG_DESCENT) {
                tally.descentReported = true;
                QuestEvents.fire(player, QuestEvents.ROPE_DESCENT, (int) tally.descent);
            }
        } else if (player.onGround() || !rope || dy > 0.05) {
            tally.descent = 0;
            tally.descentReported = false;
        }

        boolean rough = !rope && gripsRoughWall(player);
        boolean gripping = !rope && (rough || gripsIceWall(player));
        if (gripping && !rough && dy < -0.05 && tally.scrapeCooldown == 0) {
            // Sliding on the picks: they scrape.
            player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("climb.scrape"), SoundSource.PLAYERS, 0.15F, 1F);
            tally.scrapeCooldown = 8;
        }
        if (player.onGround()) tally.swings.lastHand = 0;
        stamina(player, tally, gripping, rough, rope, dy, horizontal);
    }

    /** Climbing consumes stamina. Clipped rests recover slowly to a declining ceiling until grounded. */
    private static void stamina(ServerPlayer player, Tally tally, boolean gripping, boolean rough, boolean rope, double dy, double horizontal) {
        // A rope can keep the movement flag airborne while the feet still stand on solid ground.
        boolean airborne = !player.onGround() && !(rope && standingOnSolidGround(player));
        float cost = 0F;
        boolean still = Math.abs(dy) <= 0.05;
        // A slide is active even when the movement packet is small or the tether briefly
        // stops the climber. Sneak deliberately releases the picks to move down.
        boolean sliding = airborne && !gearHang(player) && (gripping || rope)
                && (dy < -0.01 || player.isShiftKeyDown() && dy <= 0.05);
        // A caught harness takes the weight without a brake. Fixed-line rests still
        // require the brake. A little harness bob does not count as climbing.
        boolean handClimbing = rough && dy > 0.05;
        boolean harnessRest = airborne && RopeClip.held(player) && !holdsJump(player)
                && !player.isShiftKeyDown() && horizontal <= 0.05 && Math.abs(dy) <= 0.3
                && !gripping && !Traverse.holding(player);
        boolean resting = harnessRest || airborne && !sliding && !handClimbing && holdsBrake(player) && horizontal <= 0.05
                && !gripping && !Traverse.holding(player)
                && (rope && still || !rope && RopeClip.held(player) && Math.abs(dy) <= 0.3);
        if (!airborne) {
            tally.restCount = 0;
            tally.restActive = false;
            tally.nonRestTicks = 0;
        } else if (!resting) {
            if (sliding || handClimbing || dy > .10 || horizontal > .10 || ++tally.nonRestTicks >= 5) tally.restActive = false;
        }
        if (resting && !player.getAbilities().instabuild) {
            tally.nonRestTicks = 0;
            int next = tally.restActive ? tally.restCount : Math.min(3, tally.restCount + 1);
            float cap = harnessRest ? Math.min(MAX_STAMINA, HARNESS_REST_CAP) : MAX_STAMINA - 25F * next;
            // A rest is used when recovery actually starts. Never lower stamina above the ceiling.
            if (tally.stamina < cap) {
                if (!harnessRest && !tally.restActive) {
                    tally.restCount = next;
                    tally.restActive = true;
                    player.sendSystemMessage(Component.translatable("message.agartha.climbing.rest_limit", (int) cap));
                }
                tally.stamina = Math.min(cap, tally.stamina + ROPE_REST);
            }
            float recovery = harnessRest ? Math.min(MAX_STAMINA, HARNESS_REST_CAP) : RECOVERED;
            if (tally.exhausted && tally.stamina >= recovery) tally.exhausted = false;
            sync(player, tally);
            return;
        }
        if (Traverse.holding(player)) {
            // Hand over hand along a traverse.
            cost = TRAVERSE_COST;
        } else if (rope && airborne && !tally.exhausted) {
            cost = dy > 0.05 ? ROPE_CLIMB_COST : sliding ? ROPE_SLIDE_COST : ROPE_HANG_COST;
        } else if (rough && airborne) {
            cost = handClimbing ? 0F : sliding ? HAND_SLIDE_COST : HANG_COST;
            if (!handsFree(player)) cost *= ONE_AXE_FACTOR;
        } else if (gripping && airborne && dy <= 0.05) {
            // Rising after a swing is paid for by the swing.
            cost = sliding ? SLIDE_COST : HANG_COST;
            if (!twoAxes(player)) cost *= ONE_AXE_FACTOR;
        } else if (airborne && !gripping && dy > 0.05 && RopeClip.clipped(player) && !tally.exhausted) {
            // Hanging in the clip and hauling up the rope.
            cost = ROPE_CLIMB_COST;
        }
        if (player.getAbilities().instabuild) {
            tally.stamina = MAX_STAMINA;
            tally.exhausted = false;
        } else if (cost > 0F) {
            tally.stamina -= cost;
            if (dy > 0.05) player.causeFoodExhaustion(0.01F);
            if (tally.stamina <= 0) exhaust(player, tally);
        } else if (!airborne) {
            tally.stamina = Math.min(MAX_STAMINA, tally.stamina + GROUND_REST);
            if (tally.exhausted && tally.stamina >= RECOVERED) tally.exhausted = false;
        }
        sync(player, tally);
    }

    private static boolean standingOnSolidGround(Player player) {
        double feet = player.getBoundingBox().minY;
        BlockPos below = BlockPos.containing(player.getX(), feet - 0.05, player.getZ());
        BlockState floor = player.level().getBlockState(below);
        var shape = floor.getCollisionShape(player.level(), below);
        return !shape.isEmpty() && floor.isFaceSturdy(player.level(), below, Direction.UP)
                && Math.abs(below.getY() + shape.max(Direction.Axis.Y) - feet) <= 0.1;
    }

    private static void exhaust(ServerPlayer player, Tally tally) {
        tally.stamina = 0;
        tally.exhausted = true;
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("climb.breath"), SoundSource.PLAYERS, 0.8F, 1F);
        player.sendSystemMessage(Component.translatable("message.agartha.climbing.exhausted"));
    }

    /** Writes stamina and rests into the player's saved data: when a whole point or a flag changes,
     *  or always (exactly) when {@code force}. */
    private static void save(ServerPlayer player, Tally tally, boolean force) {
        int whole = (int) Math.floor(tally.stamina);
        if (!force && whole == tally.savedStamina && tally.restCount == tally.savedRestCount
                && tally.restActive == tally.savedRestActive && tally.exhausted == tally.savedExhausted) return;
        var data = player.getPersistentData();
        data.putFloat(STAMINA_KEY, tally.stamina);
        data.putInt(REST_COUNT_KEY, tally.restCount);
        data.putBoolean(REST_ACTIVE_KEY, tally.restActive);
        data.putBoolean(EXHAUSTED_KEY, tally.exhausted);
        tally.savedStamina = whole;
        tally.savedRestCount = tally.restCount;
        tally.savedRestActive = tally.restActive;
        tally.savedExhausted = tally.exhausted;
    }

    private static void sync(ServerPlayer player, Tally tally) {
        save(player, tally, false);
        if (tally.stamina > 0 && tally.stamina <= RECOVERED && player.tickCount % 40 == 0)
            player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("climb.breath"), SoundSource.PLAYERS, .45F, 1F);
        int whole = (int) Math.floor(tally.stamina);
        if ((whole != tally.sentStamina || tally.exhausted != tally.sentExhausted)
                && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer)
                && net.neoforged.neoforge.network.registration.NetworkRegistry.hasChannel(
                        player.connection, dev.agartha.network.ClimbingStaminaPayload.TYPE.id())) {
            tally.sentStamina = whole;
            tally.sentExhausted = tally.exhausted;
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new dev.agartha.network.ClimbingStaminaPayload(whole, tally.exhausted));
        }
    }

    /** For validation: sets the server's stamina (0 spends it, as running out would). */
    public static void setStamina(ServerPlayer player, float stamina) {
        Tally tally = tally(player);
        tally.stamina = Math.clamp(stamina, 0, MAX_STAMINA);
        tally.exhausted = tally.stamina <= 0;
        save(player, tally, true);
        sync(player, tally);
    }

    /** The server's stamina for {@code player}. */
    public static float stamina(Player player) {
        Tally tally = player instanceof ServerPlayer server ? tally(server) : TALLIES.get(player);
        return tally == null ? MAX_STAMINA : tally.stamina;
    }

    /** On rope with no strength left: the hands open (see {@code LivingEntityClimbingMixin}). */
    public static boolean ropeSpent(LivingEntity entity) {
        return entity instanceof Player player && !hasStamina(player) && onRope(player);
    }

    // ---- Retrieving an unused rope ----

    /** Right-click a fixed rope to collect its entire pitch or traverse, leaving anchors in place. */
    public static boolean retrieve(Level level, BlockPos pos, Player player) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(ropeBlock())) return false;
        if (level.isClientSide()) return true;

        boolean traverse = Traverse.isTraverse(state);
        java.util.List<BlockPos> line;
        BlockPos top = pos;
        if (traverse) {
            line = Traverse.line(level, pos);
        } else {
            while (verticalRope(level.getBlockState(top.above()))) top = top.above();
            line = new java.util.ArrayList<>();
            for (BlockPos at = top; verticalRope(level.getBlockState(at)); at = at.below()) line.add(at);
        }

        // A pitch terminates at the nearest pitons (including a floor piton over the edge).
        java.util.Set<BlockPos> supports = new java.util.HashSet<>(line);
        if (traverse) {
            Direction along = state.getValue(ExpeditionRopeBlock.SIDE).facing().getClockWise();
            for (BlockPos at : line) {
                for (Direction side : new Direction[]{along, along.getOpposite()}) {
                    BlockPos neighbor = at.relative(side);
                    if (level.getBlockState(neighbor).getBlock() instanceof IronPitonBlock) supports.add(neighbor);
                }
            }
        } else {
            supports.add(top.above());
            supports.add(line.getLast().below());
            Direction floor = IronPitonBlock.floorFacing(level, top);
            if (floor != null) supports.add(top.above().relative(floor.getOpposite()));
        }
        if (RopeClip.usesAny(level, supports) || standingOnLine(player, supports)
                || level.players().stream().anyMatch(other -> standingOnLine(other, supports))) {
            if (player instanceof ServerPlayer sp)
                sp.sendSystemMessage(Component.translatable("message.agartha.climbing.occupied"));
            return true;
        }

        if (traverse) Traverse.reelIn(level, pos, player, false);
        else reelIn(level, top, player);
        if (player instanceof ServerPlayer sp)
            sp.sendSystemMessage(Component.translatable("message.agartha.rope.pulled_down"));
        return true;
    }

    private static boolean standingOnLine(Player player, java.util.Set<BlockPos> line) {
        if (player.isSpectator() || player.getAbilities().flying || !player.isAlive()) return false;
        if (onRope(player) && line.contains(player.blockPosition())) return true;
        if (!Traverse.holding(player)) return false;
        BlockPos head = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        return line.contains(head) || line.contains(head.above());
    }


}
