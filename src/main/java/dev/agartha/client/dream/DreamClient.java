package dev.agartha.client.dream;

import dev.agartha.Agartha;
import dev.agartha.client.quest.JournalScreen;
import dev.agartha.network.DreamChoicePayload;
import dev.agartha.network.DreamStatePayload;
import dev.agartha.registry.AgarthaSounds;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.material.FogType;
import dev.agartha.compat.Input;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/** Client presentation only. All progression, consent and exposure rules remain on the server. */
public final class DreamClient {
    private static final UUID NO_SESSION = new UUID(0, 0);
    private static final ResourceLocation ASTRAL = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha_astral_real");
    private static DreamStatePayload snapshot;
    private static int elapsed;
    private static boolean requestedStatus;
    private static boolean dreamLevelSeen;
    private static boolean entryBlackout;
    private static boolean readySent;
    private static int arenaFrames;
    private static ClientPacketListener entryConnection;

    private DreamClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(DreamClient::registerLayers);
        modBus.addListener(DreamMirrorRenderer::register);
        NeoForge.EVENT_BUS.addListener(DreamClient::tick);
        NeoForge.EVENT_BUS.addListener(DreamClient::playSound);
        NeoForge.EVENT_BUS.addListener(DreamClient::guardianBossBar);
        NeoForge.EVENT_BUS.addListener(DreamClient::arenaFrame);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent.class,event->{
            if(noFireOverlay() && event.getOverlayType()==net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent.OverlayType.FIRE)
                event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(DreamClient::journalAccess);
        NeoForge.EVENT_BUS.addListener(DreamBubbleRenderer::render);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DreamClient::fog);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DreamClient::fogColor);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DreamClient::camera);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DreamClient::turn);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DreamClient::screenBlackout);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DreamClient::movement);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> reset());
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dream_overlay"), DreamHud::overlay);
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dream_status"), DreamHud::status);
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dream_blackout"),
                (graphics, delta) -> drawBlackout(graphics));
    }

    static String token(String text) { return text.toLowerCase(Locale.ROOT); }
    static DreamStatePayload snapshot() { return snapshot; }
    public static boolean visualEffectsEnabled() { return snapshot==null || snapshot.visualEffects(); }
    static int stateTicks() { return snapshot == null ? 0 : Math.max(0, snapshot.ticks() + elapsed); }
    static boolean inAstral() {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().location().equals(ASTRAL);
    }
    /** Water in the astral dimension only exists in the water dream, where it is drawn as full cubes. */
    public static boolean flatDreamWater() { return inAstral(); }
    /** The Guardian fight's world light: sky and ambient light almost off, block light dimmed. */
    /** Cached each client tick: particles and the lightmap ask for it many times per frame. */
    private static volatile boolean darkGuardianWorld;
    public static boolean darkGuardianWorld() { return darkGuardianWorld; }
    private static boolean computeDarkGuardianWorld() {
        return snapshot != null && inAstral() && token(snapshot.stage()).equals("guardian")
                && !token(snapshot.state()).equals("result");
    }
    /** The water dream is on screen (intro or running), so its bubble shells are drawn. */
    static boolean waterDreamVisible() {
        if (snapshot == null || !inAstral() || !token(snapshot.stage()).equals("water")) return false;
        String state = token(snapshot.state());
        return state.equals("intro") || state.equals("running");
    }
    /** In the water dream's arena but not yet running: loading, or the intro. */
    static boolean waterEntryLocked() {
        return waterEntryLocked(snapshot == null ? "" : token(snapshot.stage()),
                snapshot == null ? "" : token(snapshot.state()), inAstral());
    }
    static boolean waterEntryLocked(String stage, String state, boolean astral) {
        return astral && stage.equals("water") && !state.equals("running") && !state.equals("result")
                && !state.equals("closed") && !state.isEmpty();
    }
    static boolean trialIntro() {
        return snapshot != null && token(snapshot.state()).equals("intro")
                && !token(snapshot.stage()).equals("guardian") && inAstral();
    }
    private static boolean noFireOverlay() {
        return active() && inAstral() && (token(snapshot.stage()).equals("fire") || token(snapshot.stage()).equals("guardian"));
    }
    static boolean consent(DreamStatePayload p) { return token(p.state()).equals("offer"); }
    static boolean faction(DreamStatePayload p) {
        String state = token(p.state());
        return state.equals("faction") || (state.equals("status") && p.victory() && p.faction().isBlank());
    }
    static boolean active() {
        if (snapshot == null) return false;
        String state = token(snapshot.state());
        return state.equals("intro") || state.equals("running");
    }
    /** The running Guardian's texture phase (1–4) from the server's dream state, or 0. */
    public static int guardianVisualPhase() {
        if (snapshot == null || !inAstral() || !token(snapshot.state()).equals("running")
                || !token(snapshot.stage()).equals("guardian")) return 0;
        int phase = snapshot.phase();
        return phase >= 1 && phase <= 4 ? phase : 0;
    }

    public static boolean glyphWheelAllowed() {
        if(!inAstral()) return true;
        return snapshot!=null && glyphWheelAllowed(true,token(snapshot.stage()),token(snapshot.state()));
    }
    static boolean glyphWheelAllowed(boolean inAstral,String stage,String state) {
        return !inAstral || (("guardian".equals(stage) || dev.agartha.boss.DreamLessons.isLesson(stage)) && "running".equals(state));
    }

    /** In a running lesson dream, the glyphs it lends (by id path): the wheel shows only these. Null otherwise. */
    public static java.util.Set<String> lessonGlyphs() {
        if (snapshot == null || !inAstral() || !token(snapshot.state()).equals("running")) return null;
        return dev.agartha.boss.DreamLessons.of(token(snapshot.stage())).map(l -> {
            java.util.Set<String> ids = new java.util.HashSet<>(l.effects());
            ids.addAll(l.forms());
            return (java.util.Set<String>) ids;
        }).orElse(null);
    }

    /** The Hollow's and the Keeper's lesson labyrinths are pitch black (cached each client tick). */
    private static volatile boolean darkLessonWorld;
    public static boolean darkLessonWorld() { return darkLessonWorld; }
    public static boolean hollowLessonWorld() {
        return darkLessonWorld && snapshot != null
                && (token(snapshot.stage()).equals("lesson_hollow")
                    || token(snapshot.stage()).equals("lesson_hollow_step"));
    }
    /** Whether the client is in the Astral level for a dark lesson (any state, so it already holds
     *  when the level changes on entry): shader packs then draw it with their Overworld program. */
    public static boolean darkLessonLevel() {
        return snapshot != null && inAstral() && darkLesson(token(snapshot.stage()));
    }
    static boolean darkLesson(String stage) {
        return stage.equals("lesson_hollow") || stage.equals("lesson_hollow_step") || stage.equals("lesson_keeper");
    }
    private static boolean computeDarkLessonWorld() {
        if (snapshot == null || !inAstral() || !darkLesson(token(snapshot.stage()))) return false;
        String state = token(snapshot.state());
        return state.equals("intro") || state.equals("running");
    }

    static boolean hudVisible() {
        return snapshot != null && (active() || token(snapshot.state()).equals("preparing")
                || token(snapshot.state()).equals("result"));
    }

    /** Registered in AgarthaNetwork (1.21.1 has no client-side payload registration event). */
    public static void receive(DreamStatePayload payload) {
        boolean newSession = snapshot == null || !snapshot.session().equals(payload.session());
        if (newSession) dreamLevelSeen = false;
        boolean newOffer = consent(payload) && (newSession || !consent(snapshot));
        // A late ten-tick update must not rewind the turn between rendered frames.
        int carry = !newSession && token(payload.state()).equals("intro") && token(snapshot.state()).equals("intro")
                ? Math.max(0, stateTicks() - payload.ticks()) : 0;
        snapshot = payload;
        elapsed = carry;
        Minecraft mc = Minecraft.getInstance();
        if (newOffer && mc.player != null && mc.level != null) {
            mc.level.playLocalSound(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                    AgarthaSounds.DREAM_OFFER.get(), SoundSource.AMBIENT, 0.5F, 0.85F, false);
        }
        boolean openStatus = requestedStatus;
        requestedStatus = false;
        String state = token(payload.state());
        if (state.equals("preparing")) {
            entryBlackout = true;
            if (entryConnection == null) entryConnection = mc.getConnection();
        }
        else if (!state.equals("intro") && !state.equals("running")) endBlackout();
        if (entryBlackout) {
            if (mc.screen == null || mc.screen instanceof DreamScreen) mc.setScreen(new DreamTransitionScreen());
            return;
        }
        if (token(payload.state()).equals("closed")) {
            if (mc.screen instanceof DreamScreen) mc.setScreen(null);
            return;
        }
        // Preparing, play and the timed result never require a manual screen dismissal.
        if (hudVisible()) {
            if (mc.screen instanceof DreamScreen) mc.setScreen(null);
            return;
        }
        if (mc.screen instanceof DreamScreen screen) screen.update(payload);
        else if (consent(payload) || faction(payload) || token(payload.state()).equals("status") || openStatus)
            mc.setScreen(new DreamScreen(payload, mc.screen instanceof JournalScreen ? mc.screen : null));
    }

    /** Requests a fresh server snapshot, also reopening an unfinished faction choice. */
    public static void openStatus() {
        if (Minecraft.getInstance().getConnection() == null) return;
        requestedStatus = true;
        send(6);
    }

    static void send(int choice) {
        var mc = Minecraft.getInstance();
        if (mc.getConnection() == null) { reset(); return; }
        if (choice == 1 && snapshot != null && consent(snapshot)) {
            entryBlackout = true;
            entryConnection = mc.getConnection();
            dreamLevelSeen = false;
            // Cover the very next frame, before the server can acknowledge acceptance.
            Minecraft.getInstance().setScreen(new DreamTransitionScreen());
        } else if (choice == 0) endBlackout();
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new DreamChoicePayload(snapshot == null ? NO_SESSION : snapshot.session(), choice));
    }

    static boolean blackedOut() { return entryBlackout; }

    static void drawBlackout(GuiGraphics graphics) {
        if (!entryBlackout) return;
        // Above everything drawn so far (26.1: a new GUI stratum).
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 2000);
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xFF000000);
        graphics.pose().popPose();
    }

    private static void screenBlackout(ScreenEvent.Render.Post event) {
        // The above-all HUD layer does not cover vanilla's dimension-loading screen or hidden HUDs.
        drawBlackout(event.getGuiGraphics());
    }

    private static void arenaFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        if (!entryBlackout || readySent || snapshot == null || !token(snapshot.state()).equals("preparing")
                || !inAstral()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen instanceof LevelLoadingScreen || mc.getOverlay() != null
                || !mc.level.hasChunkAt(mc.player.blockPosition())) return;
        // The Guardian stands on invisible barriers and may have no visible terrain.
        if (!token(snapshot.stage()).equals("guardian") && mc.levelRenderer.countRenderedSections() == 0) return;
        if (++arenaFrames < 3) return;
        readySent = true;
        send(7);
    }

    private static void endBlackout() {
        arenaFrames = 0;
        readySent = false;
        entryBlackout = false;
        entryConnection = null;
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof DreamTransitionScreen) mc.setScreen(null);
    }

    private static void reset() {
        endBlackout();
        snapshot = null;
        elapsed = 0;
        requestedStatus = false;
        dreamLevelSeen = false;
        sentInput = null;
    }

    private static void tick(ClientTickEvent.Post event) {
        darkGuardianWorld = computeDarkGuardianWorld();
        darkLessonWorld = computeDarkLessonWorld();
        Minecraft mc = Minecraft.getInstance();
        boolean connected = mc.getConnection() != null || (entryBlackout && entryConnection != null
                && entryConnection.getConnection().isConnected());
        if (!connected) {
            reset();
        } else if (mc.player == null || mc.level == null) {
            // The player/level can briefly disappear while the live connection changes dimension.
            if (!entryBlackout) reset();
        } else if (snapshot != null) {
            boolean astral = mc.level.dimension().location().equals(ASTRAL);
            // The Guardian fight lets you swap gear and eat; the trials keep the inventory closed.
            if (astral && !token(snapshot.stage()).equals("guardian") && (mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                    || mc.screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen))
                mc.setScreen(null);
            if (astral) dreamLevelSeen = true;
            if (entryBlackout && astral && active() && !(mc.screen instanceof LevelLoadingScreen)) endBlackout();
            // Intro can arrive just before the dimension packet. Results intentionally persist at home.
            if (!entryBlackout && active() && !astral && (dreamLevelSeen || token(snapshot.state()).equals("running") || elapsed >= 20)) {
                snapshot = null;
                elapsed = 0;
                requestedStatus = false;
                dreamLevelSeen = false;
            } else if (!mc.isPaused()) {
                elapsed++;
                if(hudVisible() && astral) mc.getSoundManager().stop(null,SoundSource.MUSIC);
                if(noFireOverlay()) { mc.player.clearFire(); mc.player.setSharedFlagOnFire(false); }
                if (trialIntro()) holdIntroLook(0);
                stopMirrorSprint();
            }
        }
    }

    private static void playSound(PlaySoundEvent event) {
        if(active() && inAstral() && token(snapshot.stage()).equals("guardian")
                && isGuardianHurtSound(event.getOriginalSound().getLocation())) {
            event.setSound(null);
            return;
        }
        if(shouldMuteDreamMusic(hudVisible(),inAstral(),event.getOriginalSound().getSource()))
            event.setSound(null);
    }

    static boolean isGuardianHurtSound(ResourceLocation sound) {
        return sound.getNamespace().equals("minecraft") && sound.getPath().startsWith("entity.iron_golem.");
    }

    static final Component GUARDIAN_BAR_TITLE=Component.literal("Guardian of the Threshold");
    private static void guardianBossBar(net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress event) {
        if(!active() || !inAstral() || !token(snapshot.stage()).equals("guardian")
                || !event.getBossEvent().getName().getString().startsWith("Guardian of the Threshold")) return;
        var graphics=event.getGuiGraphics();
        int x=event.getX(), y=event.getY();
        graphics.blitSprite(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID,"boss_bar/guardian_background"),
                182,5,0,0,x,y,182,5);
        int width=net.minecraft.util.Mth.lerpDiscrete(event.getBossEvent().getProgress(),0,182);
        if(width>0) graphics.blitSprite(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID,"boss_bar/guardian_progress"),
                182,5,0,0,x,y,width,5);
        // Cancelling skips vanilla's title too, so draw it above the bar as vanilla does.
        graphics.drawCenteredString(Minecraft.getInstance().font,GUARDIAN_BAR_TITLE,x+91,y-9,0xFFFFFFFF);
        event.setCanceled(true);
    }

    static boolean shouldMuteDreamMusic(boolean dreamSession,boolean astral,SoundSource source) {
        return dreamSession && astral && source==SoundSource.MUSIC;
    }

    private static float introYaw(float partialTick) {
        return dev.agartha.boss.DreamArena.introYaw(token(snapshot.stage()), stateTicks() + partialTick);
    }

    private static void holdIntroLook(float partialTick) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        float yaw = introYaw(partialTick);
        player.setYRot(yaw);
        player.setXRot(0);
        player.yRotO = yaw;
        player.xRotO = 0;
        player.yHeadRot = player.yHeadRotO = yaw;
        player.yBodyRot = player.yBodyRotO = yaw;
    }

    private static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (!trialIntro()) return;
        float partialTick = (float) event.getPartialTick();
        holdIntroLook(partialTick);
        event.setYaw(introYaw(partialTick));
        event.setPitch(0);
        event.setRoll(0);
    }

    private static void turn(CalculatePlayerTurnEvent event) {
        if (!trialIntro()) return;
        // Vanilla's multiplier is (sensitivity * 0.6 + 0.2)^3; zero it for this event only.
        event.setMouseSensitivity(-((double) 0.2F) / 0.6F);
        event.setCinematicCameraEnabled(false);
    }

    private static boolean mirrorRunning() {
        return snapshot != null && token(snapshot.state()).equals("running")
                && token(snapshot.stage()).equals("mirror") && inAstral();
    }

    private static void stopMirrorSprint() {
        boolean water=active() && inAstral() && token(snapshot.stage()).equals("water");
        if (!mirrorRunning() && !water) return;
        var mc = Minecraft.getInstance();
        mc.options.keySprint.setDown(false);
        mc.player.setSprinting(false);
        if(!water) {
            mc.options.keyShift.setDown(false);
            mc.player.setShiftKeyDown(false);
        }
    }

    private static void movement(MovementInputUpdateEvent event) {
        boolean water=active() && inAstral() && token(snapshot.stage()).equals("water");
        Minecraft mc = Minecraft.getInstance();
        if (!inAstral() || event.getEntity() != mc.player) return;
        net.minecraft.client.player.Input input = event.getInput();
        if (waterEntryLocked()) {
            // The water entry holds the player in place: no swimming from the teleport until the
            // intro ends. Loading is not an active state, so this does not depend on active().
            input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
            input.forwardImpulse = input.leftImpulse = 0;
            mc.options.keySprint.setDown(false);
            stopMirrorSprint();
            sendInput(Input.EMPTY);
            return;
        }
        boolean sprintAllowed = active() && !token(snapshot.stage()).equals("mirror") && !water;
        if (!water) input.shiftKeyDown = false;
        if (!sprintAllowed) mc.options.keySprint.setDown(false);
        stopMirrorSprint();
        sendInput(new Input(input.up, input.down, input.left, input.right, input.jumping, input.shiftKeyDown,
            sprintAllowed && (mc.options.keySprint.isDown() || mc.player.isSprinting())));
    }

    private static Input sentInput;

    /** 1.21.1 servers do not see a walking player's keys; the dream trials read them (Input.last). */
    private static void sendInput(Input input) {
        if (input.equals(sentInput)) return;
        sentInput = input;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.agartha.network.DreamInputPayload(input.bits()));
    }

    private static void journalAccess(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof JournalScreen screen)) return;
        event.addListener(Button.builder(Component.literal("Dream status"), button -> openStatus())
                .bounds(Math.max(2, screen.width - 112), Math.max(2, screen.height - 24), 108, 20).build());
    }

    private static void fog(ViewportEvent.RenderFog event) {
        // 1.21.1: air is FogType.NONE (26.1 ATMOSPHERIC), the sky has its own FOG_SKY pass (26.1
        // skyEnd), and plane overrides only apply when the event is cancelled.
        boolean sky = event.getMode() == net.minecraft.client.renderer.FogRenderer.FogMode.FOG_SKY;
        if (event.getType() != FogType.NONE && event.getType() != FogType.WATER) return;
        if (darkGuardianWorld()) {
            if (sky) return;
            // The darkness comes from the light, not the fog: the Guardian stays visible across the whole arena.
            event.setNearPlaneDistance(GUARDIAN_FOG_START);
            event.setFarPlaneDistance(GUARDIAN_FOG_END);
            event.setCanceled(true);
            return;
        }
        float range = dreamFogEnd();
        if (range <= 0F) return;
        String stage = token(snapshot.stage());
        if (sky && !stage.equals("mirror") && !stage.equals("guardian")) return;
        event.setNearPlaneDistance(stage.equals("mirror") ? 0.5F : 0F);
        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), range));
        event.setCanceled(true);
    }

    /**
     * Where the dream's fog closes in, in blocks, or 0 when the dream adds no fog. Shader packs
     * ignore vanilla fog, so they are given the same distance (see ShaderDreamFog).
     */
    public static float dreamFogEnd() {
        if (darkGuardianWorld()) return GUARDIAN_FOG_END;
        if (!active() || !inAstral() || !visualEffectsEnabled()) return 0F;
        return switch (token(snapshot.stage())) {
            case "mirror" -> mirrorFogRange(snapshot.phase());
            case "fire" -> token(snapshot.state()).equals("running") ? 12F + DreamHud.runFraction() * 28F : 48F;
            case "water" -> 28F - DreamHud.exposure() * 18F;
            case "guardian" -> 22F;
            default -> 0F;
        };
    }

    /**
     * The fog distance given to shader packs. Packs light the Astral realm with their bright purple
     * End lighting, and only a strong Darkness uniform holds it back. The Mirror's first stretch
     * (48 blocks of vanilla fog) was too weak for that, so packs get the corridor's closer fog there;
     * the first mirror (24.5 blocks in) comes out of it as you walk up, like the later mirrors do.
     */
    public static float shaderFogEnd() {
        float end = dreamFogEnd();
        return mirrorStage() && snapshot.phase() <= 0 ? Math.min(end, SHADER_MIRROR_FIRST_FOG) : end;
    }

    /** Darkness light factor for shader packs: blacks out the Hollow lesson labyrinths. */
    public static float shaderLightDim() {
        if (hollowLessonWorld()) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            return player != null && player.hasEffect(dev.agartha.registry.AgarthaMagic.SHADOWSIGHT) ? .5F : 1F;
        }
        // The mirror trial is no longer dimmed before the first mirror: with its black sky the
        // corridor is dark enough, and dimming also hid the reflections in the walls.
        return 0F;
    }

    /** Same fog as after the first mirror (17 blocks), where packs already look right. */
    static final float SHADER_MIRROR_FIRST_FOG = 17F;

    private static boolean mirrorStage() {
        return active() && inAstral() && token(snapshot.stage()).equals("mirror");
    }

    /** No sky in the Guardian fight or the mirror trial: the background is pitch black. */
    public static boolean blackDreamSky() {
        return darkGuardianWorld() || (snapshot != null && inAstral() && token(snapshot.stage()).equals("mirror")
                && !token(snapshot.state()).equals("result"));
    }

    /** The dream's fog colour (0..1 RGB), or null when the dream adds no fog. */
    public static float[] dreamFogColor() {
        // Pure black, also with dream effects off: the sky is not drawn, so the background is this fog color.
        if (blackDreamSky() || darkLessonWorld()) return new float[] {0F, 0F, 0F};
        if (!active() || !inAstral() || !visualEffectsEnabled()) return null;
        return switch (token(snapshot.stage())) {
            case "fire" -> new float[] {0.16F, 0.09F, 0.055F};
            case "water" -> new float[] {0.035F, 0.11F, 0.18F};
            case "guardian" -> new float[] {0.14F, 0.12F, 0.19F};
            default -> null;
        };
    }

    /** Longest particle life in the Guardian fight: past attacks clear quickly (falling water still lands). */
    public static final int GUARDIAN_PARTICLE_LIFETIME = 24;
    public static int guardianParticleLifetime(int lifetime) { return Math.min(lifetime, GUARDIAN_PARTICLE_LIFETIME); }

    /** The arena is 64 blocks across, so its far side stays clear of the black fog. */
    static final float GUARDIAN_FOG_START=40F, GUARDIAN_FOG_END=80F;
    static float mirrorFogRange(int phase) { return switch(Math.clamp(phase,0,2)) {case 0->48F;case 1->17F;default->10F;}; }

    private static void fogColor(ViewportEvent.ComputeFogColor event) {
        float[] color = dreamFogColor();
        if (color == null) return;
        event.setRed(color[0]); event.setGreen(color[1]); event.setBlue(color[2]);
    }
}
