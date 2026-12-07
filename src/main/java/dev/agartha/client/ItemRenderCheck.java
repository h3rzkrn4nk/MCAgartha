package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaItems;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opt-in client check (-Dagartha.itemCheck=<dir>): creates a test world, puts the Polar
 *  Compass in the player's hand, and saves screenshots of it held in first person and shown
 *  in the hotbar and inventory, plus a report of the compass's target. */
final class ItemRenderCheck {
    private final Path out;
    private final List<String> report = new ArrayList<>();
    private int stage;
    private int ticks;
    private boolean capturing;
    private String pending;

    private ItemRenderCheck(Path out) { this.out = out; }

    static void register() {
        String directory = System.getProperty("agartha.itemCheck", "");
        if (directory.isEmpty()) return;
        var check = new ItemRenderCheck(Path.of(directory));
        NeoForge.EVENT_BUS.addListener(check::tick);
        NeoForge.EVENT_BUS.addListener(check::frame);
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (stage == 0) {
            if (!client.isGameLoadFinished() || !(client.gui.screen() instanceof TitleScreen)) return;
            stage = 1;
            client.options.pauseOnLostFocus = false;
            var settings = new LevelSettings("Polar Compass Check", GameType.CREATIVE,
                    LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("compass_check", settings, new WorldOptions(24680L, false, false),
                    WorldPresets::createNormalWorldDimensions, client.gui.screen());
            return;
        }
        var server = client.getSingleplayerServer();
        if (server != null && client.gui.screen() instanceof PauseScreen) client.gui.setScreen(null);
        if (client.player == null || server == null || capturing) return;
        ticks++;
        switch (stage) {
            case 1 -> {
                var id = client.player.getUUID();
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    player.getInventory().setItem(0, new ItemStack(AgarthaItems.POLAR_COMPASS.get()));
                    player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.COMPASS));
                    player.getInventory().setSelectedSlot(0);
                    player.setXRot(20);
                });
                stage = 2;
                ticks = 0;
            }
            // Wait for terrain and at least a few compass updates (every 10 ticks).
            case 2 -> { if (ticks > 200) { pending = "hand"; stage = 3; } }
            case 4 -> {
                ItemStack held = client.player.getInventory().getItem(0);
                report.add("slot0=" + held.getItem() + " name=" + held.getHoverName().getString()
                        + " tracker=" + held.get(DataComponents.LODESTONE_TRACKER)
                        + " player=" + client.player.blockPosition());
                client.gui.setScreen(new InventoryScreen(client.player));
                ticks = 0;
                stage = 5;
            }
            case 5 -> { if (ticks > 20) { pending = "inventory"; stage = 6; } }
            case 7 -> {
                client.gui.setScreen(null);
                client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                ticks = 0;
                stage = 8;
            }
            case 8 -> { if (ticks > 20) { pending = "third_person"; stage = 9; } }
            case 10 -> {
                try {
                    Files.write(out.resolve("report.txt"), report);
                    Files.createFile(out.resolve("complete"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                stage = 11;
                client.stop();
            }
            default -> { }
        }
    }

    private void frame(RenderFrameEvent.Post event) {
        if (pending == null || capturing) return;
        Minecraft client = Minecraft.getInstance();
        String name = pending;
        pending = null;
        capturing = true;
        Path destination = out.resolve(name + ".png");
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(destination);
            } catch (IOException e) {
                throw new IllegalStateException("Could not save " + destination, e);
            }
            Agartha.LOGGER.info("[ItemRenderCheck] captured {}", destination.getFileName());
            client.execute(() -> { capturing = false; stage++; });
        });
    }
}
