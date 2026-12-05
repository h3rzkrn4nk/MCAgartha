package dev.agartha.client;

import dev.agartha.network.CrossingStartedPayload;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opt-in network-to-render regression check in a disposable client world. */
final class CrossingCameraCheck {
    private static CrossingCameraCheck instance;
    private final Path out;
    private final List<String> rows = new ArrayList<>();
    private final List<String> lifecycle = new ArrayList<>();
    private boolean opened;
    private int ticks;
    private int phase = -1;
    private long deadline;
    private int transfers;
    private boolean finished;
    private int animationPhase;
    private final java.util.Set<String> visible = new java.util.HashSet<>();
    private String previousDimension = "minecraft:overworld";

    private CrossingCameraCheck(Path out) { this.out = out; }

    static void register() {
        String directory = System.getProperty("agartha.crossingCheck", "");
        if (directory.isEmpty()) return;
        var check = new CrossingCameraCheck(Path.of(directory));
        instance = check;
        NeoForge.EVENT_BUS.addListener(check::tick);
        NeoForge.EVENT_BUS.addListener(check::frame);
    }

    static void record(CrossingStartedPayload payload) {
        if (instance == null) return;
        instance.animationPhase = payload.phase() == 0 ? instance.animationPhase : payload.phase();
        instance.lifecycle.add(System.currentTimeMillis() + "," + payload.session() + ","
                + payload.lifecycle() + "," + payload.phase() + "," + payload.durationTicks());
        dev.agartha.Agartha.LOGGER.info("[CrossingCameraCheck] lifecycle={} phase={} duration={}",
                payload.lifecycle(), payload.phase(), payload.durationTicks());
    }

    private void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (finished) return;
        if (!opened) {
            if (!client.isGameLoadFinished() || !(client.screen instanceof TitleScreen)) return;
            opened = true;
            deadline = System.currentTimeMillis() + 900_000;
            client.options.pauseOnLostFocus = false;
            client.options.screenEffectScale().set(1.0);
            var settings = new LevelSettings("Crossing Camera Check", GameType.CREATIVE, false,
                    net.minecraft.world.Difficulty.PEACEFUL, true, new net.minecraft.world.level.GameRules(),
                    WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("crossing_camera_check", settings,
                    new WorldOptions(24680L, false, false), WorldPresets::createNormalWorldDimensions, client.screen);
            return;
        }
        if (System.currentTimeMillis() > deadline) throw new IllegalStateException("Crossing camera check timed out");
        var server = client.getSingleplayerServer();
        if (client.player == null || server == null) return;
        ticks++;
        if (ticks % 100 == 0) {
            try {
                Files.write(out.resolve("camera.csv"), rows);
                Files.write(out.resolve("lifecycle.csv"), lifecycle);
            } catch (java.io.IOException e) { throw new IllegalStateException(e); }
        }
        String dimension = client.level.dimension().location().toString();
        if (!dimension.equals(previousDimension)) {
            previousDimension = dimension;
            transfers++;
            ticks = 0;
        }
        if ((phase < 0 && client.screen == null)
                || (phase == 0 && transfers == 1 && ticks > 100 && !CrossingAnimation.isActive())) {
            phase++;
            ticks = 0;
            var id = client.player.getUUID();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                if (player == null) return;
                var level = player.serverLevel();
                int x = (player.blockPosition().getX() & ~15) + 8;
                int z = (player.blockPosition().getZ() & ~15) + 8;
                dev.agartha.world.PolarMawFeature.ensureReturnPlatform(level, x, z);
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                player.teleportTo(level, x + 0.5, level.getMinBuildHeight() + 43, z + 0.5, 0, 0);
                player.setNoGravity(false);
                player.setDeltaMovement(0, -0.22, 0);
            });
        }
        if (transfers == 2 && ticks > 100 && !CrossingAnimation.isActive()) {
            try {
                Files.write(out.resolve("camera.csv"), rows);
                Files.write(out.resolve("lifecycle.csv"), lifecycle);
                Files.writeString(out.resolve("visible-phases.txt"), visible.toString());
                for (int direction = 0; direction < 2; direction++) for (int part = 1; part <= 3; part++) {
                    if (!visible.contains(direction + "_" + part)) {
                        throw new IllegalStateException("Crossing phase was hidden: " + direction + "_" + part);
                    }
                }
                Files.writeString(out.resolve("complete"), "Both directions: descent, flip and arrival rendered visibly.\n");
            } catch (java.io.IOException e) { throw new IllegalStateException(e); }
            finished = true;
            client.stop();
        }
    }

    private void frame(RenderFrameEvent.Post event) {
        var client = Minecraft.getInstance();
        if (finished || phase < 0 || client.player == null) return;
        var camera = client.gameRenderer.getMainCamera();
        rows.add(phase + "," + CrossingAnimation.isActive() + "," + CrossingAnimation.progress()
                + "," + camera.getXRot() + "," + camera.getRoll() + "," + client.level.dimension().location()
                + "," + client.player.getY() + "," + client.screen + "," + animationPhase);
        float progress = CrossingAnimation.progress();
        String key = phase + "_" + animationPhase;
        if (client.screen == null && CrossingAnimation.isActive() && progress > 0.35F && progress < 0.75F
                && !visible.contains(key)) {
            float pitch = camera.getXRot();
            float roll = camera.getRoll();
            boolean moved = animationPhase == 1 ? pitch < -5.0F
                    : roll > 1.0F && roll < 179.0F;
            if (moved) {
                try (var image = net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                    image.writeToFile(out.resolve(key + ".png"));
                } catch (java.io.IOException e) { throw new IllegalStateException(e); }
                visible.add(key);
            }
        }
    }
}
