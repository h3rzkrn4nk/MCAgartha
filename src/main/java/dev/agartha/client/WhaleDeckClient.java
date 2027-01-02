package dev.agartha.client;

import dev.agartha.entity.SkyWhale;
import dev.agartha.entity.SkyWhalePart;
import dev.agartha.entity.WhaleDeck;
import dev.agartha.entity.WhaleDeckPhysics;
import dev.agartha.entity.WhalePlots;
import dev.agartha.network.WhaleDeckActionPayload;
import dev.agartha.network.WhaleDeckEventPayload;
import dev.agartha.network.WhaleDeckPayload;
import dev.agartha.network.WhaleDeckWalkPayload;
import dev.agartha.registry.AgarthaBlocks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

/**
 * The client's half of a whale's deck ({@link WhaleDeck}): its blocks as the server sends them, with their lids,
 * flames and records, carrying the player along as the whale swims and turns, showing the others who walk it
 * where they are on it, and using, building and breaking while aiming at the deck.
 */
public final class WhaleDeckClient {
    private WhaleDeckClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event -> {
            event.register(WhaleDeckPayload.TYPE, (payload, context) -> show(payload));
            event.register(WhaleDeckEventPayload.TYPE, (payload, context) -> happened(payload));
            event.register(WhaleDeckWalkPayload.TYPE, (payload, context) -> walked(payload));
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            Minecraft minecraft = Minecraft.getInstance();
            carry(minecraft);
            if (minecraft.level == null) {
                WALKERS.clear();
                RECORDS.clear();
                told = null;
                return;
            }
            showWalkers(minecraft.level);
            if (!minecraft.isPaused()) animate(minecraft);
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, WhaleDeckClient::onClick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, WhaleDeckClient::keepWhaleInSight);
    }

    /** The detached camera can be 75 blocks away, well beyond the end of dense biome fog. */
    private static void keepWhaleInSight(ViewportEvent.RenderFog event) {
        var camera = event.getCamera();
        if (event.getType() != FogType.ATMOSPHERIC || !camera.isDetached() || !(camera.entity() instanceof Player player)) return;
        if (!(player.getVehicle() instanceof SkyWhale) && WhaleDeckPhysics.under(player) == null) return;
        // Leave the deck and rider clear, then let the surrounding fog take over.
        float clear = (float) camera.position().distanceTo(player.position()) + 32F;
        var fog = event.getFogData();
        fog.environmentalStart = Math.max(fog.environmentalStart, clear);
        fog.environmentalEnd = Math.max(fog.environmentalEnd, clear + 24F);
        fog.renderDistanceStart = Math.max(fog.renderDistanceStart, clear);
        fog.renderDistanceEnd = Math.max(fog.renderDistanceEnd, clear + 24F);
    }

    // ---- What is on the deck ----

    private static @Nullable SkyWhale whale(int id) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getEntity(id) instanceof SkyWhale whale ? whale : null;
    }

    private static void show(WhaleDeckPayload payload) {
        SkyWhale whale = whale(payload.whale());
        if (whale == null) return;
        Map<BlockPos, BlockEntity> entities = whale.deckEntities();
        whale.setPlotIndex(payload.plot());
        if (payload.all()) {
            whale.deck().clear();
            entities.clear();
        }
        for (WhaleDeck.Cell cell : payload.cells()) {
            BlockState state = cell.state();
            if (state.isAir()) whale.deck().remove(cell.pos());
            else whale.deck().put(cell.pos(), state);
            BlockEntity entity = entities.get(cell.pos());
            if (!(state.getBlock() instanceof EntityBlock block)) {
                entities.remove(cell.pos());
            } else if (entity != null && entity.getType().isValid(state)) {
                entity.setBlockState(state);
            } else {
                // At its place in the plot, where this level has nothing it could mistake for its neighbours.
                entity = block.newBlockEntity(WhalePlots.origin(payload.plot()).offset(cell.pos()), state);
                if (entity == null) continue;
                entity.setLevel(whale.level());
                entities.put(cell.pos().immutable(), entity);
            }
        }
        for (WhaleDeckPayload.Contents contents : payload.contents()) {
            BlockEntity entity = entities.get(contents.cell());
            if (entity != null) entity.handleUpdateTag(TagValueInput.create(ProblemReporter.DISCARDING, whale.registryAccess(), contents.tag()));
        }
    }

    private record Playing(int whale, BlockPos cell) {}

    private static final Map<Playing, SoundInstance> RECORDS = new HashMap<>();

    private static void happened(WhaleDeckEventPayload payload) {
        SkyWhale whale = whale(payload.whale());
        if (whale == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        BlockEntity entity = whale.deckEntities().get(payload.cell());
        switch (payload.kind()) {
            case WhaleDeckEventPayload.BLOCK -> {
                if (entity != null) entity.triggerEvent(payload.a(), payload.b());
            }
            case WhaleDeckEventPayload.WRITE_SIGN -> {
                if (entity instanceof SignBlockEntity sign && minecraft.player != null) minecraft.player.openTextEdit(sign, payload.a() == 1);
            }
            case WhaleDeckEventPayload.RECORD, WhaleDeckEventPayload.RECORD_STOPPED -> {
                Playing key = new Playing(payload.whale(), payload.cell());
                SoundInstance old = RECORDS.remove(key);
                if (old != null) minecraft.getSoundManager().stop(old);
                if (payload.kind() == WhaleDeckEventPayload.RECORD_STOPPED) return;
                whale.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG).get(payload.a()).ifPresent(song -> {
                    SoundInstance record = new DeckRecord(song.value().soundEvent().value(), whale, payload.cell());
                    RECORDS.put(key, record);
                    minecraft.getSoundManager().play(record);
                    minecraft.gui.setNowPlaying(song.value().description());
                });
            }
            default -> { }
        }
    }

    /** A record on a jukebox that moves. */
    private static final class DeckRecord extends AbstractTickableSoundInstance {
        private final SkyWhale whale;
        private final BlockPos cell;

        DeckRecord(SoundEvent sound, SkyWhale whale, BlockPos cell) {
            super(sound, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.whale = whale;
            this.cell = cell;
            volume = 4F;
            tick();
        }

        @Override
        public void tick() {
            if (whale.isRemoved()) {
                stop();
                return;
            }
            Vec3 at = whale.frame().toWorld(new Vec3(cell.getX() + .5, WhaleDeck.DECK_Y + cell.getY() + .5, cell.getZ() + .5));
            x = at.x;
            y = at.y;
            z = at.z;
        }
    }

    /** The whale whose deck's blocks are making particles and sounds just now, at their places in its plot. */
    private static @Nullable SkyWhale animating;

    /** Where a point of the plot being animated is in the world; null when none is, or the point is outside it. */
    public static @Nullable Vec3 fromPlot(double x, double y, double z) {
        if (animating == null) return null;
        BlockPos origin = WhalePlots.origin(animating.plotIndex());
        Vec3 local = new Vec3(x - origin.getX(), y - origin.getY(), z - origin.getZ());
        return local.horizontalDistanceSqr() > 64 * 64 ? null : animating.frame().toWorld(local.add(0, WhaleDeck.DECK_Y, 0));
    }

    public static Vec3 directionFromPlot(double x, double y, double z) {
        return animating == null ? new Vec3(x, y, z) : animating.frame().direction(new Vec3(x, y, z), false);
    }

    public static void outsidePlot(Runnable run) {
        SkyWhale whale = animating;
        animating = null;
        try {
            run.run();
        } finally {
            animating = whale;
        }
    }

    /** Lids, flames and smoke. */
    private static void animate(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        for (SkyWhale whale : level.getEntitiesOfClass(SkyWhale.class, minecraft.player.getBoundingBox().inflate(80), SkyWhale::harnessed)) {
            if (whale.plotIndex() < 0) continue;
            BlockPos origin = WhalePlots.origin(whale.plotIndex());
            animating = whale;
            try {
                for (BlockEntity entity : java.util.List.copyOf(whale.deckEntities().values())) tick(level, entity);
                // As often as the game itself comes round to a block near the player: about one tick in fifty.
                for (WhaleDeck.Cell cell : whale.deck().cells()) {
                    if (level.getRandom().nextInt(50) == 0) {
                        cell.state().getBlock().animateTick(cell.state(), level, origin.offset(cell.pos()), level.getRandom());
                    }
                }
            } finally {
                animating = null;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void tick(ClientLevel level, T entity) {
        BlockState state = entity.getBlockState();
        if (!(state.getBlock() instanceof EntityBlock block)) return;
        var ticker = (BlockEntityTicker<T>) block.getTicker(level, state, entity.getType());
        if (ticker != null) ticker.tick(level, entity.getBlockPos(), state, entity);
    }

    // ---- Walking it ----

    /** Another player on a deck: where they are shown on it, and where they were last said to be. */
    private static final class Walker {
        int whale, steps, age;
        Vec3 shown, target;
    }

    private static final Map<Integer, Walker> WALKERS = new HashMap<>();
    /** What the server was last told of this player's place, and how many ticks ago. */
    private static @Nullable WhaleDeckWalkPayload told;
    private static int toldAgo;

    private static void walked(WhaleDeckWalkPayload payload) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self != null && payload.player() == self.getId()) {
            // Something is in the way there: back to where the server has us.
            SkyWhale whale = whale(payload.whale());
            if (whale == null || self.isPassenger()) return;
            Vec3 at = WhaleDeckPhysics.frame(whale).toWorld(payload.local());
            self.setPos(at.x, at.y, at.z);
            self.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (payload.whale() < 0) {
            WALKERS.remove(payload.player());
            return;
        }
        Walker walker = WALKERS.computeIfAbsent(payload.player(), id -> new Walker());
        if (walker.shown == null || walker.whale != payload.whale()) walker.shown = payload.local();
        walker.whale = payload.whale();
        walker.target = payload.local();
        walker.steps = 3;
        walker.age = 0;
    }

    /** Puts the other walkers where they are on their decks, as those are here and now. */
    private static void showWalkers(ClientLevel level) {
        WALKERS.entrySet().removeIf(entry -> {
            Walker walker = entry.getValue();
            if (++walker.age > 60) return true;
            if (!(level.getEntity(entry.getKey()) instanceof Player player) || !(whale(walker.whale) instanceof SkyWhale whale)) return false;
            if (!player.isAlive() || player.isPassenger() || player.isSleeping()) return true;
            Vec3 before = walker.shown;
            if (walker.steps > 0) walker.shown = before.add(walker.target.subtract(before).scale(1.0 / walker.steps--));
            Vec3 at = whale.frame().toWorld(walker.shown);
            player.setPos(at.x, at.y, at.z);
            // Their legs go by their steps on the deck, not by the whale's way through the air.
            player.walkAnimation.setSpeed((float) Math.min(walker.shown.subtract(before).horizontalDistance() * 4, 1));
            return false;
        });
    }

    /** Tells the server where on a deck this player is: at every step, and now and then while they stand. */
    private static void tell(LocalPlayer player, @Nullable SkyWhale whale) {
        toldAgo++;
        if (whale == null) {
            if (told != null) ClientPacketDistributor.sendToServer(new WhaleDeckWalkPayload(player.getId(), -1, Vec3.ZERO));
            told = null;
            return;
        }
        Vec3 local = whale.frame().toLocal(player.position());
        if (told != null && told.whale() == whale.getId() && toldAgo < 10 && told.local().distanceToSqr(local) < 1e-6) return;
        told = new WhaleDeckWalkPayload(player.getId(), whale.getId(), local);
        toldAgo = 0;
        ClientPacketDistributor.sendToServer(told);
    }

    /** Moves the player with the deck they stand on, by however far the whale went this tick. */
    private static void carry(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            WhaleDeckPhysics.FRAMES.clear();
            cameraBeforeHelm = null;
            return;
        }
        helmCamera(minecraft, player);
        Map<Integer, WhaleDeck.Frame> next = new HashMap<>();
        SkyWhale carried = null;
        for (SkyWhale whale : minecraft.level.getEntitiesOfClass(SkyWhale.class, player.getBoundingBox().inflate(160),
                SkyWhale::harnessed)) {
            WhaleDeck.Frame now = whale.frame();
            WhaleDeck.Frame was = WhaleDeckPhysics.FRAMES.getOrDefault(whale.getId(), now);
            next.put(whale.getId(), now);
            if (carried != null || player.isPassenger() || player.isSleeping() || player.isSpectator()) continue;
            Vec3 local = was.toLocal(player.position());
            if (!WhaleDeck.aboard(local)) continue;
            carried = whale;
            Vec3 moved = now.toWorld(local);
            float turn = Mth.wrapDegrees(now.yaw() - was.yaw());
            player.setPos(moved.x, moved.y, moved.z);
            player.setYRot(player.getYRot() + turn);
            player.setYHeadRot(player.getYHeadRot() + turn);
            player.setYBodyRot(player.yBodyRot + turn);
            player.setDeltaMovement(now.direction(was.direction(player.getDeltaMovement(), true), false));
        }
        WhaleDeckPhysics.FRAMES.clear();
        WhaleDeckPhysics.FRAMES.putAll(next);
        tell(player, carried);
    }

    /** The camera the player had before taking a helm, given back when they stand up; null when not at one. */
    private static net.minecraft.client.CameraType cameraBeforeHelm;

    /** Taking a whale's helm swings the camera out behind it; leaving gives back the view the player had. */
    private static void helmCamera(Minecraft minecraft, LocalPlayer player) {
        boolean atHelm = player.getVehicle() instanceof SkyWhale whale && whale.harnessed();
        var options = minecraft.options;
        if (atHelm && cameraBeforeHelm == null) {
            cameraBeforeHelm = options.getCameraType();
            options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        } else if (!atHelm && cameraBeforeHelm != null) {
            // Only if they didn't change it themselves while flying.
            if (options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_BACK) options.setCameraType(cameraBeforeHelm);
            cameraBeforeHelm = null;
        }
    }

    private record Aim(SkyWhale whale, WhaleDeck.Hit hit, double distance) {}

    /** The nearest deck cell the player is looking at, within their reach. */
    private static Aim aim(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1F).scale(player.blockInteractionRange()));
        Aim best = null;
        for (SkyWhale whale : player.level().getEntitiesOfClass(SkyWhale.class, player.getBoundingBox().inflate(80),
                SkyWhale::harnessed)) {
            WhaleDeck.Frame frame = WhaleDeckPhysics.frame(whale);
            WhaleDeck.Hit hit = whale.deck().clip(frame.toLocal(eye), frame.toLocal(end));
            if (hit == null) continue;
            double distance = frame.toWorld(hit.location()).distanceTo(eye);
            if (best == null || distance < best.distance()) best = new Aim(whale, hit, distance);
        }
        return best;
    }

    private static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() && !event.isAttack()) return;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || player.isPassenger()) return;
        Aim aim = aim(player);
        if (aim == null) return;
        // Anything else in the way first, unless it is the whale itself.
        HitResult other = minecraft.hitResult;
        if (other != null && other.getType() != HitResult.Type.MISS
                && !(other instanceof EntityHitResult entity && (entity.getEntity() instanceof SkyWhale
                        || entity.getEntity() instanceof SkyWhalePart))
                && other.getLocation().distanceTo(player.getEyePosition()) < aim.distance()) {
            return;
        }
        WhaleDeck.Hit hit = aim.hit();
        if (event.isAttack()) {
            if (hit.floor()) {
                event.setCanceled(true);
                event.setSwingHand(false);
                return;
            }
        } else {
            BlockState struck = hit.floor() ? null : aim.whale().deck().get(hit.cell());
            var main = player.getMainHandItem();
            var off = player.getOffhandItem();
            boolean builds = main.getItem() instanceof BlockItem || off.getItem() instanceof BlockItem
                    || WhaleDeck.worksOnBlocks(main) || WhaleDeck.worksOnBlocks(off);
            boolean sneaksPast = player.isShiftKeyDown() && !(main.isEmpty() && off.isEmpty());
            // Anything else in hand (food, a bow) is used as if the deck weren't there.
            if (!builds && (sneaksPast || !WhaleDeck.usable(struck, AgarthaBlocks.WHALE_HELM.get()))) return;
            // Both hands are the server's to try, and this is asked once for each.
            if (event.getHand() != InteractionHand.MAIN_HAND) {
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
        }
        ClientPacketDistributor.sendToServer(new WhaleDeckActionPayload(aim.whale().getId(), event.isAttack(), hit.cell(), hit.face(), hit.location()));
        event.setSwingHand(true);
        event.setCanceled(true);
    }
}
