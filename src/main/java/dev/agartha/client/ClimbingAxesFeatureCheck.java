package dev.agartha.client;

import dev.agartha.climbing.Climbing;
import dev.agartha.climbing.RopeClip;
import dev.agartha.compat.CuriosCompat;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Dedicated live acceptance for worn axes, click climbing and gear hangs. No broad suite runs. */
final class ClimbingAxesFeatureCheck {
    private final Path out;
    private final List<String> results = new ArrayList<>();
    private final List<String> frames = new ArrayList<>(List.of("phase,tick,x,y,z,stamina,gripping,gear_hang,virtual_axes,hud,main,offhand,worn_damage"));
    private boolean opened, finished, failed, finishRequested;
    private volatile int pendingCaptures;
    private volatile boolean ready;
    private int phase, ticks, preparation;
    private long deadline;
    private double originY, heldY;
    private int damage;

    private ClimbingAxesFeatureCheck(Path out) { this.out = out; }

    static void register() {
        String directory = System.getProperty("agartha.axesFeatureCheck", "");
        if (directory.isEmpty()) return;
        var check = new ClimbingAxesFeatureCheck(Path.of(directory));
        NeoForge.EVENT_BUS.addListener(check::tick);
        NeoForge.EVENT_BUS.addListener(check::frame);
    }

    private void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (finished) return;
        if (finishRequested) { if (pendingCaptures == 0) finish(); return; }
        if (!opened) {
            if (!mc.isGameLoadFinished()) return;
            if (mc.screen != null && mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) {
                mc.options.onboardAccessibility = false; mc.setScreen(new TitleScreen());
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            opened = true;
            deadline = System.currentTimeMillis() + 600_000;
            if (!net.neoforged.fml.ModList.get().isLoaded("curios")) { check(false, "Curios runtime required"); finish(); return; }
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4); mc.options.simulationDistance().set(5);
            var settings = new LevelSettings("Worn Climbing Tools Check", GameType.SURVIVAL,
                    new LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false), true,
                    WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("worn_climbing_tools_check", settings,
                    new WorldOptions(24680L, false, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            return;
        }
        if (System.currentTimeMillis() > deadline) { check(false, "feature check timeout"); finish(); return; }
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        if (!mc.player.isAlive()) { check(false, "unexpected player death"); finish(); return; }
        if (mc.screen != null) return;
        if (phase == 0) { setup(1); return; }
        if (!ready) return;
        if (preparation == 1) {
            if (!mc.player.getAbilities().instabuild || Climbing.wornAxes(mc.player).isEmpty()
                    || !mc.level.getBlockState(new BlockPos(1, 110, 0)).is(Blocks.PACKED_ICE)) return;
            preparation = 2;
            server(p -> {
                p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                p.getAbilities().flying = false; p.onUpdateAbilities();
                p.teleportTo(p.level(), .5, 110, .5, java.util.Set.of(), -90, 0, true);
                p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance();
            });
            return;
        }
        if (preparation == 2) {
            if (mc.player.getAbilities().instabuild || mc.player.getAbilities().flying) return;
            mc.player.setDeltaMovement(Vec3.ZERO); mc.player.resetFallDistance(); preparation = 0;
            return;
        }
        ticks++;
        if (ticks == 1) mc.player.setDeltaMovement(Vec3.ZERO);
        if (ticks == 15) originY = mc.player.getY();
        if (phase <= 2) climbing(mc);
        else if (phase <= 4) gear(mc);
        else if (phase == 5 && ticks == 15) {
            check(Climbing.wornAxes(mc.player).isEmpty(), "unequipped Curios tools synchronized");
            check(!Climbing.gripsWall(mc.player), "ice cannot be climbed bare without axes");
            check(!Climbing.virtualIceAxes(mc.player) && !ClimbingClient.showsAxeHud(mc.player), "no phantom picks or HUD without worn tools");
            check(mc.player.getY() < 109.5, "removing axes releases ice grip");
            setup(6);
        } else if (phase == 6) breaking(mc);
        else if (phase == 7) rendering(mc);
        if (ticks % 20 == 0) writeProgress();
    }

    private void climbing(Minecraft mc) {
        boolean ice = phase == 1;
        String surface = ice ? "ice" : "rough rock";
        if (ticks == 30) {
            check(CuriosCompat.canEquip(mc.player, "climbing_tool", new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get())), "climbing tool slot accepts paired axes on " + surface);
            check(!CuriosCompat.canEquip(mc.player, "climbing_tool", new ItemStack(net.minecraft.world.item.Items.STONE)), "climbing tool slot rejects unrelated items on " + surface);
            check(!Climbing.wornAxes(mc.player).isEmpty(), "worn paired axes synchronized on " + surface);
            check(!CuriosCompat.stack(mc.player, AgarthaItems.CLIMBING_CLIP.get()).isEmpty(), "clip and axes coexist in separate Curios slots on " + surface);
            check(Climbing.handsFree(mc.player), "real inventory hands remain empty on " + surface);
            check(!RopeClip.clipped(mc.player), "no clip required on " + surface);
            check(Climbing.gripsWall(mc.player), "empty hands grip " + surface);
            check(Climbing.virtualIceAxes(mc.player) == ice, "virtual hand models only on ice: " + surface);
            check(ClimbingClient.showsAxeHud(mc.player), "left/right click and cooldown HUD on " + surface);
            check(Math.abs(mc.player.getY() - originY) < .02, "idle hold stable on " + surface);
            capture(surface.replace(' ', '-') + "-idle");
            mc.options.keyJump.setDown(true); heldY = mc.player.getY();
        }
        if (ticks == 45) {
            check(Math.abs(mc.player.getY() - heldY) < .02, "space does not automatically climb " + surface);
            mc.options.keyJump.setDown(false); originY = mc.player.getY();
            check(click(false), "left click intercepted for " + surface);
            check(Climbing.CLIENT_SWINGS.lastHand() == 1, "left hand swing accepted on " + surface);
            click(false);
            check(Climbing.CLIENT_SWINGS.lastHand() == 1, "duplicate left click blocked on " + surface);
        }
        if (ticks == 47) capture(surface.replace(' ', '-') + "-left-cooldown");
        if (ticks == 57) {
            check(mc.player.getY() - originY > .7, "left click raises player on " + surface);
            check(click(true), "right click intercepted for " + surface);
            check(Climbing.CLIENT_SWINGS.lastHand() == 2, "right hand alternates on " + surface);
        }
        if (ticks == 59) capture(surface.replace(' ', '-') + "-right-cooldown");
        if (ticks == 70) {
            check(mc.player.getY() - originY > 1.5, "alternating clicks ascend " + surface);
            check(Climbing.handsFree(mc.player), "click climbing never inserts hand items on " + surface);
            damage = Climbing.wornAxes(mc.player).getDamageValue();
            check(damage == (ice ? 2 : 0), "tool durability charged only for ice: " + surface);
            heldY = mc.player.getY(); mc.options.keyShift.setDown(true);
        }
        if (ticks == 85) {
            check(heldY - mc.player.getY() > .5, "shift descends on " + surface);
            check(Climbing.wornAxes(mc.player).getDamageValue() == damage, "sliding adds no swing wear on " + surface);
            mc.options.keyShift.setDown(false);
            setup(phase + 1);
        }
    }

    private void gear(Minecraft mc) {
        boolean ice = phase == 3;
        String surface = ice ? "ice" : "unclipped rock without tools";
        if (ticks == 25) {
            check(!RopeClip.clipped(mc.player), "gear test is unclipped on " + surface);
            check(Climbing.gripsWall(mc.player), "initial empty hand grip on " + surface);
            if (!ice) check(Climbing.wornAxes(mc.player).isEmpty(), "rock climbing needs neither worn axes nor a clip");
            click(false);
        }
        if (ticks == 26) select(mc, 1);
        if (ticks == 35) {
            heldY = mc.player.getY();
            mc.options.keyJump.setDown(true); mc.options.keyShift.setDown(true);
        }
        if (ticks == 50) {
            check(Climbing.gearHang(mc.player), "piton selects hanging state on " + surface);
            check(Math.abs(mc.player.getY() - heldY) < .02, "piton blocks up and down on " + surface);
            check(mc.player.getMainHandItem().is(AgarthaBlocks.IRON_PITON.get().asItem()), "piton remains actual main hand item on " + surface);
            check(!ClimbingClient.showsAxeHud(mc.player), "gear hang hides active axe cooldowns on " + surface);
            check(!click(true) && !Climbing.trySwing(mc.player, InteractionHand.OFF_HAND, Climbing.CLIENT_SWINGS, mc.level.getGameTime()), "piton interaction is not stolen by climbing on " + surface);
            capture("piton-hang-" + (ice ? "ice" : "rock"));
            select(mc, 2);
        }
        if (ticks == 60) heldY = mc.player.getY();
        if (ticks == 75) {
            check(Climbing.gearHang(mc.player), "rope selects hanging state on " + surface);
            check(Math.abs(mc.player.getY() - heldY) < .02, "rope blocks up and down on " + surface);
            check(mc.player.getMainHandItem().is(AgarthaBlocks.EXPEDITION_ROPE.get().asItem()), "rope remains actual main hand item on " + surface);
            capture("rope-hang-" + (ice ? "ice" : "rock"));
            select(mc, 0); mc.options.keyJump.setDown(false); heldY = mc.player.getY();
        }
        if (ticks == 90) {
            check(!Climbing.gearHang(mc.player) && Climbing.handsFree(mc.player), "empty hotbar slot exits gear hang on " + surface);
            check(heldY - mc.player.getY() > .5, "empty hands restore shift descent on " + surface);
            mc.options.keyShift.setDown(false); originY = mc.player.getY();
            check(click(true), "click climbing resumes after gear on " + surface);
        }
        if (ticks == 104) {
            check(mc.player.getY() - originY > .7, "empty hands resume ascent after gear on " + surface);
            setup(phase + 1);
        }
    }

    private void breaking(Minecraft mc) {
        if (ticks == 30) {
            check(!Climbing.wornAxes(mc.player).isEmpty(), "nearly broken worn tools equipped");
            click(false);
        }
        if (ticks == 45) {
            check(Climbing.wornAxes(mc.player).isEmpty(), "accepted swing breaks worn tools");
            check(Climbing.handsFree(mc.player), "broken worn tools never leave phantom hand items");
            check(!Climbing.gripsWall(mc.player) && !Climbing.virtualIceAxes(mc.player), "broken tools release ice grip and models");
            check(!ClimbingClient.showsAxeHud(mc.player), "broken tools clear axe HUD");
            capture("broken-worn-tools"); setup(7);
        }
    }

    /** Screenshots of the picks in both hands: worn tools on ice, then the paired axes held. */
    private void rendering(Minecraft mc) {
        if (ticks == 30) {
            check(Climbing.virtualIceAxes(mc.player) && Climbing.wornPicksVisible(mc.player), "worn tools show a pick in each hand on ice");
            check(bothPicks(mc), "worn tools draw an ice axe in both hands");
            capture("render-worn-first-person");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        }
        if (ticks == 36) {
            capture("render-worn-third-person");
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            server(p -> { CuriosCompat.equip(p, "climbing_tool", ItemStack.EMPTY);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get())); });
        }
        if (ticks == 46) {
            check(mc.player.getMainHandItem().is(AgarthaItems.PAIRED_ICE_AXES.get()) && Climbing.wornAxes(mc.player).isEmpty(), "paired axes held in the main hand");
            check(Climbing.twoAxes(mc.player) && Climbing.gripsWall(mc.player), "held paired axes grip ice");
            check(bothPicks(mc), "held paired axes draw an ice axe in both hands");
            capture("render-held-paired-first-person");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        }
        if (ticks == 52) {
            capture("render-held-paired-third-person");
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        }
        if (ticks == 80) { capture("render-held-paired-first-person-settled"); finish(); }
    }

    private static boolean bothPicks(Minecraft mc) {
        var axe = AgarthaItems.ICE_AXE.get();
        return Climbing.displayedHandItem(mc.player, mc.player.getMainHandItem()).is(axe)
                && Climbing.displayedHandItem(mc.player, mc.player.getOffhandItem()).is(axe);
    }

    private boolean click(boolean right) {
        var mc = Minecraft.getInstance();
        var input = new InputEvent.InteractionKeyMappingTriggered(right ? 1 : 0,
                right ? mc.options.keyUse : mc.options.keyAttack, InteractionHand.MAIN_HAND);
        NeoForge.EVENT_BUS.post(input);
        return input.isCanceled();
    }

    private void select(Minecraft mc, int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(slot));
    }

    private void setup(int next) {
        var mc = Minecraft.getInstance();
        phase = next; ticks = 0; ready = false; preparation = next == 1 ? 1 : 0;
        mc.options.keyJump.setDown(false); mc.options.keyShift.setDown(false);
        Climbing.CLIENT_SWINGS.reset();
        server(p -> {
            var level = p.level(); RopeClip.unclip(p, null);
            p.getInventory().clearContent(); p.getInventory().setSelectedSlot(0);
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.gameMode.changeGameModeForPlayer(next == 1 ? GameType.CREATIVE : GameType.SURVIVAL);
            if (next == 1) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
            p.setHealth(20); Climbing.setStamina(p, Climbing.MAX_STAMINA);
            boolean rock = next == 2 || next == 4;
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                level.setBlock(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 100; y < 125; y++) level.setBlock(new BlockPos(x, y, z),
                        x == 1 ? (rock ? Blocks.COBBLESTONE : Blocks.PACKED_ICE).defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            p.getInventory().setItem(1, new ItemStack(AgarthaBlocks.IRON_PITON.get(), 4));
            p.getInventory().setItem(2, new ItemStack(AgarthaBlocks.EXPEDITION_ROPE.get(), 16));
            ItemStack tools = next == 4 || next == 5 ? ItemStack.EMPTY : new ItemStack(AgarthaItems.PAIRED_ICE_AXES.get());
            if (next == 6) tools.setDamageValue(tools.getMaxDamage() - 1);
            String result = CuriosCompat.equip(p, "climbing_tool", tools);
            if (!tools.isEmpty()) check(result.isEmpty(), "server equips functional climbing tool slot, phase " + next + ": " + result);
            CuriosCompat.equip(p, "belt", new ItemStack(AgarthaItems.CLIMBING_CLIP.get()));
            p.teleportTo(level, .5, 110, .5, java.util.Set.of(), -90, 0, true); p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance(); p.setOnGround(false);
            ready = true;
        });
    }

    private void server(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> action) {
        var mc = Minecraft.getInstance(); var server = mc.getSingleplayerServer(); var id = mc.player.getUUID();
        server.execute(() -> { var p = server.getPlayerList().getPlayer(id); if (p != null) action.accept(p); });
    }

    private synchronized void check(boolean ok, String name) {
        failed |= !ok; results.add((ok ? "PASS: " : "FAIL: ") + name);
        dev.agartha.Agartha.LOGGER.info("[ClimbingAxesFeatureCheck] {}", results.getLast());
        writeProgress();
    }

    private synchronized void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (finished || !ready || mc.player == null) return;
        frames.add(phase + "," + ticks + "," + mc.player.getX() + "," + mc.player.getY() + "," + mc.player.getZ()
                + "," + Climbing.clientStamina + "," + Climbing.gripsWall(mc.player) + "," + Climbing.gearHang(mc.player)
                + "," + Climbing.virtualIceAxes(mc.player) + "," + ClimbingClient.showsAxeHud(mc.player)
                + "," + mc.player.getMainHandItem().getItem() + "," + mc.player.getOffhandItem().getItem()
                + "," + Climbing.wornAxes(mc.player).getDamageValue());
    }

    private void capture(String name) {
        pendingCaptures++;
        net.minecraft.client.Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget(), image -> {
            try (image) { image.writeToFile(out.resolve(name + ".png")); }
            catch (Exception e) { check(false, "screenshot " + name + ": " + e); }
            finally { pendingCaptures--; }
        });
    }

    private synchronized void writeProgress() {
        try { Files.write(out.resolve("results.txt"), results); Files.write(out.resolve("camera.csv"), frames); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private void finish() {
        if (pendingCaptures > 0) { finishRequested = true; return; }
        finished = true; var mc = Minecraft.getInstance();
        mc.options.keyJump.setDown(false); mc.options.keyShift.setDown(false);
        writeProgress();
        try { Files.writeString(out.resolve("status.txt"), failed ? "FAIL\n" : "PASS\n"); }
        catch (Exception e) { throw new IllegalStateException(e); }
        mc.stop();
    }
}
