package dev.agartha.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The great whale of Agartha's sky, over a hundred blocks from nose to fluke (Story Skeleton, "The Whale Above the Storm"): it swims slow
 * circles high over the land, a shoal of little lantern fish about it, and drags a fish-shaped
 * shadow over the ground. Stepping into that shadow catches its eye and it comes down to look.
 * Fed three times (or given a harness) it carries up to four on its back, and the first steers: it
 * goes where they look. Nothing can hurt it for long. A harness lays a deck on its back
 * ({@link WhaleDeck}): people walk it and build on it, and whoever sits in its Whale Helm steers.
 */
public final class SkyWhale extends Mob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> HARNESSED =
            SynchedEntityData.defineId(SkyWhale.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TRUSTING =
            SynchedEntityData.defineId(SkyWhale.class, EntityDataSerializers.BOOLEAN);
    /** Feedings before it lets itself be ridden without a harness. */
    public static final int FEEDINGS_TO_TRUST = 3;
    /** Half the length and breadth of its shadow (SkyShadowRenderer draws it this size). */
    public static final double SHADOW_LENGTH = 114, SHADOW_WIDTH = 60;
    private static final int VISIT_TICKS = 600, SHADOW_VISIT_TICKS = 400, SHADOW_COOLDOWN = 2400;
    private static final double LURE_RANGE = 100, LURE_HORIZONTAL_RANGE = 48;
    private static final RawAnimation GLIDE = RawAnimation.begin().thenLoop("move.glide");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("move.swim");
    private static final int SEATS = 4;
    /** Height it keeps above the ground when circling or spawning naturally. */
    static final int CRUISE_ALTITUDE = 80;
    private static final double ORBIT = 100;
    private static final double CRUISE = 0.22, RIDDEN = 0.8;
    /** Half its breadth, and how far from a player its middle stops: the flank just within reach. */
    private static final double FLANK = 13.5, BESIDE = 16;
    private static final float TURN = 0.6F, RIDDEN_TURN = 1.5F;
    /** The height of its back above its belly, where riders sit. */
    private static final double BACK = 23.4;
    /** How long an unfed wild whale stays before it climbs away. */
    private static final int WILD_TICKS = 6000;

    /** The rider's climb input, set by their client each tick: +1 up (jump), −1 down (action key). */
    public static int clientFlightInput;
    private static final double CLIMB = 0.5;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private double homeX, homeZ;
    private boolean homed, wild;
    private double targetY = Double.NaN;
    private int feedings, visitTicks;
    private Vec3 visitPosition;
    /** Whose whistle it answers, and which of their whales it is ({@link WhaleBond}). */
    private java.util.UUID owner;
    private int serial;
    private long nextShadowVisit;
    /** What its harness carries (synced to clients by {@link dev.agartha.network.WhaleDeckPayload}). */
    private WhaleDeck deck = new WhaleDeck();
    /** Set while a player is being seated at the helm: the only way onto a decked whale's back as a rider. */
    private boolean seatingHelmsman;
    /** Whether anyone stands on the deck; it holds still for them. Refreshed every few ticks. */
    private boolean walkersAboard;
    /** Where its deck's blocks really are: on the server, once harnessed and ticking. */
    private WhalePlot plot;
    private int plotIndex = -1;
    /** Client: the block entities of the deck, for drawing. */
    private final java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.entity.BlockEntity> deckEntities =
            new java.util.LinkedHashMap<>();
    /** A deck saved before decks had plots, until it is laid out in one. */
    private java.util.List<WhaleDeck.Cell> savedCells = java.util.List.of();
    private java.util.List<WhaleDeck.Store> savedStores = java.util.List.of();
    /** Head to tail; the jaw reaches the belly line, the tail tapers. */
    private final SkyWhalePart[] parts = {
            new SkyWhalePart(this, 39, 12, 12), new SkyWhalePart(this, 29, 18, 17), new SkyWhalePart(this, 17, 24, 20),
            new SkyWhalePart(this, 4, 26, 22), new SkyWhalePart(this, -10, 24, 21), new SkyWhalePart(this, -24, 16, 16),
            new SkyWhalePart(this, -38, 12, 14), new SkyWhalePart(this, -52, 8, 14)};

    public SkyWhale(EntityType<? extends SkyWhale> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        // The parts' ids follow the whale's, on both sides.
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts == null) return;
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() {
        return parts;
    }

    private void placeParts() {
        double yaw = Math.toRadians(getYRot());
        for (SkyWhalePart part : parts) {
            double x = part.getX(), y = part.getY(), z = part.getZ();
            part.setPos(getX() - Math.sin(yaw) * part.ahead, getY(), getZ() + Math.cos(yaw) * part.ahead);
            part.xo = part.xOld = x;
            part.yo = part.yOld = y;
            part.zo = part.zOld = z;
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HARNESSED, false);
        builder.define(TRUSTING, false);
    }

    public boolean harnessed() {
        return entityData.get(HARNESSED);
    }

    public void setHarnessed(boolean harnessed) {
        entityData.set(HARNESSED, harnessed);
    }

    public boolean rideable() {
        return harnessed() || entityData.get(TRUSTING);
    }

    void setOwner(java.util.UUID player, int bondSerial) {
        owner = player;
        serial = bondSerial;
        wild = false;
    }

    boolean belongsTo(ServerPlayer player, WhaleBond bond) {
        return player.getUUID().equals(owner) && serial == bond.serial();
    }

    /** A dismissed whale keeps its plot under this UUID until the next call transfers it. */
    WhaleBond restingBond() {
        return new WhaleBond(java.util.Optional.of(getUUID()), serial, harnessed(), savedCells, savedStores);
    }

    /** A whale arriving on a whistle already knows its rider. */
    void restoreBond(boolean harnessed, java.util.List<WhaleDeck.Cell> cells, java.util.List<WhaleDeck.Store> stores) {
        entityData.set(TRUSTING, true);
        setHarnessed(harnessed);
        savedCells = cells;
        savedStores = stores;
    }

    // ---- The deck ----

    /** The plot its deck's blocks stand in, opened when first needed; null unless harnessed and in the world. */
    public WhalePlot plot() {
        if (plot == null && harnessed() && !isRemoved() && isAlive() && level() instanceof ServerLevel level) {
            plot = WhalePlot.open(this, level, savedCells, savedStores);
            if (plot != null) {
                plotIndex = plot.index();
                savedCells = java.util.List.of();
                savedStores = java.util.List.of();
            }
        }
        return plot;
    }

    /** Which plot is its deck's, or −1 (on the client, until the deck has been sent). */
    public int plotIndex() {
        return plotIndex;
    }

    /** Client: the deck's plot, as the server sent it. */
    public void setPlotIndex(int index) {
        plotIndex = index;
    }

    public java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.entity.BlockEntity> deckEntities() {
        return deckEntities;
    }

    /** All that the deck can carry: from the plate up to what is built on it, whichever way it faces. */
    AABB deckBox() {
        return new AABB(getX() - 24, getY() + WhaleDeck.DECK_Y - 2, getZ() - 24,
                getX() + 24, getY() + WhaleDeck.DECK_Y + WhaleDeck.HEIGHT + 4, getZ() + 24);
    }

    public WhaleDeck deck() {
        return deck;
    }

    /** Where its deck is now. */
    public WhaleDeck.Frame frame() {
        return new WhaleDeck.Frame(getX(), getY(), getZ(), getYRot());
    }

    private static net.minecraft.world.level.block.Block helmBlock() {
        return dev.agartha.registry.AgarthaBlocks.WHALE_HELM.get();
    }

    /** Where its deck was when the cargo was last carried along. */
    private WhaleDeck.@org.jspecify.annotations.Nullable Frame cargoFrame;

    /** Server: dropped items, mobs and the like on the deck move and turn with it (players carry themselves). */
    private void carryCargo(ServerLevel level) {
        WhaleDeck.Frame now = frame(), was = cargoFrame != null ? cargoFrame : now;
        cargoFrame = now;
        if (was.equals(now)) return;
        float turn = Mth.wrapDegrees(now.yaw() - was.yaw());
        for (Entity e : level.getEntities(this, deckBox(), WhaleDeckPhysics::cargo)) {
            Vec3 local = was.toLocal(e.position());
            if (!WhaleDeck.aboard(local)) continue;
            Vec3 moved = now.toWorld(local);
            e.setPos(moved.x, moved.y, moved.z);
            e.setYRot(e.getYRot() + turn);
            if (e instanceof LivingEntity living) {
                living.setYHeadRot(living.getYHeadRot() + turn);
                living.yBodyRot += turn;
            }
            e.setDeltaMovement(now.direction(was.direction(e.getDeltaMovement(), true), false));
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        WhaleDeckPhysics.decked(level()).remove(this);
        if (plot != null) plot.close();
        plot = null;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        // What its chests held falls with it.
        if (plot != null) {
            plot.spill();
            plot.close();
            plot = null;
        }
    }

    public void sendDeck(net.minecraft.server.level.ServerPlayer player) {
        if (plot != null) plot.send(player);
    }

    /** Whether {@code entity} stands (or jumps) over this whale's deck. */
    public boolean carries(Entity entity) {
        return harnessed() && !entity.isPassenger() && WhaleDeck.aboard(WhaleDeckPhysics.local(entity, this));
    }

    private boolean anyoneAboard(ServerLevel level) {
        for (var player : level.players()) {
            if (!player.isSpectator() && player.distanceToSqr(this) < 64 * 64 && carries(player)) return true;
        }
        return false;
    }

    boolean occupied(ServerLevel level) {
        return isVehicle() || harnessed() && anyoneAboard(level);
    }

    /** Whether a deck cell is in a player's reach, going by where on the deck they stand. */
    private boolean reaches(Player player, net.minecraft.core.BlockPos cell) {
        Vec3 eye = WhaleDeckPhysics.local(player, this).add(0, player.getEyeHeight(), 0);
        return eye.distanceTo(new Vec3(cell.getX() + .5, WhaleDeck.DECK_Y + cell.getY() + .5, cell.getZ() + .5))
                <= player.blockInteractionRange() + 3;
    }

    /** Somewhere free to stand on the deck, nearest its middle. */
    private Vec3 boardingSpot() {
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = WhaleDeck.MIN_X + 1; x < WhaleDeck.MAX_X - 1; x++)
            for (int z = WhaleDeck.MIN_Z + 1; z < WhaleDeck.MAX_Z - 1; z++) {
                if (!WhaleDeck.inBounds(new net.minecraft.core.BlockPos(x, 0, z))) continue;
                int y = 0;
                while (y < WhaleDeck.HEIGHT && deck.get(new net.minecraft.core.BlockPos(x, y, z)) != null) y++;
                if (y + 1 >= WhaleDeck.HEIGHT || deck.get(new net.minecraft.core.BlockPos(x, y + 1, z)) != null) continue;
                double distance = x * x + (z - 2) * (z - 2) + y * 4;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = new Vec3(x + .5, WhaleDeck.DECK_Y + y + .05, z + .5);
                }
            }
        return frame().toWorld(best != null ? best : new Vec3(0.5, WhaleDeck.DECK_Y + WhaleDeck.HEIGHT, 0.5));
    }

    void seatHelmsman(net.minecraft.server.level.ServerPlayer player) {
        if (isVehicle()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.busy"));
            return;
        }
        seatingHelmsman = true;
        boolean seated = player.startRiding(this);
        seatingHelmsman = false;
        if (seated) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.helm_controls",
                    Component.keybind("key.jump"), Component.keybind("key.agartha.action")));
            if (owner == null && WhaleBond.of(player).whale().isEmpty()) WhaleBond.claim(player, this);
        }
    }

    /** A player used or struck a deck cell ({@link dev.agartha.network.WhaleDeckActionPayload}). */
    public void deckAction(net.minecraft.server.level.ServerPlayer player, dev.agartha.network.WhaleDeckActionPayload action) {
        net.minecraft.core.BlockPos cell = action.cell();
        if (!harnessed() || !isAlive() || !reaches(player, cell) || plot() == null) return;
        if (cell.getY() >= 0 && !WhaleDeck.inBounds(cell)) return;
        if (action.breaks()) {
            if (cell.getY() >= 0) plot.breakBlock(player, cell);
        } else {
            plot.use(player, cell, action.face(), action.at());
        }
    }

    void holdStill() {
        walkersAboard = true;
        setDeltaMovement(Vec3.ZERO);
    }

    private void boardDeck(ServerPlayer player) {
        Vec3 spot = boardingSpot();
        player.teleportTo(spot.x, spot.y, spot.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        holdStill();
        player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.boarded"));
    }

    /** A whistle brings the owner straight to the deck or into the first riding seat. */
    boolean boardByWhistle(ServerPlayer player) {
        if (harnessed()) {
            if (plot() == null) return false;
            boardDeck(player);
        } else {
            if (!player.startRiding(this, true, true)) return false;
            player.resetFallDistance();
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.controls",
                    Component.keybind("key.jump"), Component.keybind("key.agartha.action")));
        }
        visitTicks = 0;
        return true;
    }

    /** A whale the sky made by itself, which drifts away again when nobody is near. */
    public void setWild() {
        wild = true;
    }

    public boolean wild() {
        return wild && !rideable();
    }

    @Override
    public void tick() {
        super.tick();
        // Its body never lags its heading: the deck is walked by one and drawn by the other.
        yBodyRot = yHeadRot = getYRot();
        placeParts();
        if (harnessed()) WhaleDeckPhysics.decked(level()).add(this);
        if (level() instanceof ServerLevel level && harnessed()) {
            carryCargo(level);
            WhaleDeckPhysics.carryWalkers(this);
            if (plot() != null) plot.tick();
        }
        if (isRemoved()) return;
        // Another has since answered the whistle in its place.
        if (level() instanceof ServerLevel level && tickCount % 20 == 1) {
            WhalePlots plots = WhalePlots.of(level.getServer());
            if (plots != null && plots.replaced(getUUID())) {
                plots.forget(getUUID());
                discard();
                return;
            }
        }
        fallDistance = 0;
        // Its visit over, a wild whale climbs out of sight.
        if (level() instanceof ServerLevel level && departing() && getY() > level.getMaxY() + 40) discard();
        if (level() instanceof ServerLevel level && !homed) {
            homed = true;
            homeX = getX();
            homeZ = getZ();
        }
        if (tickCount % 200 == 0 && getHealth() < getMaxHealth()) heal(10);
        if (visitTicks > 0) visitTicks--;
        if (level() instanceof ServerLevel level && tickCount % 10 == 0) lookBelow(level);
        if (level() instanceof ServerLevel level && tickCount % 5 == 0) walkersAboard = harnessed() && anyoneAboard(level);
        // Its owner has since been met by another in its place.
        if (level() instanceof ServerLevel level && owner != null && tickCount % 20 == 0 && !isVehicle()
                && level.getServer().getPlayerList().getPlayer(owner) instanceof net.minecraft.server.level.ServerPlayer player
                && serial < WhaleBond.of(player).serial()) {
            discard();
        }
    }

    private boolean departing() {
        return wild() && feedings == 0 && visitTicks == 0 && !isVehicle() && tickCount > WILD_TICKS;
    }

    /** Whether {@code player} stands in the shadow, out under the open sky. */
    public boolean shades(Player player) {
        double yaw = Math.toRadians(getYRot());
        double dx = player.getX() - getX(), dz = player.getZ() - getZ();
        double along = (dz * Math.cos(yaw) - dx * Math.sin(yaw)) / (SHADOW_LENGTH / 2);
        double across = (dx * Math.cos(yaw) + dz * Math.sin(yaw)) / (SHADOW_WIDTH / 2);
        return along * along + across * across < 1 && player.getY() < getY() - 4
                && level().canSeeSky(player.blockPosition());
    }

    /** The whale sings and visits the spot where it first noticed someone in its shadow. */
    public void lookBelow(ServerLevel level) {
        long now = level.getGameTime();
        if (isVehicle() || walkersAboard || visitTicks > 0 || now < nextShadowVisit) return;
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive() || !shades(player)) continue;
            nextShadowVisit = now + SHADOW_COOLDOWN;
            visitPosition = player.position();
            visitTicks = SHADOW_VISIT_TICKS;
            level.playSound(null, player.blockPosition(), dev.agartha.registry.AgarthaSounds.voice("sky_whale", "call"),
                    net.minecraft.sounds.SoundSource.NEUTRAL, 1.5F, 1.0F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.WAX_ON, player.getX(), player.getY() + 3,
                    player.getZ(), 50, 1.5, 1.5, 1.5, 0.1);
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.REGENERATION, 200, 0));
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.noticed"));
            return;
        }
    }

    @Override
    public void travel(Vec3 input) {
        LivingEntity rider = getControllingPassenger();
        Vec3 wanted;
        if (rider instanceof Player player) {
            // Forward along the rider's gaze; still hands leave it hanging in the air.
            float forward = (float) Math.max(-0.25, input.z);
            wanted = forward == 0 ? Vec3.ZERO : Vec3.directionFromRotation(player.getXRot(), getYRot()).scale(RIDDEN * forward);
            // Jump and the action key lift and lower it, moving or not.
            wanted = wanted.add(0, CLIMB * clientFlightInput, 0);
        } else if (level() instanceof ServerLevel level) {
            // It holds still under a rider who isn't steering, and for anyone walking its deck.
            wanted = isVehicle() || walkersAboard ? Vec3.ZERO : cruise(level);
        } else {
            return;
        }
        if (rider != null) noPhysics = false;
        setDeltaMovement(getDeltaMovement().lerp(wanted, 0.06));
        // Where it was left is where it will circle.
        if (rider != null) {
            homeX = getX();
            homeZ = getZ();
        }
        move(MoverType.SELF, getDeltaMovement());
    }

    /** The next stretch of a wide circle round home, at a height over the ground. */
    private Vec3 cruise(ServerLevel level) {
        Vec3 destination = visitTicks > 0 ? visitPosition : null;
        if (destination == null) {
            Player guest = level.getNearestPlayer(getX(), getY(), getZ(), LURE_RANGE,
                    e -> e instanceof Player p && p.isAlive() && !p.isSpectator()
                            && p.position().subtract(position()).horizontalDistanceSqr()
                                    <= LURE_HORIZONTAL_RANGE * LURE_HORIZONTAL_RANGE
                            && (lure(p.getMainHandItem()) || lure(p.getOffhandItem())));
            if (guest != null) destination = guest.position();
        }
        // Nothing that low may snag it on the trees on the way down.
        noPhysics = destination != null;
        if (destination != null) return approach(destination);
        double angle = Math.atan2(getZ() - homeZ, getX() - homeX) + 0.35;
        double tx = homeX + Math.cos(angle) * ORBIT, tz = homeZ + Math.sin(angle) * ORBIT;
        if (Double.isNaN(targetY) || tickCount % 40 == 0) {
            int ground = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()),
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) tx, (int) tz));
            targetY = Math.min(ground + CRUISE_ALTITUDE, level.getMaxY() - 12);
        }
        float yaw = (float) (Mth.atan2(tz - getZ(), tx - getX()) * Mth.RAD_TO_DEG) - 90F;
        setYRot(Mth.approachDegrees(getYRot(), yaw, TURN));
        yBodyRot = yHeadRot = getYRot();
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot()).scale(CRUISE);
        double climb = departing() ? 0.25 : Mth.clamp((targetY - getY()) * 0.02, -0.08, 0.08);
        return new Vec3(ahead.x, climb + Math.sin(tickCount * 0.02) * 0.01, ahead.z);
    }

    /** What brings a whale down to the one holding it. */
    private static boolean lure(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(dev.agartha.Agartha.MOD_ID)
                && (id.getPath().equals("lanternfruit") || id.getPath().equals("dreamroot")
                        || id.getPath().equals("aether_silk") || id.getPath().equals("whale_harness"));
    }

    /** Sinks down beside the destination until its flank is within reach, and waits there. */
    private Vec3 approach(Vec3 destination) {
        Vec3 to = destination.subtract(position()).add(0, -0.5, 0);
        double flat = Math.hypot(to.x, to.z);
        // Turning stops once they can walk up to it, or it would sweep round them.
        if (flat > BESIDE + 1) {
            float bearing = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90F;
            float yaw = Math.abs(Mth.wrapDegrees(bearing + 90 - getYRot()))
                    < Math.abs(Mth.wrapDegrees(bearing - 90 - getYRot())) ? bearing + 90 : bearing - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, TURN * 3));
            yBodyRot = yHeadRot = getYRot();
        }
        // Toward them from afar; off to the side if they are under its belly.
        double along = flat > BESIDE ? Math.min(0.6, (flat - BESIDE) * 0.05)
                : flat < FLANK - 2 ? -Math.min(0.6, (FLANK - flat) * 0.05) : 0;
        double yaw = Math.toRadians(getYRot());
        double dx = flat > 1 ? to.x / flat : -Math.cos(yaw), dz = flat > 1 ? to.z / flat : -Math.sin(yaw);
        // It only comes down once they are clear of its belly.
        double climb = flat < FLANK - 2 ? 0 : Mth.clamp(to.y * 0.05, -0.45, 0.45);
        return new Vec3(dx * along, climb, dz * along);
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        setYRot(Mth.approachDegrees(getYRot(), controller.getYRot(), RIDDEN_TURN));
        // A deck stays level under its walkers.
        setXRot(harnessed() ? 0F : controller.getXRot() * 0.3F);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        return new Vec3(0, 0, controller.zza);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return rideable() && getFirstPassenger() instanceof Player rider ? rider : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        if (harnessed()) return seatingHelmsman && getPassengers().isEmpty();
        return rideable() && getPassengers().size() < SEATS;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        var helm = harnessed() ? deck.helm(helmBlock()) : java.util.Optional.<net.minecraft.core.BlockPos>empty();
        if (helm.isPresent()) {
            var h = helm.get();
            return frame().direction(new Vec3(h.getX() + .5, WhaleDeck.DECK_Y + h.getY() + .35, h.getZ() + .5), false);
        }
        int seat = Math.max(0, getPassengers().indexOf(passenger));
        double side = seat < 2 ? 0 : seat == 2 ? 5 : -5;
        double along = seat == 0 ? 8 : -2;
        return new Vec3(side, BACK, along).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    /** Off beside the flank, or left on its back where the ground is in the way. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        var helm = harnessed() ? deck.helm(helmBlock()) : java.util.Optional.<net.minecraft.core.BlockPos>empty();
        if (helm.isPresent()) {
            // Up out of the seat, behind it, or onto it if something is built there.
            var h = helm.get();
            var behind = h.north();
            boolean clear = WhaleDeck.inBounds(behind) && deck.get(behind) == null && deck.get(behind.above()) == null;
            Vec3 local = clear ? new Vec3(behind.getX() + .5, WhaleDeck.DECK_Y + behind.getY() + .05, behind.getZ() + .5)
                    : new Vec3(h.getX() + .5, WhaleDeck.DECK_Y + h.getY() + 1.05, h.getZ() + .5);
            return frame().toWorld(local);
        }
        for (double side : new double[] {FLANK + 2, -FLANK - 2}) {
            Vec3 spot = position().add(new Vec3(side, 1, 0).yRot(-getYRot() * Mth.DEG_TO_RAD));
            if (level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(spot))) return spot;
        }
        return position().add(0, BACK, 0);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var held = player.getItemInHand(hand);
        if (food(held)) {
            if (level() instanceof ServerLevel level) feed(level, player, held);
            return InteractionResult.SUCCESS;
        }
        if (held.is(AgarthaItems.WHALE_HARNESS.get()) && !harnessed()) {
            if (!level().isClientSide()) {
                setHarnessed(true);
                wild = false;
                plot();
                if (!player.getAbilities().instabuild) held.shrink(1);
                playSound(SoundEvents.HORSE_SADDLE.value(), 2.0F, 0.6F);
                if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                    dev.agartha.quest.QuestEvents.fire(server, "whale_harnessed");
                    WhaleBond.claim(server, this);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (harnessed() && !player.isSecondaryUseActive()) {
            // A decked whale is walked, not ridden: step aboard, and steer from its helm.
            if (!level().isClientSide() && !carries(player) && player instanceof net.minecraft.server.level.ServerPlayer server) {
                boardDeck(server);
                if (owner == null && WhaleBond.of(server).whale().isEmpty()) WhaleBond.claim(server, this);
            }
            return InteractionResult.SUCCESS;
        }
        if (rideable() && !player.isSecondaryUseActive() && getPassengers().size() < SEATS) {
            if (!level().isClientSide()) {
                if (player.startRiding(this)) {
                    player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.controls",
                            Component.keybind("key.jump"), Component.keybind("key.agartha.action")));
                }
                // A rideable whale nobody has claimed becomes the first rider's, if they have none.
                if (owner == null && player instanceof net.minecraft.server.level.ServerPlayer server
                        && WhaleBond.of(server).whale().isEmpty()) {
                    WhaleBond.claim(server, this);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!rideable() && !level().isClientSide() && held.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.unharnessed"));
        }
        return super.mobInteract(player, hand);
    }

    private static boolean food(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(dev.agartha.Agartha.MOD_ID)
                && (id.getPath().equals("lanternfruit") || id.getPath().equals("dreamroot"));
    }

    private void feed(ServerLevel level, Player player, net.minecraft.world.item.ItemStack held) {
        if (!player.getAbilities().instabuild) held.shrink(1);
        heal(20);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, player.getX(), player.getY() + 2.2,
                player.getZ(), 7, 0.6, 0.4, 0.6, 0);
        playSound(dev.agartha.registry.AgarthaSounds.voice("sky_whale", "eat"), 2.0F, 1.0F);
        // It lingers where it was fed.
        visitPosition = player.position();
        visitTicks = VISIT_TICKS;
        if (rideable()) {
            // Your own whale replaces a lost whistle.
            if (player instanceof net.minecraft.server.level.ServerPlayer server && player.getUUID().equals(owner)) {
                WhaleBond.claim(server, this);
            }
            return;
        }
        if (++feedings >= FEEDINGS_TO_TRUST) {
            entityData.set(TRUSTING, true);
            wild = false;
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.trusts"));
            if (player instanceof net.minecraft.server.level.ServerPlayer server) WhaleBond.claim(server, this);
        } else {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.fed", feedings, FEEDINGS_TO_TRUST));
        }
    }

    /** Getting off high in the air is no fall: the whale's wake lets its riders down gently. */
    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide() && !harnessed() && passenger instanceof LivingEntity living && living.isAlive()) {
            living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOW_FALLING, 600, 0));
        }
    }

    /** Blows glance off a whale: it takes a quarter of them, and none of a fall or the walls. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (!(source.getEntity() instanceof Player) && amount < 1000F) return false;
        return super.hurtServer(level, source, amount * 0.25F);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void playAmbientSound() {
        playSound(dev.agartha.registry.AgarthaSounds.voice("sky_whale", random.nextInt(3) == 0 ? "breath" : "ambient"),
                getSoundVolume(), 0.95F + random.nextFloat() * 0.1F);
    }

    /** Songs last several seconds, so they need room between them. */
    @Override
    public int getAmbientSoundInterval() {
        return 900;
    }

    /** Carries as far as the whale is seen. */
    @Override
    protected float getSoundVolume() {
        return 3.0F;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return dev.agartha.registry.AgarthaSounds.voice("sky_whale", "hurt");
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return dev.agartha.registry.AgarthaSounds.voice("sky_whale", "death");
    }

    @Override
    public void baseTick() {
        super.baseTick();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("harnessed", harnessed());
        // Its deck is saved in its plot. Only one that hasn't been laid out there yet is still kept here.
        if (!savedCells.isEmpty()) output.store("deck", WhaleDeck.CODEC, savedCells);
        if (!savedStores.isEmpty()) output.store("deck_stores", WhaleDeck.STORES_CODEC, savedStores);
        output.putBoolean("trusting", entityData.get(TRUSTING));
        output.putInt("feedings", feedings);
        if (owner != null) {
            output.putString("owner", owner.toString());
            output.putInt("serial", serial);
        }
        output.putBoolean("wild", wild);
        if (homed) {
            output.putDouble("home_x", homeX);
            output.putDouble("home_z", homeZ);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setHarnessed(input.getBooleanOr("harnessed", false));
        // Harnessed before decks had plots: it is laid out in one when it first ticks.
        savedCells = input.read("deck", WhaleDeck.CODEC).orElse(java.util.List.of());
        savedStores = input.read("deck_stores", WhaleDeck.STORES_CODEC).orElse(java.util.List.of());
        entityData.set(TRUSTING, input.getBooleanOr("trusting", false));
        feedings = input.getIntOr("feedings", 0);
        String id = input.getStringOr("owner", "");
        owner = id.isEmpty() ? null : java.util.UUID.fromString(id);
        serial = input.getIntOr("serial", 0);
        wild = input.getBooleanOr("wild", false);
        double x = input.getDoubleOr("home_x", Double.NaN), z = input.getDoubleOr("home_z", Double.NaN);
        if (!Double.isNaN(x) && !Double.isNaN(z)) {
            homeX = x;
            homeZ = z;
            homed = true;
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SkyWhale>("swim", 10, test -> test.setAndContinue(test.isMoving() ? SWIM : GLIDE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
