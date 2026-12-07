package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.network.CrossingStartedPayload;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.world.PolarMawFeature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.progress.ChunkLoadStatusView;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.lwjgl.glfw.GLFW;

public final class CrossingAnimation {
    private static final class WarmupChunkStatusView implements ChunkLoadStatusView {
        private final int radius;
        private ChunkPos center = ChunkPos.ZERO;
        private final java.util.Set<Long> completed = java.util.concurrent.ConcurrentHashMap.newKeySet();

        private WarmupChunkStatusView(int radius, int centerChunkX, int centerChunkZ) {
            this.radius = radius;
            this.center = new ChunkPos(centerChunkX, centerChunkZ);
        }

        private void setCompleted(java.util.List<Long> chunks) {
            completed.clear();
            completed.addAll(chunks);
        }

        @Override
        public void moveTo(ResourceKey<Level> dimension, ChunkPos chunkPos) {
            center = chunkPos;
        }

        @Override
        public ChunkStatus get(int chunkX, int chunkZ) {
            long packed = ((long) chunkX << 32) | (chunkZ & 0xffffffffL);
            return completed.contains(packed) ? ChunkStatus.FULL : ChunkStatus.EMPTY;
        }

        @Override
        public int radius() {
            return radius;
        }
    }

    private static final Identifier MIST_TEXTURE =
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/environment/threshold_mist.png");
    private static final int TEXTURE_SIZE = 1024;
    private static final int MAW_FALL_DECELERATION_TICKS = 24;
    private static final float MAW_LOOK_UP_PITCH = -90.0F;
    private static final float MAW_LOOK_DOWN_PITCH = 90.0F;
    private static long startedAt;
    private static int durationTicks;
    private static boolean firstCrossing;
    private static boolean returning;
    private static boolean mawCrossing;
    private static int phase;
    private static int activeSession;
    private static boolean arrived;
    private static float originalCameraPitch;
    private static LevelLoadingScreen loadingScreen;
    private static LevelLoadTracker levelLoadTracker;
    private static WarmupChunkStatusView warmupStatusView;
    private static String targetDimension = "";
    private static float initialFallSpeed;
    private static boolean clientGravityCaptured;
    private static boolean originalClientNoGravity;
    private static boolean thresholdSoundPlayed;
    private static boolean turningSoundPlayed;
    private static ClientLevel cachedMawTopLevel;
    private static int cachedMawTopTick = Integer.MIN_VALUE;
    private static BlockPos cachedMawTopPlayerPosition;
    private static MawTop cachedMawTop;
    private static ClientLevel particleLevel;
    private static boolean particlesStopped = true;

    private CrossingAnimation() {
    }

    public static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(CrossingStartedPayload.TYPE, (payload, context) -> onPayload(payload));
        event.register(dev.agartha.network.LeylineStatePayload.TYPE, (payload, context) -> LeylineClearing.onPayload(payload));
    }

    public static void onPayload(CrossingStartedPayload payload) {
        switch (payload.lifecycle()) {
            case CrossingStartedPayload.LIFECYCLE_START -> onStart(payload);
            case CrossingStartedPayload.LIFECYCLE_PREPARE -> onPrepare(payload);
            case CrossingStartedPayload.LIFECYCLE_PROGRESS -> onProgress(payload);
            case CrossingStartedPayload.LIFECYCLE_ARRIVE -> onArrive(payload);
            case CrossingStartedPayload.LIFECYCLE_CANCEL -> onCancel(payload);
            default -> {
            }
        }
    }

    private static void onStart(CrossingStartedPayload payload) {
        if (payload.session() < activeSession) return;
        if (payload.session() != activeSession) {
            // A new crossing supersedes any in-flight loading bundle from a prior session.
            closeLoadingScreen();
            stopAnimation();
            particleLevel = Minecraft.getInstance().level;
            particlesStopped = false;
        }
        activeSession = payload.session();
        arrived = false;
        boolean captureCameraPitch = payload.mawCrossing()
                && (!mawCrossing || payload.phase() == CrossingStartedPayload.PHASE_MAW_DESCENT);
        if (captureCameraPitch && Minecraft.getInstance().player != null) {
            originalCameraPitch = Minecraft.getInstance().player.getXRot();
        }
        startedAt = Util.getMillis();
        durationTicks = Math.max(1, payload.durationTicks());
        firstCrossing = payload.firstCrossing();
        returning = payload.returning();
        mawCrossing = payload.mawCrossing();
        phase = payload.phase();
        targetDimension = payload.targetDimension();
        initialFallSpeed = payload.initialFallSpeed();
        originalClientNoGravity = payload.originalNoGravity();
        clientGravityCaptured = payload.mawCrossing();
        thresholdSoundPlayed = false;
        turningSoundPlayed = false;
    }

    private static void onPrepare(CrossingStartedPayload payload) {
        if (payload.session() < activeSession) {
            return;
        }
        if (payload.session() > activeSession) {
            closeLoadingScreen();
            activeSession = payload.session();
        }
        if (loadingScreen != null) {
            return;
        }
        warmupStatusView = new WarmupChunkStatusView(
                2, payload.centerChunkX(), payload.centerChunkZ());
        levelLoadTracker = new LevelLoadTracker(LevelLoadTracker.LEVEL_LOAD_CLOSE_DELAY_MS);
        levelLoadTracker.setServerChunkStatusView(warmupStatusView);
        levelLoadTracker.updateFocus(
                focusDimension(payload),
                new ChunkPos(payload.centerChunkX(), payload.centerChunkZ())
        );
        levelLoadTracker.start(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, Math.max(1, payload.totalChunks()));
        loadingScreen = new LevelLoadingScreen(levelLoadTracker, LevelLoadingScreen.Reason.OTHER);
        Minecraft.getInstance().gui.setScreen(loadingScreen);
    }

    private static void onProgress(CrossingStartedPayload payload) {
        if (payload.session() != activeSession || loadingScreen == null) {
            return;
        }
        int total = Math.max(1, payload.totalChunks());
        int completed = Math.clamp(payload.completedChunks().size(), 0, total);
        if (warmupStatusView != null) {
            warmupStatusView.setCompleted(payload.completedChunks());
        }
        levelLoadTracker.update(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, completed, total);
        loadingScreen.update(levelLoadTracker, LevelLoadingScreen.Reason.OTHER);
    }

    private static void onArrive(CrossingStartedPayload payload) {
        if (payload.session() != activeSession) {
            return;
        }
        closeLoadingScreen();
        particlesStopped = true;
        if (payload.mawCrossing()) {
            activeSession = payload.session();
            arrived = false;
            startedAt = Util.getMillis();
            durationTicks = Math.max(1, payload.durationTicks());
            mawCrossing = true;
            phase = payload.phase();
            targetDimension = payload.targetDimension();
            originalClientNoGravity = payload.originalNoGravity();
            clientGravityCaptured = true;
        } else {
            stopAnimation();
        }
    }

    private static void onCancel(CrossingStartedPayload payload) {
        if (payload.session() != activeSession) {
            return;
        }
        closeLoadingScreen();
        stopAnimation();
    }

    private static void stopAnimation() {
        arrived = true;
        startedAt = 0L;
        particlesStopped = true;
        particleLevel = null;
        if (clientGravityCaptured && Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.setNoGravity(originalClientNoGravity);
        }
        clientGravityCaptured = false;
        mawCrossing = false;
        phase = CrossingStartedPayload.PHASE_STANDARD;
        targetDimension = "";
        initialFallSpeed = 0.0F;
    }

    public static int particleSession() { return activeSession; }

    public static boolean shouldEmitParticles(int session, ClientLevel level) {
        return session == activeSession && !particlesStopped && isActive()
                && phase != CrossingStartedPayload.PHASE_MAW_ARRIVAL
                && level == particleLevel && Minecraft.getInstance().level == particleLevel;
    }

    public static void tickLifecycle() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            closeLoadingScreen();
            stopAnimation();
            activeSession = 0;
            return;
        }
        if (particleLevel != null && minecraft.level != particleLevel) {
            // A world switch is terminal for source-world effects even if ARRIVE
            // is delayed. Arrival camera movement is a separate, bounded phase.
            particlesStopped = true;
            particleLevel = null;
            if (phase != CrossingStartedPayload.PHASE_MAW_ARRIVAL) {
                closeLoadingScreen();
                stopAnimation();
            }
        }
    }

    private static void closeLoadingScreen() {
        if (levelLoadTracker != null) {
            levelLoadTracker.finish(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (loadingScreen != null && minecraft.gui.screen() == loadingScreen) {
            minecraft.gui.setScreen(null);
        }
        loadingScreen = null;
        levelLoadTracker = null;
        warmupStatusView = null;
    }

    private static ResourceKey<Level> focusDimension(CrossingStartedPayload payload) {
        Identifier identifier = Identifier.tryParse(payload.targetDimension().isEmpty()
                ? targetDimension : payload.targetDimension());
        if (identifier != null) {
            return ResourceKey.create(Registries.DIMENSION, identifier);
        }
        ClientLevel level = Minecraft.getInstance().level;
        return level != null ? level.dimension() : Level.OVERWORLD;
    }

    public static boolean isActive() {
        if (startedAt <= 0L || arrived) {
            return false;
        }
        if (mawCrossing) {
            // Descent/turn await the server's next phase, including asynchronous
            // warmup. Only arrival is timed; do not restore gravity mid-warmup.
            return phase == CrossingStartedPayload.PHASE_MAW_DESCENT
                    || phase == CrossingStartedPayload.PHASE_MAW_TURN || progress() < 1.0F;
        }
        return true;
    }

    public static float progress() {
        if (startedAt <= 0L || durationTicks <= 0) {
            return 1.0F;
        }
        return Math.min(1.0F, (Util.getMillis() - startedAt) / (durationTicks * 50.0F));
    }

    public static float fogStrength() {
        if (mawCrossing && phase != CrossingStartedPayload.PHASE_STANDARD) {
            return 0.0F;
        }
        float progress = progress();
        return Math.max(0.0F, Math.min(1.0F, Math.min(progress * 5.0F, (1.0F - progress) * 5.0F)));
    }

    public static boolean isMawCrossing() {
        return mawCrossing;
    }

    public static void renderOverlay(RenderGuiEvent.Pre event) {
        if (!AgarthaConfig.crossingEffects() || !isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float motionScale = minecraft.options.screenEffectScale().get().floatValue();
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        float progress = progress();
        if (motionScale > 0.0F) {
            float alpha = Math.min(0.68F, fogStrength() * 0.68F) * motionScale;
            if (firstCrossing && progress > 0.2F && progress < 0.75F) {
                alpha = Math.max(alpha, 0.24F * motionScale);
            }
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    MIST_TEXTURE,
                    0,
                    0,
                    0.0F,
                    0.0F,
                    graphics.guiWidth(),
                    graphics.guiHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE,
                    ARGB.white(alpha)
            );
        }
        if ((!firstCrossing || returning) && motionScale > 0.0F) {
            graphics.centeredText(
                    minecraft.font,
                    Component.translatable("agartha.crossing.skip"),
                    graphics.guiWidth() / 2,
                    graphics.guiHeight() - 42,
                    ARGB.white(0.9F * motionScale)
            );
        }
        float barrierStrength = flipBarrierStrength();
        if (barrierStrength > 0.0F) {
            renderFlipBarrier(graphics, barrierStrength);
        }
    }

    private static void renderFlipBarrier(GuiGraphicsExtractor graphics, float strength) {
        float opacity = strength * 0.56F;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.fill(0, 0, width, height, ARGB.colorFromFloat(opacity, 0.025F, 0.035F, 0.08F));
    }

    private static float flipBarrierStrength() {
        if (!mawCrossing) {
            return 0.0F;
        }
        if (phase == CrossingStartedPayload.PHASE_MAW_TURN) {
            return 1.0F - smoothstep(0.10F, 0.30F, progress());
        }
        if (phase == CrossingStartedPayload.PHASE_MAW_ARRIVAL) {
            return 1.0F - smoothstep(0.0F, 0.20F, progress());
        }
        if (phase == CrossingStartedPayload.PHASE_MAW_DESCENT) {
            return 0.0F;
        }
        float transferProgress = firstCrossing ? 200.0F / 280.0F : returning ? 52.0F / 100.0F : 78.0F / 120.0F;
        return 1.0F - smoothstep(0.0F, 0.06F, Math.abs(progress() - transferProgress));
    }

    public static void onKey(InputEvent.Key event) {
        if (isActive()
                && !mawCrossing
                && (!firstCrossing || returning)
                && event.getAction() == GLFW.GLFW_PRESS
                && event.getKey() == GLFW.GLFW_KEY_SPACE
                && Minecraft.getInstance().gui.screen() == null) {
            startedAt = Util.getMillis() - durationTicks * 50L;
        }
    }

    public static void updateMawMovementInput(MovementInputUpdateEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (!isActive() || !mawCrossing || player == null || event.getEntity() != player) {
            return;
        }

        player.setNoGravity(true);

        var clientInput = event.getInput();
        Input input = clientInput.keyPresses;
        clientInput.keyPresses = new Input(
                input.forward(),
                input.backward(),
                input.left(),
                input.right(),
                false,
                false,
                input.sprint()
        );

        Vec3 velocity = player.getDeltaMovement();
        if (phase == CrossingStartedPayload.PHASE_MAW_DESCENT) {
            player.setDeltaMovement(velocity.x, -initialFallSpeed, velocity.z);
            return;
        }

        double elapsedTicks = (Util.getMillis() - startedAt) / 50.0;
        double decelerationProgress = Math.clamp(elapsedTicks / MAW_FALL_DECELERATION_TICKS, 0.0, 1.0);
        double easedDeceleration =
                decelerationProgress * decelerationProgress * (3.0 - 2.0 * decelerationProgress);
        player.setDeltaMovement(
                velocity.x,
                -initialFallSpeed * (1.0 - easedDeceleration),
                velocity.z
        );
    }

    public static void adjustCamera(ViewportEvent.ComputeCameraAngles event) {
        if (!AgarthaConfig.crossingEffects() || !isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float motionScale = minecraft.options.screenEffectScale().get().floatValue();
        if (motionScale <= 0.0F) {
            return;
        }

        float progress = progress();
        if (mawCrossing) {
            switch (phase) {
                case CrossingStartedPayload.PHASE_MAW_DESCENT -> {
                    float levelOut = smoothstep(0.0F, 0.82F, progress);
                    float targetPitch = MAW_LOOK_UP_PITCH * (1.0F - levelOut);
                    event.setPitch(event.getPitch() * (1.0F - motionScale)
                            + targetPitch * motionScale);
                    event.setRoll(event.getRoll()
                            + (float) Math.sin(progress * Math.PI * 4.0) * 12.0F * motionScale);
                    return;
                }
                case CrossingStartedPayload.PHASE_MAW_TURN -> {
                    float turn = smoothstep(0.0F, 0.45F, progress);
                    float lookDown = smoothstep(0.45F, 0.82F, progress);
                    float targetPitch = MAW_LOOK_DOWN_PITCH * lookDown;
                    event.setPitch(event.getPitch() * (1.0F - motionScale)
                            + targetPitch * motionScale);
                    event.setRoll(event.getRoll() + 180.0F * turn * motionScale);
                    return;
                }
                case CrossingStartedPayload.PHASE_MAW_ARRIVAL -> {
                    float turnBack = 1.0F - smoothstep(0.0F, 1.0F, progress);
                    float targetPitch = MAW_LOOK_DOWN_PITCH
                            + (originalCameraPitch - MAW_LOOK_DOWN_PITCH) * progress;
                    event.setPitch(event.getPitch() * (1.0F - motionScale)
                            + targetPitch * motionScale);
                    event.setRoll(event.getRoll() + 180.0F * turnBack * motionScale);
                    return;
                }
                default -> {
                    return;
                }
            }
        }

        float rollStart = firstCrossing ? 8.0F / 14.0F : returning ? 0.32F : 0.42F;
        float rollEnd = firstCrossing ? 10.0F / 14.0F : returning ? 0.48F : 0.62F;
        float releaseStart = firstCrossing ? 12.0F / 14.0F : 0.78F;
        float releaseEnd = returning ? 0.98F : 1.0F;
        float turn = smoothstep(rollStart, rollEnd, progress);
        float release = 1.0F - smoothstep(releaseStart, releaseEnd, progress);
        event.setRoll(event.getRoll() + 180.0F * turn * release * motionScale);
    }

    public static int crossingFogColor() {
        if (phase == CrossingStartedPayload.PHASE_MAW_TURN
                && progress() >= 0.30F
                && !targetDimension.isEmpty()) {
            return targetDimension.equals("agartha:agartha") ? 0x14243F : 0x78A9D0;
        }
        float warmth = smoothstep(returning ? 0.35F : 0.5F, returning ? 0.7F : 0.78F, progress());
        int cool = mawCrossing ? 0x111C2B : 0x58BDB5;
        int warm = mawCrossing ? 0x24182E : 0xD6A36B;
        int red = (int) (((cool >> 16) & 0xFF) * (1.0F - warmth) + ((warm >> 16) & 0xFF) * warmth);
        int green = (int) (((cool >> 8) & 0xFF) * (1.0F - warmth) + ((warm >> 8) & 0xFF) * warmth);
        int blue = (int) ((cool & 0xFF) * (1.0F - warmth) + (warm & 0xFF) * warmth);
        return ARGB.color(red, green, blue);
    }

    public static float mawFogStrength() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Player player = minecraft.player;
        if (level == null || player == null
                || (!level.dimension().equals(Level.OVERWORLD)
                        && !level.dimension().identifier().equals(
                                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
                        ))
                || player.getY() < level.getMinY()
                || player.getY() > level.getMinY() + PolarMawFeature.MAW_FOG_HEIGHT_OFFSET
                || !isNearSeamOpening(level, player.blockPosition())) {
            return 0.0F;
        }
        float depth = (float) (player.getY() - level.getMinY())
                / PolarMawFeature.MAW_FOG_HEIGHT_OFFSET;
        float platformFade = 1.0F - smoothstep(
                PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET - 6.0F,
                PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET,
                depth * PolarMawFeature.MAW_FOG_HEIGHT_OFFSET
        );
        return (1.0F - 0.02F * depth) * platformFade;
    }

    public static boolean isInMawInterior() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Player player = minecraft.player;
        if (level == null || player == null
                || (!level.dimension().equals(Level.OVERWORLD)
                        && !level.dimension().identifier().equals(
                                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
                        ))
                || player.getY() < level.getMinY()
                || !isNearSeamOpening(level, player.blockPosition())) {
            return false;
        }
        MawTop mawTop = nearbyMawTop(level, player);
        double mawCeiling = mawTop == null
                ? level.getMinY() + PolarMawFeature.MAW_FOG_HEIGHT_OFFSET
                : mawTop.surfaceY() + 32.0;
        return player.getY() <= mawCeiling;
    }

    public static int mawFogColor() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimension().equals(Level.OVERWORLD)
                ? 0x09131A
                : 0x100B18;
    }

    public static float mawTopFogStrength() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Player player = minecraft.player;
        if (level == null || player == null
                || (!level.dimension().equals(Level.OVERWORLD)
                        && !level.dimension().identifier().equals(
                                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
                        ))) {
            return 0.0F;
        }

        MawTop mawTop = nearbyMawTop(level, player);
        if (mawTop == null) {
            return 0.0F;
        }

        double dx = player.getX() - (mawTop.centerX() + 0.5);
        double dz = player.getZ() - (mawTop.centerZ() + 0.5);
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        double verticalDistance = Math.abs(player.getY() - (mawTop.surfaceY() + 0.5));
        if (horizontalDistance >= 28.0 || verticalDistance >= 12.0) {
            return 0.0F;
        }
        return (float) ((1.0 - horizontalDistance / 28.0)
                * (1.0 - verticalDistance / 12.0) * 0.45);
    }

    public static int mawTopFogColor() {
        return 0x83B4D3;
    }

    public static void tickPlayer(PlayerTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != event.getEntity() || minecraft.level == null) {
            return;
        }

        if (AgarthaConfig.crossingEffects() && !isInMawInterior()) {
            spawnMawMist(minecraft.level, event.getEntity());
            spawnMawTopGlimmer(minecraft.level, event.getEntity());
        }
        if (!isActive()) {
            stopAnimation();
            return;
        }

        float motionScale = minecraft.options.screenEffectScale().get().floatValue();
        if (AgarthaConfig.crossingEffects() && motionScale > 0.0F
                && shouldEmitParticles(activeSession, minecraft.level) && event.getEntity().tickCount % 4 == 0) {
            var player = event.getEntity();
            for (int i = 0; i < 4; i++) {
                double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
                double radius = 0.7 + player.getRandom().nextDouble() * 1.8;
                minecraft.level.addParticle(
                        i % 2 == 0 ? AgarthaParticles.RUNE.get() : AgarthaParticles.LIGHT_SHAFT_TEAL.get(),
                        player.getX() + Math.cos(angle) * radius,
                        player.getY() + player.getRandom().nextDouble() * 2.0,
                        player.getZ() + Math.sin(angle) * radius,
                        -Math.cos(angle) * 0.015,
                        0.025,
                        -Math.sin(angle) * 0.015
                );
            }
        }

        if (phase == CrossingStartedPayload.PHASE_MAW_DESCENT) {
            return;
        }

        int elapsedTicks = (int) (progress() * durationTicks);
        int thresholdTick = returning ? 24 : firstCrossing ? 60 : 32;
        int turningTick = returning ? 56 : firstCrossing ? 200 : 80;
        if (!thresholdSoundPlayed && elapsedTicks >= thresholdTick) {
            minecraft.level.playLocalSound(
                    event.getEntity().getX(),
                    event.getEntity().getY(),
                    event.getEntity().getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.AMBIENT,
                    0.6F,
                    0.75F,
                    false
            );
            thresholdSoundPlayed = true;
        }
        if (!turningSoundPlayed && elapsedTicks >= turningTick) {
            minecraft.level.playLocalSound(
                    event.getEntity().getX(),
                    event.getEntity().getY(),
                    event.getEntity().getZ(),
                    SoundEvents.PORTAL_TRAVEL,
                    SoundSource.AMBIENT,
                    0.45F,
                    1.2F,
                    false
            );
            turningSoundPlayed = true;
        }
    }

    private static MawTop nearbyMawTop(ClientLevel level, Player player) {
        BlockPos playerPosition = player.blockPosition();
        if (cachedMawTopLevel == level
                && cachedMawTopTick == player.tickCount
                && playerPosition.equals(cachedMawTopPlayerPosition)) {
            return cachedMawTop;
        }

        cachedMawTopLevel = level;
        cachedMawTopTick = player.tickCount;
        cachedMawTopPlayerPosition = playerPosition;
        cachedMawTop = findNearbyMawTop(level, player);
        return cachedMawTop;
    }

    private static MawTop findNearbyMawTop(ClientLevel level, Player player) {
        BlockPos playerPosition = player.blockPosition();
        int playerChunkX = playerPosition.getX() >> 4;
        int playerChunkZ = playerPosition.getZ() >> 4;
        int[] markerRadii = {3, 5, 6, 9, 10, 11, 12, 13};
        MawTop nearest = null;
        double nearestDistanceSquared = Double.MAX_VALUE;

        for (int chunkX = playerChunkX - 1; chunkX <= playerChunkX + 1; chunkX++) {
            for (int chunkZ = playerChunkZ - 1; chunkZ <= playerChunkZ + 1; chunkZ++) {
                int centerX = (chunkX << 4) + 8;
                int centerZ = (chunkZ << 4) + 8;
                double centerDx = centerX + 0.5 - player.getX();
                double centerDz = centerZ + 0.5 - player.getZ();
                if (centerDx * centerDx + centerDz * centerDz > 40.0 * 40.0) {
                    continue;
                }

                for (int markerRadius : markerRadii) {
                    for (Direction direction : Direction.Plane.HORIZONTAL) {
                        int markerX = centerX + direction.getStepX() * markerRadius;
                        int markerZ = centerZ + direction.getStepZ() * markerRadius;
                        BlockPos probe = new BlockPos(markerX, playerPosition.getY(), markerZ);
                        if (!level.hasChunkAt(probe)) {
                            continue;
                        }

                        int markerTop = level.getHeight(Heightmap.Types.WORLD_SURFACE, markerX, markerZ);
                        for (int y = Math.max(level.getMinY(), markerTop - 8); y < markerTop; y++) {
                            BlockPos markerPos = new BlockPos(markerX, y, markerZ);
                            var state = level.getBlockState(markerPos);
                            if (!state.is(AgarthaBlocks.MAW_STANDING_STONE)
                                    || state.getValue(AgarthaBlocks.MAW_TYPE) == 4) {
                                continue;
                            }

                            int surfaceY = markerTop - 5;
                            double verticalDistance = player.getY() - (surfaceY + 0.5);
                            double distanceSquared = centerDx * centerDx + centerDz * centerDz
                                    + verticalDistance * verticalDistance;
                            if (distanceSquared < nearestDistanceSquared) {
                                nearestDistanceSquared = distanceSquared;
                                nearest = new MawTop(centerX, centerZ, surfaceY);
                            }
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private static void spawnMawTopGlimmer(ClientLevel level, Player player) {
        if (player.tickCount % 8 != 0 || mawTopFogStrength() < 0.08F) {
            return;
        }
        MawTop mawTop = nearbyMawTop(level, player);
        if (mawTop == null) {
            return;
        }

        double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
        double radius = 1.0 + player.getRandom().nextDouble() * 5.0;
        level.addParticle(
                AgarthaParticles.LIGHT_SHAFT_TEAL.get(),
                mawTop.centerX() + 0.5 + Math.cos(angle) * radius,
                mawTop.surfaceY() + player.getRandom().nextDouble() * 1.5,
                mawTop.centerZ() + 0.5 + Math.sin(angle) * radius,
                Math.cos(angle) * 0.002,
                0.006,
                Math.sin(angle) * 0.002
        );
    }

    private static void spawnMawMist(ClientLevel level, Player player) {
        if ((!level.dimension().equals(Level.OVERWORLD)
                        && !level.dimension().identifier().equals(
                                Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
                        ))
                || player.getY() < level.getMinY()
                || player.getY() > level.getMinY() + PolarMawFeature.MAW_FOG_HEIGHT_OFFSET
                || player.tickCount % 2 != 0
                || !isNearSeamOpening(level, player.blockPosition())) {
            return;
        }

        for (int i = 0; i < 8; i++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
            double radius = 0.5 + player.getRandom().nextDouble() * 3.0;
            level.addParticle(
                    ParticleTypes.CLOUD,
                    player.getX() + Math.cos(angle) * radius,
                    level.getMinY() + 0.1 + player.getRandom().nextDouble()
                            * (PolarMawFeature.RETURN_PLATFORM_BLOCK_OFFSET - 0.3),
                    player.getZ() + Math.sin(angle) * radius,
                    Math.cos(angle) * 0.004,
                    0.006,
                    Math.sin(angle) * 0.004
            );
        }
    }

    private static boolean isNearSeamOpening(ClientLevel level, BlockPos center) {
        int searchRadius = PolarMawFeature.LARGE_OPENING_RADIUS + 1;
        for (int dx = -searchRadius; dx <= searchRadius; dx++) {
            for (int dz = -searchRadius; dz <= searchRadius; dz++) {
                BlockPos pos = new BlockPos(
                        center.getX() + dx,
                        level.getMinY(),
                        center.getZ() + dz
                );
                if (!level.hasChunkAt(pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (state.is(AgarthaBlocks.MAW_SKY_AGARTHA_NARROW)
                        || state.is(AgarthaBlocks.MAW_SKY_AGARTHA_WIDE)
                        || state.is(AgarthaBlocks.MAW_SKY_OVERWORLD_NARROW)
                        || state.is(AgarthaBlocks.MAW_SKY_OVERWORLD_WIDE)) {
                    return true;
                }
            }
        }
        return false;
    }

    private record MawTop(int centerX, int centerZ, int surfaceY) {
    }

    private static float smoothstep(float start, float end, float value) {
        if (end <= start) {
            return value >= end ? 1.0F : 0.0F;
        }
        float t = Math.max(0.0F, Math.min(1.0F, (value - start) / (end - start)));
        return t * t * (3.0F - 2.0F * t);
    }
}
