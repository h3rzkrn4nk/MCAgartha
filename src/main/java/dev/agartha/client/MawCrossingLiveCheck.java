package dev.agartha.client;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.client.npc.DialogueScreen;
import dev.agartha.npc.Dialogues;
import dev.agartha.npc.NpcRegistries;
import dev.agartha.npc.NpcSpawner;
import dev.agartha.npc.VaelNpc;
import dev.agartha.network.CrossingStartedPayload;
import dev.agartha.network.DialogueChoicePayload;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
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
    private final boolean checkCamp = "true".equals(System.getenv("AGARTHA_MAGNUS_LIVE"));
    private final List<String> results = new ArrayList<>();
    private boolean opened;
    private boolean preparing;
    private volatile boolean ready;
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
    private int stage;
    private int ticks;
    private int originX;
    private int originZ;
    private double stableY;
    private long deadline;
    private volatile String setupError = "";
    private volatile BlockPos camp;
    private boolean conversationRequested;
    private int dialogueStep;
    private static final Identifier MAGNUS = Identifier.fromNamespaceAndPath("agartha", "magnus");
    private static final Identifier CAMP = Identifier.fromNamespaceAndPath("agartha", "expedition_camp_maw");
    private static final int[] DIALOGUE_CHOICES = {0, 0, 1, 0, 2, 0, 0, 3, 0, 0, 3, 1, 0, 4};
    private static final String[] DIALOGUE_SCREENSHOTS = {
            "magnus-greeting.png", "magnus-ice.png", null, "magnus-rock.png", null, "magnus-rope.png",
            "magnus-traverse.png", null, "magnus-safety.png", "magnus-clip.png", null, null,
            "magnus-stamina.png", null
    };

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
            var settings = new LevelSettings("Maw Crossing Live Check", GameType.SURVIVAL,
                    new LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false),
                    true, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("maw_crossing_live_check", settings,
                    new WorldOptions(checkCamp ? 12345L : 24680L, checkCamp, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            return;
        }
        if (System.currentTimeMillis() > deadline) {
            finish(mc, "FAIL: overall timeout");
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        if (stage == 8) {
            tickConversation(mc);
            return;
        }
        if (mc.screen != null) return;
        if (checkCamp) {
            stage = 8;
            ticks = 0;
            locateCamp(mc);
            return;
        }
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
                if (ticks < 100) return;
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
                if (overworld && CrossingAnimation.isMawFadeOutPhase() && !promptFadeOut && ticks <= 10) {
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
                if (ticks >= 100) {
                    mc.options.keyShift.setDown(true);
                    promptFadeOut = false;
                    arrivalFadeChecked = false;
                    stableY = mc.player.getY();
                    stage = 4;
                    ticks = 0;
                }
            }
            case 4 -> {
                if (agartha && CrossingAnimation.isMawFadeOutPhase() && !promptFadeOut && ticks <= 10) {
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
                if (ticks >= 20) {
                    mc.player.setXRot(90);
                    stage = 7;
                    ticks = 0;
                }
            }
            case 7 -> {
                if (ticks == 10) capture(mc, "return-glass-floor.png");
                if (ticks >= 20) finish(mc, failed ? "FAIL" : "PASS");
            }
            default -> throw new IllegalStateException("Unknown Maw crossing check stage " + stage);
        }
    }

    private void locateCamp(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        var playerId = mc.player.getUUID();
        server.execute(() -> {
            try {
                var level = server.overworld();
                var player = server.getPlayerList().getPlayer(playerId);
                var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(CAMP).orElseThrow();
                var found = level.getChunkSource().getGenerator()
                        .findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, 64, false);
                if (found == null) throw new IllegalStateException("No Maw camp found");
                BlockPos at = found.getFirst();
                var start = level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS, true)
                        .getStartForStructure(holder.value());
                var box = start.getBoundingBox();
                for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                    for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) level.getChunk(x, z);
                }
                var residents = level.registryAccess().lookupOrThrow(NpcRegistries.RESIDENTS).getValue(CAMP);
                var plan = NpcSpawner.plan(level, residents, start, false);
                var placement = plan.stream().filter(p -> p.profile().equals(MAGNUS)).findFirst().orElseThrow();
                player.teleportTo(placement.pos().getX() + 0.5, placement.pos().getY(), placement.pos().getZ() + 0.5);
                player.setXRot(0);
                camp = box.getCenter();
            } catch (RuntimeException error) {
                setupError = error.toString();
            }
        });
    }

    private void tickConversation(Minecraft mc) {
        if (!setupError.isEmpty()) {
            finish(mc, "FAIL: camp setup: " + setupError);
            return;
        }
        if (camp == null) return;
        if (++ticks > 1200) {
            finish(mc, "FAIL: Magnus conversation timed out");
            return;
        }
        if (!conversationRequested) {
            var residents = mc.level.getEntitiesOfClass(VaelNpc.class, new AABB(camp).inflate(24),
                    npc -> npc.getCustomName() != null && npc.getCustomName().getString().equals("Magnus"));
            if (residents.isEmpty()) return;
            check(residents.size() == 1, "The generated Maw camp has exactly one Magnus");
            var server = mc.getSingleplayerServer();
            var playerId = mc.player.getUUID();
            var npcId = residents.getFirst().getId();
            conversationRequested = true;
            ticks = 0;
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(playerId);
                if (player.level().getEntity(npcId) instanceof VaelNpc npc && npc.profile().equals(MAGNUS)) {
                    player.teleportTo(npc.getX(), npc.getY(), npc.getZ() + 1.5);
                    player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, npc.getEyePosition());
                    Dialogues.open(player, npc);
                }
            });
            return;
        }
        if (dialogueStep == DIALOGUE_CHOICES.length) {
            if (mc.screen == null) {
                check(true, "Magnus tutorial choices and farewell completed in the client");
                finish(mc, failed ? "FAIL" : "PASS");
            }
            return;
        }
        if (!(mc.screen instanceof DialogueScreen screen) || ticks < 15) return;
        if (dialogueStep == 0) check(screen.getTitle().getString().equals("Magnus"), "Conversation opens with Magnus");
        String screenshot = DIALOGUE_SCREENSHOTS[dialogueStep];
        if (screenshot != null) capture(mc, screenshot);
        ClientPacketDistributor.sendToServer(new DialogueChoicePayload(DIALOGUE_CHOICES[dialogueStep++]));
        ticks = 0;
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
                player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(dev.agartha.registry.AgarthaItems.ICE_AXE.get()));
                player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(dev.agartha.registry.AgarthaItems.PAIRED_ICE_AXES.get()));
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
            }
            if (Math.abs(y - fadeAnchorY) > 0.05 || roll > 0.05F) {
                playerStayedPut = false;
            }
            if (CrossingAnimation.progress() >= 0.55F
                    && (Math.abs(y - fadeAnchorY) > 0.05 || Math.abs(mc.player.getDeltaMovement().y) > 0.02)) {
                playerStayedPut = false;
            }
        } else if (fadeCheckStage == stage) {
            check(playerStayedPut, "player remains anchored and camera does not turn");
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
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(out.resolve(fileName));
            } catch (IOException error) {
                throw new IllegalStateException("Could not save " + fileName, error);
            }
        });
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
