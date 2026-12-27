package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.entity.SkyWhale;
import dev.agartha.entity.WhaleDeck;
import dev.agartha.entity.WhaleHelmBlock;
import dev.agartha.network.WhaleDeckActionPayload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opt-in client check (-Dagartha.whaleDeckCheck=&lt;dir&gt;), main's {@code itemCheck.subject=whaledeck}: stands on a
 *  built-up whale deck while the whale swims and turns, uses its blocks, takes the helm, and saves a report and pictures. */
final class WhaleDeckCheck {
    private final Path out;
    private final List<String> report = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    private int stage, ticks, swum;
    private boolean capturing;
    private String pending;
    private volatile java.util.UUID whale;

    private WhaleDeckCheck(Path out) { this.out = out; }

    static void register() {
        String directory = System.getProperty("agartha.whaleDeckCheck", "");
        if (directory.isEmpty()) return;
        var check = new WhaleDeckCheck(Path.of(directory));
        NeoForge.EVENT_BUS.addListener(check::tick);
        NeoForge.EVENT_BUS.addListener(check::frame);
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (stage == 0) {
            if (client.isGameLoadFinished()) ItemRenderCheck.skipOnboarding(client);
            if (!client.isGameLoadFinished() || !(client.screen instanceof TitleScreen)) return;
            stage = 1;
            client.options.pauseOnLostFocus = false;
            var settings = new LevelSettings("Whale Deck Check", GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(),
                    WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("deck_check", settings, new WorldOptions(24680L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), client.screen);
            return;
        }
        var server = client.getSingleplayerServer();
        if (server != null && client.screen instanceof PauseScreen) client.setScreen(null);
        if (client.player == null || server == null || capturing) return;
        ticks++;
        step(client, server);
    }

    private static WhaleDeckActionPayload useDeckTop(int whaleId, BlockPos cell) {
        Vec3 hit = Vec3.atCenterOf(cell).add(0, WhaleDeck.DECK_Y + 0.5, 0);
        return new WhaleDeckActionPayload(whaleId, false, cell, Direction.UP, hit);
    }

    private static final BlockPos FURNACE = new BlockPos(2, 0, -2);
    private static final BlockPos DOOR = new BlockPos(2, 0, -1);
    private static final BlockPos BED = new BlockPos(2, 0, 0);
    private static final BlockPos LAMP = new BlockPos(-2, 0, -1);
    private static final BlockPos LEVER = new BlockPos(-2, 0, -2);

    private volatile long furnaceStart;
    private static final Vec3 OBSERVED = new Vec3(-1.5, WhaleDeck.DECK_Y, 2.5);
    private net.minecraft.client.player.RemotePlayer observerTarget;

    private void fitDeck(ServerPlayer player, SkyWhale whale) {
        var plot = java.util.Objects.requireNonNull(whale.plot());
        var blocks = java.util.Map.of(FURNACE, Blocks.FURNACE, DOOR, Blocks.OAK_DOOR, BED, Blocks.RED_BED,
                LAMP, Blocks.REDSTONE_LAMP, LEVER, Blocks.LEVER);
        player.getInventory().selected = 0;
        for (var entry : blocks.entrySet()) {
            player.getInventory().setItem(0, new ItemStack(entry.getValue()));
            whale.deckAction(player, useDeckTop(whale.getId(), entry.getKey().below()));
        }
        player.getInventory().setItem(0, ItemStack.EMPTY);
        whale.deckAction(player, useDeckTop(whale.getId(), DOOR));
        whale.deckAction(player, useDeckTop(whale.getId(), LEVER));
        if (plot.level().getBlockEntity(plot.toPlot(FURNACE)) instanceof net.minecraft.world.Container furnace) {
            furnaceStart = plot.level().getGameTime();
            furnace.setItem(0, new ItemStack(Items.RAW_IRON));
            furnace.setItem(1, new ItemStack(Items.COAL));
        }
        report.add("door=" + whale.deck().get(DOOR.above()) + " lamp=" + whale.deck().get(LAMP)
                + " bed=" + whale.deck().get(BED));
    }

    private void step(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        switch (stage) {
            case 1 -> {
                if (ticks < 100) return;
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                    player.setGameMode(GameType.SURVIVAL);
                    var level = player.serverLevel();
                    var ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
                    var w = dev.agartha.registry.AgarthaEntities.SKY_WHALE.get().create(level);
                    w.moveTo(ground.getX() + .5, ground.getY() + 20, ground.getZ() + .5, 0F, 0F);
                    w.setNoAi(true);
                    w.setHarnessed(true);
                    var deck = new WhaleDeck();
                    var planks = Blocks.OAK_PLANKS.defaultBlockState();
                    var fence = Blocks.OAK_FENCE.defaultBlockState();
                    for (int z = WhaleDeck.MIN_Z; z < WhaleDeck.MAX_Z; z++) {
                        deck.put(new BlockPos(WhaleDeck.MIN_X, 0, z), fence);
                        deck.put(new BlockPos(WhaleDeck.MAX_X - 1, 0, z), fence);
                    }
                    for (int x = -3; x <= 3; x++) deck.put(new BlockPos(x, 0, 5), planks);
                    deck.put(new BlockPos(-3, 1, 5), Blocks.LANTERN.defaultBlockState());
                    deck.put(new BlockPos(2, 0, 2), Blocks.OAK_SLAB.defaultBlockState());
                    deck.put(new BlockPos(-2, 0, 1), Blocks.OAK_STAIRS.defaultBlockState());
                    deck.put(WhaleDeck.DEFAULT_HELM, dev.agartha.registry.AgarthaBlocks.WHALE_HELM.get().defaultBlockState()
                            .setValue(WhaleHelmBlock.FACING, Direction.SOUTH));
                    // Storage and a crafting table near the player, and a stub of wall and a pane run.
                    var south = Direction.SOUTH;
                    deck.put(new BlockPos(2, 0, -5), Blocks.CHEST.defaultBlockState()
                            .setValue(ChestBlock.FACING, south));
                    deck.put(new BlockPos(3, 0, -5), Blocks.BARREL.defaultBlockState());
                    deck.put(new BlockPos(4, 0, -5), Blocks.ENDER_CHEST.defaultBlockState()
                            .setValue(EnderChestBlock.FACING, south));
                    deck.put(new BlockPos(-3, 0, -5), Blocks.CRAFTING_TABLE.defaultBlockState());
                    for (int x = -6; x <= -4; x++) deck.put(new BlockPos(x, 0, -3), Blocks.COBBLESTONE_WALL.defaultBlockState());
                    for (int x = 4; x <= 6; x++) deck.put(new BlockPos(x, 0, -3), Blocks.GLASS_PANE.defaultBlockState());
                    // A fence pen for the sheep.
                    for (int x = -5; x <= -2; x++)
                        for (int z = -9; z <= -6; z++)
                            if (x == -5 || x == -2 || z == -9 || z == -6)
                                deck.put(new BlockPos(x, 0, z), Blocks.OAK_FENCE.defaultBlockState());
                    level.addFreshEntity(w);
                    // The plot owns the blocks. Let vanilla connect the fences, walls and panes.
                    var plot = java.util.Objects.requireNonNull(w.plot(), "Missing whale deck plot");
                    for (var cell : deck.cells()) {
                        var pos = plot.toPlot(cell.pos());
                        plot.level().setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(cell.state(), plot.level(), pos));
                    }
                    whale = w.getUUID();
                    var on = w.frame().toWorld(new Vec3(0.5, WhaleDeck.DECK_Y + 0.05, -2.5));
                    player.teleportTo(level, on.x, on.y, on.z, java.util.Set.of(), 0F, 25F);
                    // Facing the head (the whale's yaw is 0), looking down the deck.
                    server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "tp @s ~ ~ ~ 0 35");
                    report.add("whale at " + w.position() + " deck cells=" + deck.size() + " player=" + on);
                    // Cargo: a dropped item and a sheep, which the server must hold up and carry.
                    var itemAt = w.frame().toWorld(new Vec3(5.5, WhaleDeck.DECK_Y + 1.5, 2.5));
                    var item = new net.minecraft.world.entity.item.ItemEntity(level, itemAt.x, itemAt.y, itemAt.z,
                            new ItemStack(Items.DIAMOND));
                    item.setDeltaMovement(Vec3.ZERO);
                    level.addFreshEntity(item);
                    cargoItem = item.getUUID();
                    var sheepAt = w.frame().toWorld(new Vec3(-3.5, WhaleDeck.DECK_Y + 1, -7.5));
                    var sheep = net.minecraft.world.entity.EntityType.SHEEP.create(level);
                    sheep.moveTo(sheepAt.x, sheepAt.y, sheepAt.z, 0F, 0F);
                    level.addFreshEntity(sheep);
                    cargoSheep = sheep.getUUID();
                });
                stage = 2;
                ticks = 0;
            }
            case 2 -> {
                if (ticks == 15 || ticks == 35 || ticks == 50) {
                    int step = ticks;
                    server.execute(() -> {
                        ServerPlayer player = server.getPlayerList().getPlayer(id);
                        if (!(server.overworld().getEntity(whale) instanceof SkyWhale w) || player == null) return;
                        if (step == 15) {
                            fitDeck(player, w);
                            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set midnight");
                        } else if (step == 35) {
                            w.deckAction(player, useDeckTop(w.getId(), BED));
                            report.add("sleeping=" + player.isSleeping());
                        } else {
                            if (player.isSleeping()) player.stopSleepInBed(true, true);
                            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                            var on = w.frame().toWorld(new Vec3(.5, WhaleDeck.DECK_Y, -2.5));
                            player.teleportTo(on.x, on.y, on.z);
                        }
                    });
                }
                if (ticks % 20 == 0) whaleReport("wait" + ticks, client);
                if (ticks > 120) { whaleReport("still", client); pending = "deck_still"; stage = 3; }
            }
            case 4 -> {
                // A second walker on the observing client, receiving the normal server packets.
                if (swum == 0) {
                    observerTarget = new net.minecraft.client.player.RemotePlayer(client.level,
                            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "DeckWalker"));
                    observerTarget.setId(-1000);
                    observerTarget.setPos(client.player.position());
                    client.level.addEntity(observerTarget);
                }
                boolean sendWalk = swum % 10 == 0;
                // It swims ahead and turns, as if steered; the player stands still on it.
                server.execute(() -> {
                    if (whale == null || !(server.overworld().getEntity(whale) instanceof SkyWhale w)) return;
                    if (sendWalk) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(server.getPlayerList().getPlayer(id),
                            new dev.agartha.network.WhaleDeckWalkPayload(-1000, w.getId(), OBSERVED));
                    var ahead = w.frame().direction(new Vec3(0, 0.05, 0.5), false);
                    w.setPos(w.getX() + ahead.x, w.getY() + ahead.y, w.getZ() + ahead.z);
                    w.setYRot(w.getYRot() + 1.5F);
                });
                if (swum % 30 == 0) cargoReport("t" + swum, server);
                if (swum % 10 == 0) {
                    whaleReport("t" + swum, client);
                    report.add("    delta=" + client.player.getDeltaMovement() + " input=" + client.player.input.getMoveVector().x
                            + " jump=" + client.player.input.jumping);
                }
                if (++swum >= 120) {
                    ticks = 0;
                    stage = 5;
                }
            }
            case 5 -> {
                if (ticks == 10) {
                    whaleReport("swum", client);
                    cargoReport("swum", server);
                    var w = client.level.getEntitiesOfClass(SkyWhale.class, client.player.getBoundingBox().inflate(80))
                            .stream().filter(e -> e.getUUID().equals(whale)).findFirst().orElseThrow();
                    report.add("remote walker error=" + w.frame().toWorld(OBSERVED).distanceTo(observerTarget.position()));
                    report.add("client door=" + w.deck().get(DOOR) + " lamp=" + w.deck().get(LAMP) + " furnace=" + w.deck().get(FURNACE));
                    pending = "deck_swum";
                    stage = 6;
                }
            }
            case 7 -> {
                // Smelting takes 200 server ticks, and a loaded machine runs those slower than the client's.
                if (ticks < 120 || server.overworld().getGameTime() - furnaceStart < 260 && ticks < 4000) return;
                client.level.removeEntity(observerTarget.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (!(server.overworld().getEntity(whale) instanceof SkyWhale w) || player == null) return;
                    var plot = java.util.Objects.requireNonNull(w.plot());
                    if (plot.level().getBlockEntity(plot.toPlot(FURNACE)) instanceof net.minecraft.world.Container furnace) {
                        report.add("smelted=" + furnace.getItem(2) + " input=" + furnace.getItem(0) + " fuel=" + furnace.getItem(1)
                                + " after " + (plot.level().getGameTime() - furnaceStart) + " ticks, " + w.deck().get(FURNACE));
                    }
                    // Build: stone on the deck, then take the helm.
                    player.getInventory().setItem(0, new ItemStack(Items.STONE, 4));
                    player.getInventory().selected = 0;
                    w.deckAction(player, useDeckTop(w.getId(), new BlockPos(3, -1, -3)));
                    report.add("placed stone: " + w.deck().get(new BlockPos(3, 0, -3))
                            + " stone left=" + player.getInventory().getItem(0).getCount());
                    // Within reach of the helm.
                    var near = w.frame().toWorld(new Vec3(0.5, WhaleDeck.DECK_Y + 0.05, 6.5));
                    player.teleportTo(near.x, near.y, near.z);
                });
                ticks = 0;
                stage = 8;
            }
            case 8 -> {
                // Reach uses the player's last deck-local position, updated after the teleport.
                if (ticks == 10) server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (!(server.overworld().getEntity(whale) instanceof SkyWhale w) || player == null) return;
                    w.deckAction(player, useDeckTop(w.getId(), WhaleDeck.DEFAULT_HELM));
                    report.add("at helm: vehicle=" + player.getVehicle() + " controlling=" + w.getControllingPassenger());
                });
                if (ticks > 40) { whaleReport("helm", client); pending = "deck_helm"; stage = 9; }
            }
            case 10 -> {
                client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                ticks = 0;
                stage = 11;
            }
            case 11 -> { if (ticks > 20) { pending = "deck_third_person"; stage = 12; } }
            case 13 -> {
                // From above and beside: the whole deck on the whale.
                client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (!(server.overworld().getEntity(whale) instanceof SkyWhale w) || player == null) return;
                    player.stopRiding();
                    player.setGameMode(GameType.SPECTATOR);
                    var deck = w.frame().toWorld(new Vec3(0, WhaleDeck.DECK_Y, 2));
                    var eye = w.frame().toWorld(new Vec3(18, WhaleDeck.DECK_Y + 14, 2));
                    server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), String.format(java.util.Locale.ROOT,
                            "tp @s %.2f %.2f %.2f facing %.2f %.2f %.2f", eye.x, eye.y, eye.z, deck.x, deck.y, deck.z));
                });
                ticks = 0;
                stage = 14;
            }
            case 14 -> { if (ticks > 40) { pending = "deck_overview"; stage = 15; } }
            case 16 -> {
                try {
                    Files.write(out.resolve("report.txt"), report);
                    Files.createFile(out.resolve("complete"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                stage = 17;
                client.stop();
            }
            default -> { }
        }
    }

    private java.util.UUID cargoItem, cargoSheep;

    /** Where the deck's cargo is, in the whale's frame, on the server. */
    private void cargoReport(String label, net.minecraft.server.MinecraftServer server) {
        server.execute(() -> {
            var level = server.overworld();
            if (whale == null || !(level.getEntity(whale) instanceof SkyWhale w)) return;
            for (var id : new java.util.UUID[] {cargoItem, cargoSheep}) {
                var e = id == null ? null : level.getEntity(id);
                if (e == null) {
                    report.add("cargo " + label + ": gone");
                    continue;
                }
                var local = w.frame().toLocal(e.position());
                report.add(String.format(java.util.Locale.ROOT, "cargo %s %s: local=(%.2f, %.2f, %.2f) aboard=%s onGround=%s",
                        label, e.getType().toShortString(), local.x, local.y, local.z,
                        WhaleDeck.aboard(local), e.onGround()));
            }
        });
    }

    private void whaleReport(String label, Minecraft client) {
        var player = client.player;
        var w = whale == null ? null : client.level.getEntitiesOfClass(SkyWhale.class,
                player.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
        if (w == null) {
            report.add(label + ": no whale on the client");
            return;
        }
        var local = w.frame().toLocal(player.position());
        report.add(String.format(java.util.Locale.ROOT,
                "%s: local=(%.3f, %.3f, %.3f) deckY=%.2f aboard=%s onGround=%s passenger=%s clientCells=%d whaleYaw=%.1f playerYaw=%.1f",
                label, local.x, local.y, local.z, WhaleDeck.DECK_Y,
                WhaleDeck.aboard(local), player.onGround(), player.isPassenger(), w.deck().size(),
                w.getYRot(), player.getYRot()));
    }

    private void frame(RenderFrameEvent.Post event) {
        if (pending == null || capturing) return;
        Minecraft client = Minecraft.getInstance();
        String name = pending;
        pending = null;
        capturing = true;
        Path destination = out.resolve(name + ".png");
        // 1.21.1 reads the framebuffer synchronously.
        try (var image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            image.writeToFile(destination);
        } catch (IOException e) {
            throw new IllegalStateException("Could not save " + destination, e);
        }
        Agartha.LOGGER.info("[WhaleDeckCheck] captured {}", destination.getFileName());
        client.execute(() -> { capturing = false; stage++; });
    }
}
