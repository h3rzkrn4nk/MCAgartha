package dev.agartha.client.vril;

import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilRegistries;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Opt-in glyph-wheel screenshots and input/network check in a disposable flat world. */
public final class GlyphWheelRenderCheck {
    private final Path out;
    private int stage;
    private int ticks;
    private String pending;
    private boolean finished;
    private long deadline;
    private static final List<ResourceLocation> SPELL = List.of(id("self"), id("light"));

    private GlyphWheelRenderCheck(Path out) { this.out = out; }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("agartha", path); }

    public static void register() {
        String directory = System.getProperty("agartha.guiCheck", "");
        if (directory.isEmpty()) return;
        var check = new GlyphWheelRenderCheck(Path.of(directory));
        NeoForge.EVENT_BUS.addListener(check::tick);
        NeoForge.EVENT_BUS.addListener(check::frame);
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || pending != null) return;
        var client = Minecraft.getInstance();
        if (stage == 0) {
            if (!client.isGameLoadFinished() || !(client.screen instanceof TitleScreen)) return;
            stage = 1;
            deadline = System.currentTimeMillis() + 300_000;
            client.options.pauseOnLostFocus = false;
            client.options.guiScale().set(2);
            client.resizeDisplay();
            var settings = new LevelSettings("Glyph Wheel Check", GameType.CREATIVE, false,
                    net.minecraft.world.Difficulty.PEACEFUL, true, new net.minecraft.world.level.GameRules(),
                    WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("glyph_wheel_check", settings,
                    new WorldOptions(24680L, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), client.screen);
            return;
        }
        if (System.currentTimeMillis() > deadline) throw new IllegalStateException("Glyph wheel check timed out");
        var server = client.getSingleplayerServer();
        if (client.player == null || server == null) return;
        if (++ticks < 20) return;
        ticks = 0;
        switch (stage) {
            case 1 -> {
                if (client.screen != null) return;
                var uuid = client.player.getUUID();
                server.execute(() -> {
                    var player = server.getPlayerList().getPlayer(uuid);
                    if (player == null) throw new IllegalStateException("Player unavailable");
                    var data = Spells.data(player);
                    player.registryAccess().registryOrThrow(VrilRegistries.GLYPH).keySet().forEach(data::learn);
                    data.setSlot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0, SPELL);
                    Spells.sync(player);
                });
                stage = 2;
            }
            case 2 -> { client.setScreen(new GlyphWheelScreen()); pending = "forms-scale2"; stage = 3; }
            case 3 -> { choose(Glyph.Kind.FORM, "self"); pending = "effects-scale2"; stage = 4; }
            case 4 -> { choose(Glyph.Kind.EFFECT, "light"); pending = "modifiers-scale2"; stage = 5; }
            case 5 -> { client.screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0); stage = 6; }
            case 6 -> {
                if (!Spells.data(client.player).prepared().equals(SPELL)) throw new IllegalStateException("Drawn spell did not bind");
                client.options.guiScale().set(3);
                client.resizeDisplay();
                client.setScreen(new GlyphWheelScreen());
                pending = "forms-scale3";
                stage = 7;
            }
            case 7 -> { choose(Glyph.Kind.FORM, "projectile"); pending = "effects-locked"; stage = 8; }
            case 8 -> { client.screen.keyPressed(GLFW.GLFW_KEY_1, 0, 0); stage = 9; }
            case 9 -> {
                if (client.screen != null || !Spells.data(client.player).prepared().equals(SPELL))
                    throw new IllegalStateException("Saved spell did not bind");
                try { Files.writeString(out.resolve("complete"), "Glyph selection and saved-slot binding passed at GUI scales 2 and 3.\n"); }
                catch (java.io.IOException e) { throw new IllegalStateException(e); }
                finished = true;
                client.stop();
            }
            default -> { }
        }
    }

    private static void choose(Glyph.Kind kind, String path) {
        var client = Minecraft.getInstance();
        var registry = client.level.registryAccess().registryOrThrow(VrilRegistries.GLYPH);
        var choices = registry.holders().filter(h -> h.value().kind() == kind)
                .map(h -> h.key().location()).sorted().toList();
        int index = choices.indexOf(id(path));
        if (index < 0) throw new IllegalStateException("Missing glyph: " + path);
        int segment = Math.round((float) index * 12 / choices.size()) % 12;
        var screen = (GlyphWheelScreen) client.screen;
        double radius = Math.min(200, screen.height - 48) * 95.0 / 256;
        double angle = Math.toRadians(segment * 30.0 - 90);
        screen.mouseClicked(screen.width / 2.0 + Math.cos(angle) * radius,
                screen.height / 2.0 + Math.sin(angle) * radius, 0);
    }

    private void frame(RenderFrameEvent.Post event) {
        if (pending == null) return;
        var client = Minecraft.getInstance();
        try (var image = net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            image.writeToFile(out.resolve(pending + ".png"));
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
        pending = null;
    }
}
