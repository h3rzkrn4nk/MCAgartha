package dev.agartha.client;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.network.CrossingStartedPayload;
import dev.agartha.world.PolarMawFeature;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opt-in survival client check for crouch-through Maw crossings and return-platform landings. */
final class MawCrossingLiveCheck {
    private final Path out;
    private final List<String> results = new ArrayList<>();
    private boolean opened;
    private boolean preparing;
    private boolean ready;
    private boolean finished;
    private boolean failed;
    private boolean promptFadeOut;
    private boolean firstFadeOutCompleted;
    private boolean returnFadeOutCompleted;
    private boolean arrivalFadeChecked;
    private boolean firstCrossingViewCaptured;
    private boolean returnCrossingViewCaptured;
    private int fadeCheckStage = -1;
    private double fadeAnchorY;
    private boolean playerStayedPut = true;
    private boolean cameraStayedStill = true;
    private double maxYDeviation;
    private int stage;
    private int ticks;
    private int originX;
    private int originZ;
    private double stableY;
    private long deadline;
    private volatile String setupError = "";

    private MawCrossingLiveCheck(Path out) {
        this.out = out;
    }

    static void register() {
        String directory = System.getProperty("agartha.mawCrossingLive", "");
        if (directory.isEmpty()) return;
        var check = new MawCrossingLiveCheck(Path.of(directory));
        NeoForge.EVENT_BUS.addListener(check::tick);
        NeoForge.EVENT_BUS.addListener(check::frame);
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (finished) return;
        if (!opened) {
            if (!mc.isGameLoadFinished()) return;
            if (mc.screen != null && mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) {
                mc.options.onboardAccessibility = false;
                mc.setScreen(new TitleScreen());
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            opened = true;
            deadline = System.currentTimeMillis() + 1_200_000;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4);
            mc.options.simulationDistance().set(5);
            mc.options.screenEffectScale().set(1.0);
            var settings = new LevelSettings("Maw Crossing Live Check", GameType.SURVIVAL, false,
                    net.minecraft.world.Difficulty.PEACEFUL, true, new net.minecraft.world.level.GameRules(),
                    WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("maw_crossing_live_check", settings,
                    new WorldOptions(24680L, false, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            return;
        }
        if (System.currentTimeMillis() > deadline) {
            finish(mc, "FAIL: overall timeout");
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.screen != null) return;
        if (!preparing) {
            prepare(mc);
            return;
        }
        if (!setupError.isEmpty()) {
            finish(mc, "FAIL: setup: " + setupError);
            return;
        }
        if (!ready) return;

        ticks++;
        if (ticks > 6_000) {
            finish(mc, "FAIL: stage " + stage + " timed out at " + dimension(mc));
            return;
        }

        boolean overworld = mc.level.dimension().equals(Level.OVERWORLD);
        boolean agartha = dimension(mc).contains("agartha:agartha");
        updateTurnStability(mc);
        switch (stage) {
            case 0 -> {
                if (ticks < 25) return;
                check(overworld && mc.player.onGround() && onReturnPlatform(mc),
                        "survival player initially stands on the Overworld return platform");
                if (failed) { finish(mc, "FAIL"); return; }
                capture(mc, "overworld-platform-standing.png");
                stableY = mc.player.getY();
                mc.options.keyShift.setDown(true);
                promptFadeOut = false;
                arrivalFadeChecked = false;
                stage = 1;
                ticks = 0;
            }
            case 1 -> {
                if (overworld && CrossingAnimation.isMawFadeOutPhase()
                        && !promptFadeOut && ticks <= 120) {
                    promptFadeOut = true;
                    capture(mc, "overworld-shift-fade-start.png");
                }
                if (agartha) {
                    check(promptFadeOut && firstFadeOutCompleted,
                            "player starts fading after Shift on the Overworld platform and transfers");
                    mc.options.keyShift.setDown(false);
                    stage = 2;
                    ticks = 0;
                }
            }
            case 2 -> {
                if (!agartha) {
                    finish(mc, "FAIL: first crossing did not arrive in Agartha");
                    return;
                }
                if (ticks >= 20 && !CrossingAnimation.isActive() && mc.player.onGround()
                        && onReturnPlatform(mc)) {
                    check(true, "first crossing lands the player on the Agartha return platform");
                    capture(mc, "agartha-platform-landing.png");
                    stableY = mc.player.getY();
                    stage = 3;
                    ticks = 0;
                }
            }
            case 3 -> {
                if (!agartha || !onReturnPlatform(mc) || Math.abs(mc.player.getY() - stableY) > 0.05) {
                    finish(mc, "FAIL: player did not remain on the Agartha return platform");
                    return;
                }
                if (ticks >= 20) {
                    mc.options.keyShift.setDown(true);
                    promptFadeOut = false;
                    arrivalFadeChecked = false;
                    stableY = mc.player.getY();
                    stage = 4;
                    ticks = 0;
                }
            }
            case 4 -> {
                if (agartha && CrossingAnimation.isMawFadeOutPhase()
                        && !promptFadeOut && ticks <= 120) {
                    promptFadeOut = true;
                    capture(mc, "agartha-shift-fade-start.png");
                }
                if (overworld) {
                    check(promptFadeOut && returnFadeOutCompleted,
                            "player starts fading after Shift on the Agartha platform and transfers");
                    mc.options.keyShift.setDown(false);
                    stage = 5;
                    ticks = 0;
                }
            }
            case 5 -> {
                if (!overworld) {
                    finish(mc, "FAIL: return crossing did not arrive in the Overworld");
                    return;
                }
                if (ticks >= 20 && !CrossingAnimation.isActive() && mc.player.onGround()
                        && onReturnPlatform(mc)) {
                    check(Math.abs(mc.player.getX() - (originX + 0.5)) < 1.0
                                    && Math.abs(mc.player.getZ() - (originZ + 0.5)) < 1.0,
                            "return crossing lands on the original Overworld Maw platform");
                    capture(mc, "overworld-platform-return.png");
                    stableY = mc.player.getY();
                    stage = 6;
                    ticks = 0;
                }
            }
            case 6 -> {
                if (!overworld || !onReturnPlatform(mc) || Math.abs(mc.player.getY() - stableY) > 0.05) {
                    finish(mc, "FAIL: player did not remain on the returned Overworld platform");
                    return;
                }
                if (ticks >= 20) finish(mc, failed ? "FAIL" : "PASS");
            }
            default -> throw new IllegalStateException("Unknown Maw crossing check stage " + stage);
        }
    }

    private void prepare(Minecraft mc) {
        preparing = true;
        var server = mc.getSingleplayerServer();
        var playerId = mc.player.getUUID();
        server.execute(() -> {
            try {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player == null) throw new IllegalStateException("Player disconnected during setup");
                var level = server.overworld();
                BlockPos platform = PolarMawFeature.ensureReturnPlatform(level, 8, 8)
                        .orElseThrow(() -> new IllegalStateException("Could not build the test Maw"));
                originX = platform.getX();
                originZ = platform.getZ();
                if (!level.getBlockState(platform.below())
                        .is(AgarthaBlocks.MAW_RETURN_GLASS.get())) {
                    throw new IllegalStateException("Generated Maw platform is not return glass");
                }

                player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                player.teleportTo(originX + 0.5, platform.getY(), originZ + 0.5);
                player.setNoGravity(false);
                player.setDeltaMovement(0, 0, 0);
                player.resetFallDistance();
                ready = true;
            } catch (RuntimeException error) {
                setupError = error.toString();
            }
        });
    }

    private void frame(RenderFrameEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (finished || mc.player == null) {
            return;
        }
        if (CrossingAnimation.isMawFadeInPhase()) {
            if (!arrivalFadeChecked) {
                float progress = CrossingAnimation.progress();
                check(progress < 0.1F
                                && CrossingAnimation.mawFadeStrength(
                                        CrossingStartedPayload.PHASE_MAW_FADE_IN, progress) >= 0.99F,
                        "arrival starts with a black screen that fades away");
                arrivalFadeChecked = true;
            }
            return;
        }
        if (!CrossingAnimation.isMawFadeOutPhase()) {
            return;
        }
        float progress = CrossingAnimation.progress();
        if (progress >= 0.62F && stage == 1 && !firstCrossingViewCaptured) {
            firstCrossingViewCaptured = true;
            capture(mc, "overworld-crossing-view.png");
        } else if (progress >= 0.62F && stage == 4 && !returnCrossingViewCaptured) {
            returnCrossingViewCaptured = true;
            capture(mc, "agartha-crossing-view.png");
        }
        if (progress < 0.85F) return;
        if (stage == 1 && !firstFadeOutCompleted) {
            firstFadeOutCompleted = true;
            capture(mc, "overworld-fade-to-black.png");
        } else if (stage == 4 && !returnFadeOutCompleted) {
            returnFadeOutCompleted = true;
            capture(mc, "agartha-fade-to-black.png");
        }
    }

    private void updateTurnStability(Minecraft mc) {
        if (stage != 1 && stage != 4) return;
        if (CrossingAnimation.isMawFadeOutPhase()) {
            double y = mc.player.getY();
            float roll = Math.abs(mc.gameRenderer.getMainCamera().getRoll());
            if (fadeCheckStage != stage) {
                fadeCheckStage = stage;
                fadeAnchorY = stableY;
                playerStayedPut = true;
                cameraStayedStill = true;
                maxYDeviation = 0.0;
            }
            if (Math.abs(y - fadeAnchorY) > 0.05) {
                playerStayedPut = false;
            }
            maxYDeviation = Math.max(maxYDeviation, Math.abs(y - fadeAnchorY));
            if (roll > 0.05F) cameraStayedStill = false;
            if (CrossingAnimation.progress() >= 0.55F
                    && (Math.abs(y - fadeAnchorY) > 0.05
                            || Math.abs(mc.player.getDeltaMovement().y) > 0.02)) {
                playerStayedPut = false;
            }
        } else if (fadeCheckStage == stage) {
            check(playerStayedPut, "player remains anchored during the fade (max Y delta "
                    + String.format("%.3f", maxYDeviation) + ")");
            check(cameraStayedStill, "camera does not turn during the fade");
            fadeCheckStage = -1;
        }
    }

    private boolean onReturnPlatform(Minecraft mc) {
        BlockPos support = BlockPos.containing(mc.player.getX(), mc.player.getY() - 0.05, mc.player.getZ());
        return mc.level.getBlockState(support).is(AgarthaBlocks.MAW_RETURN_GLASS.get());
    }

    private String dimension(Minecraft mc) {
        return mc.level.dimension().toString();
    }

    private void check(boolean passed, String description) {
        results.add((passed ? "PASS: " : "FAIL: ") + description);
        failed |= !passed;
    }

    private void capture(Minecraft mc, String fileName) {
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(out.resolve(fileName));
        } catch (IOException error) {
            throw new IllegalStateException("Could not save " + fileName, error);
        }
    }

    private void finish(Minecraft mc, String status) {
        finished = true;
        mc.options.keyShift.setDown(false);
        try {
            Files.createDirectories(out);
            Files.write(out.resolve("results.txt"), results);
            Files.writeString(out.resolve("status.txt"), status + System.lineSeparator());
        } catch (IOException error) {
            throw new IllegalStateException("Could not write Maw crossing results", error);
        }
        mc.stop();
    }
}
