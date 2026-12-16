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
 *  in the hotbar and inventory, plus a report of the compass's target. With
 *  -Dagartha.itemCheck.subject=lanternfruit it holds Lanternfruit instead and plants its four
 *  growth stages on farmland in front of the player. */
final class ItemRenderCheck {
    private final Path out;
    private final List<String> report = new ArrayList<>();
    private int stage;
    private int ticks;
    private boolean capturing;
    private String pending;

    private final boolean lanternfruit = "lanternfruit".equals(System.getProperty("agartha.itemCheck.subject", ""));
    /** -Dagartha.itemCheck.subject=keeperlight: enters the Keeper lesson dream, saves the dark
     *  labyrinth, casts Light on oneself and saves it again. */
    private final boolean keeperLight = "keeperlight".equals(System.getProperty("agartha.itemCheck.subject", ""));
    /** -Dagartha.itemCheck.subject=mirror: enters the mirror trial and saves three views along it. */
    private final boolean mirror = "mirror".equals(System.getProperty("agartha.itemCheck.subject", ""));
    /** -Dagartha.itemCheck.subject=atlantis: on seed 12345, saves views of the city /locate finds there,
     *  from a boat, along an avenue, at the dome door and in the spring lock's dry room. */
    private final boolean atlantis = "atlantis".equals(System.getProperty("agartha.itemCheck.subject", ""));
    private net.minecraft.core.BlockPos atlantisCorner;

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
            if (client.isGameLoadFinished()) skipOnboarding(client);
            if (!client.isGameLoadFinished() || !(client.screen instanceof TitleScreen)) return;
            stage = 1;
            client.options.pauseOnLostFocus = false;
            var settings = new LevelSettings("Polar Compass Check", GameType.CREATIVE,
                    LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("compass_check", settings, new WorldOptions(atlantis ? 12345L : 24680L, atlantis, false),
                    WorldPresets::createNormalWorldDimensions, client.screen);
            return;
        }
        var server = client.getSingleplayerServer();
        if (server != null && client.screen instanceof PauseScreen) client.setScreen(null);
        if (client.player == null || server == null || capturing) return;
        ticks++;
        if (keeperLight) {
            keeperLightTick(client, server);
            return;
        }
        if (mirror) {
            mirrorTick(client, server);
            return;
        }
        if (atlantis) {
            atlantisTick(client, server);
            return;
        }
        switch (stage) {
            case 1 -> {
                var id = client.player.getUUID();
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    if (lanternfruit) {
                        var level = player.level();
                        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                                net.minecraft.resources.Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "lanternfruit"));
                        player.getInventory().setItem(0, new ItemStack(item, 16));
                        player.getInventory().setItem(1, new ItemStack(dev.agartha.registry.AgarthaBlocks.LANTERNFRUIT.get().asItem()));
                        // Daylight; four stages in a row three blocks north of the player.
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                        player.teleportTo(player.getX(), player.getY(), player.getZ());
                        var base = player.blockPosition().north(3);
                        for (int age = 0; age < 4; age++) {
                            // On the real ground: the surface may dip or rise beside the player.
                            var at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                    base.east(age * 2 - 3));
                            level.setBlock(at.below(), net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState()
                                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.MOISTURE, 7), 2);
                            level.setBlock(at, dev.agartha.registry.AgarthaBlocks.LANTERNFRUIT.get().getStateForAge(age), 2);
                            for (int y = 1; y < 4; y++) level.setBlock(at.above(y), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                            report.add("planted age " + age + " at " + at + ": " + level.getBlockState(at));
                        }
                        // Face the row (north, looking down) with a command, so the client turns too.
                        server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "tp @s ~ ~ ~ 180 30");
                    } else {
                        player.getInventory().setItem(0, new ItemStack(AgarthaItems.POLAR_COMPASS.get()));
                        player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.COMPASS));
                    }
                    player.getInventory().setSelectedSlot(0);
                    if (!lanternfruit) player.setXRot(20);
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
                client.setScreen(new InventoryScreen(client.player));
                ticks = 0;
                stage = 5;
            }
            case 5 -> { if (ticks > 20) { pending = "inventory"; stage = 6; } }
            case 7 -> {
                client.setScreen(null);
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

    private void mirrorTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        switch (stage) {
            case 1 -> {
                if (ticks < 100) return;
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    player.setGameMode(GameType.SURVIVAL);
                    dev.agartha.boss.DreamEncounterManager.debugStart(player, "mirror");
                    dev.agartha.boss.DreamEncounterManager.choose(player, dev.agartha.boss.DreamEncounterManager.sessionId(player), 1);
                });
                stage = 2;
                ticks = 0;
            }
            // Through the intro, then long enough to render: the start of the corridor.
            case 2 -> { if (ticks > 300) { report("start", client, server); pending = "mirror_start"; stage = 3; } }
            case 4 -> { walk(server, id, 20); ticks = 0; stage = 5; }
            case 5 -> { if (ticks > 60) { report("z20", client, server); pending = "mirror_z20"; stage = 6; } }
            case 7 -> { walk(server, id, 50); ticks = 0; stage = 8; }
            case 8 -> { if (ticks > 60) { report("z50", client, server); pending = "mirror_z50"; stage = 9; } }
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

    /** Views of Atlantis: positions relative to the site's corner. */
    private static final double[][] ATLANTIS_VIEWS = {
            {208, -1, 438, 180, 6},    // from a boat south of the city: the lighthouses over the water
            {400, 96, 400, 135, 30},   // just under the surface in the south-east corner: the whole basin, deep below
            {208, 53, 400, 180, 20},   // on the south rim: down into the basin, the city stepping up in the middle
            {208, 22, 326, 180, 10},   // on the harbour terrace: the south gate's stair down from the city
            {230, 21, 310, -90, 4},    // on the harbour terrace, east along the quay and the warehouses
            {48, 55, 215, 0, 40},      // over the colosseum in the temple district
            {250, 30, 368, 90, 30},    // over the garden district's villas
            {208, 12, 66, 180, 5},     // along the avenue through the apartment district
            {368, 28, 214, 0, 25},     // over the artisans' workshops and yards
            {144, 52, 238, 90, 35},    // over the theatre's orchestra, toward its lit seats
            {208, 31, 262, 180, 2},    // the south avenue at street height, toward the acropolis
            {208, 59, 268, 180, 8},    // on the floating promenade, toward the halo and the dome
            {376, 16, 376, 135, 25},   // in the south-east corner park, toward its round temple
            {178, 50, 165, 180, 42},   // on the nymphaeum gallery, down over the cascade, its sluices and the lever row
            {388, 34, 330, 180, 10},   // in the east districts, north along the crater's side
            {300, 40, 392, -100, 25},  // over the south-east districts, toward the crater's corner
            {150, 44, 480, 160, 14},   // on the seabed south of the city, down the long slope into the crater
            {226, 12, 412, 160, -8},   // at the outer wall's foot outside the south gate
            {252, 52, 252, 135, 40},   // over the south-east corner of the acropolis stoa
            {120, 40, 150, -60, 20},   // over the lower city's roofs, toward the gables
    };
    private static final String[] ATLANTIS_NAMES = {"atlantis_boat", "atlantis_overview", "atlantis_rim",
            "atlantis_gate_stairs", "atlantis_harbour", "atlantis_colosseum", "atlantis_villas", "atlantis_insulae",
            "atlantis_artisans", "atlantis_theatre", "atlantis_avenue", "atlantis_promenade", "atlantis_park", "atlantis_nymphaeum",
            "atlantis_crater_side", "atlantis_crater_corner", "atlantis_crater_outside",
            "atlantis_outer_wall", "atlantis_stoa_corner", "atlantis_gables"};

    private void atlantisTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        if (stage == 1) {
            if (ticks < 100) return;
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null) return;
                // The city /locate finds on seed 12345 (tools/validate_seed.sh 12345 atlantis).
                atlantisCorner = new net.minecraft.core.BlockPos(9456, 0, -5168);
                report.add("corner " + atlantisCorner);
                var commands = server.getCommands();
                var source = server.createCommandSourceStack();
                commands.performPrefixedCommand(source, "gamemode spectator " + player.getScoreboardName());
                // AGARTHA_ATLANTIS_DARK: as a player sees it, without night vision (the lighting check).
                if (System.getenv("AGARTHA_ATLANTIS_DARK") == null) {
                    commands.performPrefixedCommand(source, "effect give " + player.getScoreboardName() + " minecraft:night_vision infinite 0 true");
                    commands.performPrefixedCommand(source, "effect give " + player.getScoreboardName() + " minecraft:conduit_power infinite 0 true");
                }
            });
            stage = 2;
            ticks = 0;
            return;
        }
        int view = (stage - 2) / 3;
        if (view >= ATLANTIS_VIEWS.length) {
            if (stage == 2 + 3 * ATLANTIS_VIEWS.length) {
                try {
                    Files.write(out.resolve("report.txt"), report);
                    Files.createFile(out.resolve("complete"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                stage++;
                client.stop();
            }
            return;
        }
        switch ((stage - 2) % 3) {
            case 0 -> {
                if (atlantisCorner == null) {
                    if (ticks > 200) { report.add("no corner"); stage = 2 + 3 * ATLANTIS_VIEWS.length; }
                    return;
                }
                double[] v = ATLANTIS_VIEWS[view];
                var c = atlantisCorner;
                int sea = 105;
                double y = v[1] < 0 ? sea + 3 : c.getY() + v[1];
                server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                        String.format(java.util.Locale.ROOT, "execute as %s in agartha:agartha run tp @s %.1f %.1f %.1f %.0f %.0f",
                                client.player.getScoreboardName(), c.getX() + v[0] + 0.5, y, c.getZ() + v[2] + 0.5, v[3], v[4])));
                ticks = 0;
                stage++;
            }
            case 1 -> {
                // The first view waits for the city to generate; later ones only to render.
                if (ticks > (view == 0 ? 600 : 160)) {
                    report.add(ATLANTIS_NAMES[view] + ": " + client.level.dimension().identifier() + " " + client.player.blockPosition()
                            + " in water=" + client.player.isInWater() + " clear view=" + AtlantisView.inside());
                    pending = ATLANTIS_NAMES[view];
                    stage++;
                }
            }
            default -> { }
        }
    }

    private void walk(net.minecraft.server.MinecraftServer server, java.util.UUID id, int z) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) return;
            var o = dev.agartha.boss.DreamArena.origin(dev.agartha.boss.DreamEncounterManager.progress(player).slot);
            player.teleportTo(o.getX() + .5, o.getY() + 1, o.getZ() + .5 + z);
        });
    }

    private void report(String label, Minecraft client, net.minecraft.server.MinecraftServer server) {
        var pos = client.player.blockPosition().above();
        report.add(label + ": client " + client.level.dimension().identifier() + " pos=" + pos
                + " sky=" + client.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos)
                + " block=" + client.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos)
                + " darkLesson=" + dev.agartha.client.dream.DreamClient.darkLessonWorld()
                + " darkLessonLevel=" + dev.agartha.client.dream.DreamClient.darkLessonLevel()
                + " shaderDim=" + dev.agartha.client.dream.DreamClient.shaderLightDim());
    }

    private void keeperLightTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        switch (stage) {
            case 1 -> {
                if (ticks < 100) return;
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    player.setGameMode(GameType.SURVIVAL);
                    dev.agartha.boss.DreamEncounterManager.debugStart(player, "lesson_keeper");
                    dev.agartha.boss.DreamEncounterManager.choose(player, dev.agartha.boss.DreamEncounterManager.sessionId(player), 1);
                });
                stage = 2;
                ticks = 0;
            }
            case 2 -> {
                // Into the running lesson, then long enough for the labyrinth to render.
                if (!dev.agartha.client.dream.DreamClient.darkLessonWorld()) { ticks = 0; return; }
                if (ticks == 1) report.add("dark lesson world reached");
                if (ticks > 200) {
                    server.execute(() -> {
                        ServerPlayer player = server.getPlayerList().getPlayer(id);
                        if (player != null) report.add("status: " + dev.agartha.boss.DreamEncounterManager.status(player)
                                + " pos=" + player.blockPosition() + " blockLight=" + player.level().getBrightness(
                                net.minecraft.world.level.LightLayer.BLOCK, player.blockPosition().above())
                                + " skyLight=" + player.level().getBrightness(
                                net.minecraft.world.level.LightLayer.SKY, player.blockPosition().above())
                                + " skyLightClient=" + client.level.getBrightness(
                                net.minecraft.world.level.LightLayer.SKY, player.blockPosition().above())
                                + " clientDim=" + client.level.dimension().identifier());
                        if (player != null) {
                            var level = player.level();
                            int air = 0, lit = 0, clientLit = 0;
                            java.util.Map<Integer, Integer> byY = new java.util.TreeMap<>();
                            var o = dev.agartha.boss.DreamArena.origin(dev.agartha.boss.DreamEncounterManager.progress(player).slot);
                            report.add("arena origin " + o);
                            for (var pos : net.minecraft.core.BlockPos.betweenClosed(o.offset(-20, 1, -20), o.offset(20, 3, 26))) {
                                if (!level.getBlockState(pos).isAir()) continue;
                                air++;
                                if (level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) > 0) {
                                    lit++;
                                    byY.merge(pos.getY(), 1, Integer::sum);
                                }
                                if (client.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) > 0) clientLit++;
                            }
                            report.add("maze air " + air + " sky-lit server " + lit + " client " + clientLit + " by y " + byY);
                            int roofSolid = 0, roofCells = 0, roofSky = 0;
                            for (var pos : net.minecraft.core.BlockPos.betweenClosed(o.offset(-20, 4, -20), o.offset(20, 6, 26))) {
                                roofCells++;
                                if (level.getBlockState(pos).canOcclude()) roofSolid++;
                                if (level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) > 0) roofSky++;
                            }
                            report.add("roof cells " + roofCells + " solid " + roofSolid + " sky>0 " + roofSky
                                    + " above-roof sky " + level.getBrightness(net.minecraft.world.level.LightLayer.SKY, o.offset(0, 8, 0))
                                    + " lightEngine pending " + level.getChunkSource().getLightEngine().hasLightWork());
                        }
                    });
                    pending = "dark";
                    stage = 3;
                }
            }
            case 4 -> {
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    try {
                        // The self cast itself, as the lesson's lent Light runs it.
                        var cast = dev.agartha.vril.Spells.class.getDeclaredMethod("applySelf",
                                net.minecraft.server.level.ServerLevel.class, ServerPlayer.class, String.class, float.class);
                        cast.setAccessible(true);
                        cast.invoke(null, player.level(), player, "light",
                                dev.agartha.boss.DreamLessons.magnitude(player, "light", 1F));
                    } catch (ReflectiveOperationException e) {
                        report.add("cast failed: " + e);
                    }
                });
                ticks = 0;
                stage = 5;
            }
            case 5 -> {
                if (ticks == 30) {
                    server.execute(() -> {
                        ServerPlayer player = server.getPlayerList().getPlayer(id);
                        if (player == null) return;
                        var level = player.level();
                        java.util.List<String> lights = new ArrayList<>();
                        for (var pos : net.minecraft.core.BlockPos.betweenClosed(player.blockPosition().offset(-3, -2, -3),
                                player.blockPosition().offset(3, 3, 3))) {
                            if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                                lights.add(pos + "=" + level.getBlockState(pos).getValue(net.minecraft.world.level.block.LightBlock.LEVEL));
                            }
                        }
                        report.add("after cast: light blocks " + lights + " blockLight at eye="
                                + level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, net.minecraft.core.BlockPos.containing(player.getEyePosition()))
                                + " lantern glow=" + player.hasEffect(dev.agartha.registry.AgarthaMagic.LANTERN_GLOW));
                    });
                }
                if (ticks > 40) { pending = "lit"; stage = 6; }
            }
            case 7 -> {
                // Look down a corridor wall-on too: turn and capture once more while the light lasts.
                client.player.setYRot(client.player.getYRot() + 90F);
                ticks = 0;
                stage = 8;
            }
            case 8 -> { if (ticks > 10) { pending = "lit_turned"; stage = 9; } }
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

    /** A fresh game directory opens on the accessibility onboarding screen ("press Enter to
     *  enable the narrator"), which would wait forever for a key: skip it to the title screen. */
    static void skipOnboarding(Minecraft client) {
        if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
            client.options.onboardAccessibility = false;
            client.options.save();
            client.setScreen(new TitleScreen());
        }
    }

    private void frame(RenderFrameEvent.Post event) {
        if (pending == null || capturing) return;
        Minecraft client = Minecraft.getInstance();
        String name = pending;
        pending = null;
        capturing = true;
        Path destination = out.resolve(name + ".png");
        Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> {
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
