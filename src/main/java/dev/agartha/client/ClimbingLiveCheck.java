package dev.agartha.client;

import dev.agartha.climbing.Climbing;
import dev.agartha.climbing.IronPitonBlock;
import dev.agartha.climbing.RopeClip;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opt-in real client/integrated server regression in an isolated, disposable world. */
final class ClimbingLiveCheck {
    private final Path out;
    private final boolean gearOnly = Boolean.parseBoolean(System.getenv("AGARTHA_CLIMBING_GEAR_ONLY"));
    private final List<String> rows = new ArrayList<>(List.of("stage,tick,x,y,z,stamina,spent,rope,hanging,pitch,yaw,roll,health,fall_distance"));
    private final List<String> results = new ArrayList<>();
    private boolean opened, finished, failed;
    private volatile boolean validated, ready;
    private int stage, ticks, frames;
    private double startY;
    private long deadline;
    private ClimbingLiveScenarios extended;
    private int preparation;

    private ClimbingLiveCheck(Path out) { this.out = out; }

    static void register() {
        String directory = System.getProperty("agartha.climbingCheck", "");
        if (directory.isEmpty()) return;
        var check = new ClimbingLiveCheck(Path.of(directory));
        NeoForge.EVENT_BUS.addListener(check::tick);
        NeoForge.EVENT_BUS.addListener(check::frame);
    }

    private void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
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
            var settings = new LevelSettings("Climbing Live Check", GameType.SURVIVAL,
                    new LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false),
                    true, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("climbing_live_check", settings,
                    new WorldOptions(24680L, false, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            return;
        }
        if (System.currentTimeMillis() > deadline) { finish("FAIL: timeout"); return; }
        if (extended != null) {
            extended.tick(mc);
            stage = 100 + extended.phase;
            ticks = extended.ticks;
            if (extended.done) complete();
            return;
        }
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        if (!mc.player.isAlive()) { check(false, "player died at stage " + stage + " tick " + ticks); finish("FAIL"); return; }
        if (mc.screen != null) return;
        if (stage == 0) {
            stage = 1;
            server.execute(() -> {
                System.setProperty("agartha.validate.out", out.resolve("mechanics.json").toString());
                System.setProperty("agartha.validate.stop", "false");
                dev.agartha.validation.ClimbingValidation.run(server);
                validated = true;
            });
            return;
        }
        if (!validated) return;
        if (stage == 1) { setup(2); return; }
        if (!ready) return;
        if (preparation == 1) {
            // Wait for arena chunks and block updates before measuring survival movement.
            if (!mc.player.getAbilities().instabuild
                    || Math.abs(mc.player.getX() - .5) > .1
                    || !Climbing.verticalRope(mc.level.getBlockState(new BlockPos(0, 111, 0)))) return;
            preparation = 2;
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(uuid);
                p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.teleportTo(p.level(), .5, 112.5, .5, java.util.Set.of(), -90, 0, true);
                p.setDeltaMovement(0, 0, 0); p.resetFallDistance();
            });
            return;
        }
        if (preparation == 2) {
            if (mc.player.getAbilities().instabuild || mc.player.getAbilities().flying) return;
            mc.player.setDeltaMovement(0, 0, 0); mc.player.resetFallDistance();
            preparation = 0;
            return;
        }
        ticks++;
        if (ticks % 20 == 0) {
            try { Files.write(out.resolve("camera.csv"), rows); }
            catch (Exception e) { throw new IllegalStateException(e); }
        }
        if (ticks == 30) startY = mc.player.getY();
        if (stage == 2 && ticks == 80) {
            check(Math.abs(mc.player.getY() - startY) < .02 && Climbing.onRope(mc.player), "fixed rope idle hold");
            capture("fixed-rope");
            mc.options.keyShift.setDown(true);
        }
        if (stage == 2 && ticks == 95) {
            check(startY - mc.player.getY() > 1, "fixed rope sneak descent");
            mc.options.keyShift.setDown(false);
            startY = mc.player.getY();
            mc.options.keyJump.setDown(true);
        }
        if (stage == 2 && ticks == 110) {
            check(mc.player.getY() - startY > 1 && Climbing.onRope(mc.player), "fixed rope jump ascent");
            mc.options.keyJump.setDown(false);
            setup(gearOnly ? 6 : 3);
        }
        if (stage == 3 && ticks == 50) {
            check(Climbing.gripsWall(mc.player), "paired axes ice grip");
            startY = mc.player.getY();
            swing(false);
        }
        if (stage == 3 && ticks == 60) swing(true);
        if (stage == 3 && ticks == 68) {
            check(mc.player.getY() - startY > .4, "alternating axe ascent over network");
            check(Climbing.clientStamina < Climbing.MAX_STAMINA, "server stamina sync");
            capture("ice-axes");
            setup(4);
        }
        if (stage == 4 && ticks == 100) {
            check(RopeClip.clipped(mc.player) && RopeClip.hanging(mc.player), "live harness fall catch");
            startY = mc.player.getY();
            mc.options.keyJump.setDown(true);
        }
        if (stage == 4 && ticks == 125) {
            check(mc.player.getY() - startY > .3, "live harness haul");
            mc.options.keyJump.setDown(false);
            server.execute(() -> Climbing.setStamina(server.getPlayerList().getPlayer(mc.player.getUUID()), 0));
        }
        if (stage == 4 && ticks == 160) { startY = mc.player.getY(); capture("harness-rest"); }
        if (stage == 4 && ticks == 161) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        if (stage == 4 && ticks == 165) capture("harness-third-person");
        if (stage == 4 && ticks == 170) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if (stage == 4 && ticks == 185) {
            check(RopeClip.hanging(mc.player) && Math.abs(mc.player.getY() - startY) < .02, "harness rest stability");
            setup(5);
        }
        if (stage == 5 && ticks == 40) {
            check(Climbing.gripsRoughWall(mc.player), "live clipped rough-wall grip");
            startY = mc.player.getY();
            mc.options.keyJump.setDown(true);
        }
        if (stage == 5 && ticks == 50) {
            check(Math.abs(mc.player.getY() - startY) < .1, "live rough-wall jump alone holds position");
            mc.options.keyJump.setDown(false);
            startY = mc.player.getY();
            swing(false);
        }
        if (stage == 5 && ticks == 60) swing(true);
        if (stage == 5 && ticks == 70) {
            check(mc.player.getY() - startY > 1, "live rough-wall alternating click ascent");
            startY = mc.player.getY();
            mc.options.keyShift.setDown(true);
        }
        if (stage == 5 && ticks == 85) {
            check(startY - mc.player.getY() > .5, "live rough-wall sneak descent");
            mc.options.keyShift.setDown(false);
            capture("rough-wall");
            setup(6);
        }
        if (stage == 6 && ticks == 30) {
            check(dev.agartha.climbing.Traverse.holding(mc.player), "live traverse grip");
            startY = mc.player.getZ();
            capture("traverse");
            mc.options.keyUp.setDown(true);
        }
        if (stage == 6 && ticks == 50) {
            check(mc.player.getZ() - startY > .4, "live traverse sideways movement");
            mc.options.keyUp.setDown(false);
            startY = mc.player.getY();
            mc.options.keyShift.setDown(true);
        }
        if (stage == 6 && ticks == 60) {
            check(!dev.agartha.climbing.Traverse.holding(mc.player) && startY - mc.player.getY() > .5,
                    "live traverse sneak release");
            mc.options.keyShift.setDown(false);
            setup(7);
        }
        if (stage == 7 && ticks == 30) {
            check(dev.agartha.climbing.Traverse.holding(mc.player), "live junction hang");
            check(Climbing.verticalRope(mc.level.getBlockState(new BlockPos(0, 116, 2))), "live junction has vertical rope above");
            check(Climbing.handsFree(mc.player), "live junction fixture has empty hands");
            startY = mc.player.getY();
            mc.options.keyJump.setDown(true);
        }
        if (stage == 7 && ticks == 50) {
            check(mc.player.getY() - startY > 1 && Climbing.onRope(mc.player), "live junction transfer onto vertical rope");
            mc.options.keyJump.setDown(false);
            capture("junction");
            extended = new ClimbingLiveScenarios(this::check, this::capture);
        }
    }

    private void complete() {
        try {
            var report = com.google.gson.JsonParser.parseString(Files.readString(out.resolve("mechanics.json"))).getAsJsonObject();
            check(report.get("ok").getAsBoolean(), "Main branch mechanics suite");
        } catch (Exception e) { check(false, "mechanics report: " + e); }
        check(frames > 100, "OpenGL frames rendered");
        finish(failed ? "FAIL" : "PASS");
    }

    private void setup(int next) {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        stage = next; ticks = 0; ready = false;
        preparation = next == 2 ? 1 : 0;
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            var level = p.level();
            RopeClip.unclip(p, null);
            p.getInventory().clearContent();
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.gameMode.changeGameModeForPlayer(next == 2 ? GameType.CREATIVE : GameType.SURVIVAL);
            if (next == 2) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
            p.setHealth(20); p.getFoodData().setFoodLevel(20);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 6; z++) for (int y = 90; y < 122; y++)
                level.setBlock(new BlockPos(x, y, z), x == 1 ? (next == 5 ? Blocks.COBBLESTONE : Blocks.PACKED_ICE).defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            var anchor = new BlockPos(0, 115, 0);
            level.setBlock(anchor, AgarthaBlocks.IRON_PITON.get().defaultBlockState().setValue(IronPitonBlock.FACING, Direction.WEST), 3);
            if (next == 2) Climbing.payOut(level, anchor.below(), p, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 8), 8);
            if (next == 3) p.getInventory().setItem(0, new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get()));
            p.teleportTo(level, .5, next == 4 ? 113 : next == 2 ? 112.5 : 111, .5, java.util.Set.of(), -90, 0, true);
            p.setDeltaMovement(0, 0, 0); p.setOnGround(false); p.resetFallDistance();
            Climbing.setStamina(p, Climbing.MAX_STAMINA);
            if (next == 4 || next == 5) {
                // A personal clip needs a threaded anchor; leave a short fixed line above the body.
                Climbing.payOut(level, anchor.below(), p, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get()), 1);
                p.getInventory().setItem(9, new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
                p.getInventory().setItem(10, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 32));
                RopeClip.clipTo(p, anchor);
            }
            if (next == 6 || next == 7) {
                var sideways = AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                        .setValue(IronPitonBlock.FACING, Direction.WEST).setValue(IronPitonBlock.TURNED, true);
                level.setBlock(anchor, sideways, 3);
                level.setBlock(anchor.south(4), sideways, 3);
                boolean stretched = dev.agartha.climbing.Traverse.stretch(level, anchor, Direction.SOUTH, Direction.WEST,
                        p, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 8));
                if (!stretched) throw new IllegalStateException("Live traverse fixture refused");
                if (next == 7) {
                    var junction = anchor.south(2);
                    level.setBlock(junction, sideways.setValue(IronPitonBlock.LINED, true)
                            .setValue(IronPitonBlock.LINE_CW, true).setValue(IronPitonBlock.LINE_CCW, true), 3);
                    var top = junction.above(4);
                    level.setBlock(top, AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                            .setValue(IronPitonBlock.FACING, Direction.WEST), 3);
                    Climbing.payOut(level, top.below(), p, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 3), 3);
                }
                p.teleportTo(level, .5, 113.5, next == 7 ? 2.5 : 1.5, java.util.Set.of(), 0, 0, true);
                p.resetFallDistance();
            }
            ClimbingLiveScenarios.clearFixtureDrops(level);
            ready = true;
        });
    }

    private void swing(boolean off) {
        var mc = Minecraft.getInstance();
        var hand = off ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
        boolean accepted = Climbing.trySwing(mc.player, hand, Climbing.CLIENT_SWINGS, mc.level.getGameTime());
        check(accepted, "client " + hand + " swing");
        if (accepted) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                new dev.agartha.network.IceAxeSwingPayload(off, 1000 + ticks));
    }

    private synchronized void check(boolean ok, String name) {
        results.add((ok ? "PASS: " : "FAIL: ") + name);
        failed |= !ok;
        try { Files.write(out.resolve("progress.txt"), results); }
        catch (Exception e) { throw new IllegalStateException(e); }
        dev.agartha.Agartha.LOGGER.info("[ClimbingLiveCheck] {}", results.getLast());
    }

    private void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (finished || !ready || mc.player == null) return;
        frames++;
        var c = mc.gameRenderer.getMainCamera();
        rows.add(stage + "," + ticks + "," + mc.player.getX() + "," + mc.player.getY() + "," + mc.player.getZ()
                + "," + Climbing.clientStamina + "," + Climbing.clientExhausted + "," + Climbing.onRope(mc.player)
                + "," + RopeClip.hanging(mc.player) + "," + c.xRot() + "," + c.yRot() + "," + c.getRoll() + "," + mc.player.getHealth() + "," + mc.player.fallDistance);
    }

    private void capture(String name) {
        net.minecraft.client.Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget(), image -> {
            try (image) { image.writeToFile(out.resolve(name + ".png")); }
            catch (Exception e) { check(false, "screenshot: " + e); }
        });
    }

    private void finish(String status) {
        finished = true;
        var mc = Minecraft.getInstance();
        mc.options.keyJump.setDown(false); mc.options.keyShift.setDown(false); mc.options.keyUp.setDown(false); mc.options.keyUse.setDown(false);
        try {
            Files.write(out.resolve("camera.csv"), rows);
            Files.write(out.resolve("results.txt"), results);
            Files.writeString(out.resolve("status.txt"), status + "\n");
            var summary = new com.google.gson.JsonObject();
            summary.addProperty("minecraft", System.getProperty("agartha.climbingCheck.minecraft", "unknown"));
            summary.addProperty("status", status);
            summary.addProperty("checks", results.size());
            summary.addProperty("failures", results.stream().filter(r -> r.startsWith("FAIL:")).count());
            summary.addProperty("frames", frames);
            var assertions = new com.google.gson.JsonArray();
            results.forEach(assertions::add);
            summary.add("assertions", assertions);
            Files.writeString(out.resolve("summary.json"), new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(summary));
        } catch (Exception e) { throw new IllegalStateException(e); }
        mc.stop();
    }
}
