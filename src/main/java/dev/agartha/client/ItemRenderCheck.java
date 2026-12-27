package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.entity.SkyWhale;
import dev.agartha.entity.WhaleDeck;
import dev.agartha.network.WhaleDeckActionPayload;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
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
    /** -Dagartha.itemCheck.subject=whaledeck: stands on a built-up whale deck while the whale swims and
     *  turns, then takes the helm and builds; saves views and where the player ended up. */
    private final boolean whaleDeck = "whaledeck".equals(System.getProperty("agartha.itemCheck.subject", ""));
    /** -Dagartha.itemCheck.subject=pitonturn: screws Iron Pitons into a stone wall in survival and saves
     *  first-person views part way through each turn. */
    private final boolean pitonTurn = "pitonturn".equals(System.getProperty("agartha.itemCheck.subject", ""));
    private static final int[] PITON_SHOTS = {1, 2, 3, 5, 7, 9, 11, 14};
    private int pitonShot;
    /** -Dagartha.itemCheck.subject=relics (run with -PwithCurios=true): wears every boss relic in its
     *  Curios slot and tests what each one does; writes the results to report.txt. */
    private final boolean relics = "relics".equals(System.getProperty("agartha.itemCheck.subject", ""));
    /** -Dagartha.itemCheck.subject=sunstages: in Agartha, saves the sky at every Sun Stage and every ending
     *  at five times of day, then writes sunstages.html (a labelled grid), sunstages_sheet.png and
     *  sunstages.csv (mean brightness of the sky and of the whole view per shot). */
    private final boolean sunStages = "sunstages".equals(System.getProperty("agartha.itemCheck.subject", ""));
    private static final String[] SKY_ROWS = {"stage_waning", "stage_dimming", "stage_eclipse", "stage_black_noon",
            "ending_mend", "ending_wake", "ending_release"};
    private static final String[] SKY_TIMES = {"dawn", "morning", "noon", "dusk", "midnight"};
    private static final int[] SKY_TICKS = {23200, 2000, 6000, 12500, 18000};
    private int skyShot;
    /** -Dagartha.itemCheck.subject=avatar: summons the Black Sun's Avatar and saves it in each of its poses,
     *  from the front and three-quarters, after the pose has blended in. */
    private final boolean avatarPoses = "avatar".equals(System.getProperty("agartha.itemCheck.subject", ""));
    private static final dev.agartha.boss.BossPose[] AVATAR_POSES = {dev.agartha.boss.BossPose.IDLE, dev.agartha.boss.BossPose.CHARGE,
            dev.agartha.boss.BossPose.DIVE, dev.agartha.boss.BossPose.SHROUD, dev.agartha.boss.BossPose.DOWN, dev.agartha.boss.BossPose.ENRAGED};
    private int avatarShot;
    /** -Dagartha.itemCheck.subject=galering: on seed 12345, saves the Castle in the Sky's Broken Ring (centre at
     *  1433 586 669, tools/validate_seed.sh 12345 none --structures) from outside, from the bridge, and at night. */
    private final boolean galeRing = "galering".equals(System.getProperty("agartha.itemCheck.subject", ""));
    /** With galering, AGARTHA_ITEM_CHECK_VIEWS="name:x,y,z,lookX,lookY,lookZ[,time];..." (world positions) replaces
     *  the ring views: a quick way to look at any place on seed 12345. */
    private static final String VIEWS = System.getProperty("agartha.itemCheck.views", "");
    private static final double[][] RING_VIEWS = { // dx, dy, dz from the ring centre (feet), then look-at dy, then time
            {-32, 12, -26, 0, 6000}, {26, 3, 15, 1.5, 6000}, {0, 2, -12, 1.5, 6000}, {-26, 8, 20, 0, 18000}, {6, 2, 2, 1, 18000}};
    private static final String[] RING_NAMES = {"ring_overview", "ring_from_bridge", "ring_floor", "ring_night", "ring_night_floor"};
    private int ringShot;
    private List<double[]> customViews;
    private List<String> customNames;
    private java.util.UUID avatarId;
    private java.util.UUID relicFoe;
    private volatile net.minecraft.core.BlockPos pitonSpot;
    private java.util.UUID whale;
    private int swum;
    private net.minecraft.core.BlockPos atlantisCorner;
    /** -Dagartha.itemCheck.subject=item:agartha:kings_executioner: holds that item instead of the compass. */
    /** -Dagartha.itemCheck.subject=entity:agartha:vril_steed: shows that entity side on, then from the front. */
    private final String shownEntity = System.getProperty("agartha.itemCheck.subject", "").startsWith("entity:")
            ? System.getProperty("agartha.itemCheck.subject").substring(7).replaceAll("@.*", "") : "";
    private final int steedForm = System.getProperty("agartha.itemCheck.subject", "").matches(".*@\\d")
            ? System.getProperty("agartha.itemCheck.subject").charAt(System.getProperty("agartha.itemCheck.subject").length() - 1) - '0' : 0;
    private java.util.UUID shown;
    private net.minecraft.world.phys.Vec3 shownAt;

    /** Puts the player at an offset from the shown entity, at its height, looking at its middle. */
    private void look(net.minecraft.server.MinecraftServer server, ServerPlayer player, double dx, double dz) {
        var at = shownAt;
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), String.format(java.util.Locale.ROOT,
                "tp @s %.2f %.2f %.2f facing %.2f %.2f %.2f", at.x + dx, at.y, at.z + dz, at.x, at.y + 1.0, at.z));
    }
    private final String heldItem = System.getProperty("agartha.itemCheck.subject", "").startsWith("item:")
            ? System.getProperty("agartha.itemCheck.subject").substring(5) : "";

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
            client.createWorldOpenFlows().createFreshLevel("compass_check", settings, new WorldOptions(atlantis || galeRing ? 12345L : 24680L, atlantis || galeRing, false),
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
        if (whaleDeck) {
            whaleDeckTick(client, server);
            return;
        }
        if (pitonTurn) {
            pitonTurnTick(client, server);
            return;
        }
        if (relics) {
            relicsTick(client, server);
            return;
        }
        if (sunStages) {
            sunStagesTick(client, server);
            return;
        }
        if (avatarPoses) {
            avatarTick(client, server);
            return;
        }
        if (galeRing) {
            galeRingTick(client, server);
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
                    } else if (!shownEntity.isEmpty()) {
                        // The entity five blocks north, side on, frozen; the player looks at it.
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(
                                net.minecraft.resources.Identifier.parse(shownEntity));
                        var level = player.level();
                        var at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                player.blockPosition().north(8));
                        net.minecraft.world.entity.Entity entity;
                        if (type == dev.agartha.registry.AgarthaEntities.VRIL_STEED.get()) {
                            // A steed needs its summoner nearby, or it fades at once: call it as the spell does,
                            // in the form after '@' (entity:agartha:vril_steed@1 is the tiger).
                            dev.agartha.vril.Spells.data(player).setSteedForm(steedForm);
                            dev.agartha.entity.VrilSteed.summon(level, player);
                            entity = level.getEntitiesOfClass(dev.agartha.entity.VrilSteed.class,
                                    player.getBoundingBox().inflate(4)).stream().findFirst().orElse(null);
                            if (entity != null) {
                                entity.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, -90, 0);
                                entity.setYHeadRot(-90);
                                ((net.minecraft.world.entity.Mob) entity).setYBodyRot(-90);
                                ((net.minecraft.world.entity.Mob) entity).setNoAi(true);
                                shown = entity.getUUID();
                            }
                        } else entity = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                        if (entity != null && shown == null) {
                            entity.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, -90, 0);
                            entity.setYHeadRot(-90);
                            if (entity instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);
                            level.addFreshEntity(entity);
                            shown = entity.getUUID();
                        }
                        if (entity != null) {
                            // Side on: eight blocks east of it, looking at its middle.
                            shownAt = entity.position();
                            look(server, player, 8, 0);
                        }
                    } else if (!heldItem.isEmpty()) {
                        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                                net.minecraft.resources.Identifier.parse(heldItem));
                        player.getInventory().setItem(0, new ItemStack(item));
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                    } else {
                        player.getInventory().setItem(0, new ItemStack(AgarthaItems.POLAR_COMPASS.get()));
                        player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.COMPASS));
                    }
                    player.getInventory().setSelectedSlot(0);
                    if (!lanternfruit && shownEntity.isEmpty()) player.setXRot(20);
                });
                stage = 2;
                ticks = 0;
            }
            // Wait for terrain and at least a few compass updates (every 10 ticks).
            case 2 -> { if (ticks > 200) { pending = "hand"; stage = 3; } }
            case 4 -> {
                if (!shownEntity.isEmpty()) {
                    // Then three-quarters from the front.
                    var id = client.player.getUUID();
                    server.execute(() -> {
                        ServerPlayer player = server.getPlayerList().getPlayer(id);
                        var entity = shown == null ? null : server.overworld().getEntity(shown);
                        // It faces the way its summoner did: find its front from its own facing.
                        if (player != null && entity != null) {
                            var front = net.minecraft.world.phys.Vec3.directionFromRotation(0, entity.getYRot());
                            var side = new net.minecraft.world.phys.Vec3(-front.z, 0, front.x);
                            look(server, player, front.x * 6 + side.x * 4, front.z * 6 + side.z * 4);
                        }
                    });
                    ticks = 0;
                    stage = 5;
                    return;
                }
                ItemStack held = client.player.getInventory().getItem(0);
                report.add("slot0=" + held.getItem() + " name=" + held.getHoverName().getString()
                        + " tracker=" + held.get(DataComponents.LODESTONE_TRACKER)
                        + " player=" + client.player.blockPosition());
                client.setScreen(new InventoryScreen(client.player));
                ticks = 0;
                stage = 5;
            }
            case 5 -> { if (ticks > 20) { pending = shownEntity.isEmpty() ? "inventory" : "front"; stage = 6; } }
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
        player.getInventory().setSelectedSlot(0);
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

    private void whaleDeckTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        switch (stage) {
            case 1 -> {
                if (ticks < 100) return;
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                    player.setGameMode(GameType.SURVIVAL);
                    var level = player.level();
                    var ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
                    var w = dev.agartha.registry.AgarthaEntities.SKY_WHALE.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    w.snapTo(ground.getX() + .5, ground.getY() + 20, ground.getZ() + .5, 0F, 0F);
                    w.setNoAi(true);
                    w.setHarnessed(true);
                    var deck = new WhaleDeck();
                    var planks = net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState();
                    var fence = net.minecraft.world.level.block.Blocks.OAK_FENCE.defaultBlockState();
                    for (int z = dev.agartha.entity.WhaleDeck.MIN_Z; z < dev.agartha.entity.WhaleDeck.MAX_Z; z++) {
                        deck.put(new net.minecraft.core.BlockPos(dev.agartha.entity.WhaleDeck.MIN_X, 0, z), fence);
                        deck.put(new net.minecraft.core.BlockPos(dev.agartha.entity.WhaleDeck.MAX_X - 1, 0, z), fence);
                    }
                    for (int x = -3; x <= 3; x++) deck.put(new net.minecraft.core.BlockPos(x, 0, 5), planks);
                    deck.put(new net.minecraft.core.BlockPos(-3, 1, 5), net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState());
                    deck.put(new net.minecraft.core.BlockPos(2, 0, 2), net.minecraft.world.level.block.Blocks.OAK_SLAB.defaultBlockState());
                    deck.put(new net.minecraft.core.BlockPos(-2, 0, 1), net.minecraft.world.level.block.Blocks.OAK_STAIRS.defaultBlockState());
                    deck.put(dev.agartha.entity.WhaleDeck.DEFAULT_HELM, dev.agartha.registry.AgarthaBlocks.WHALE_HELM.get().defaultBlockState()
                            .setValue(dev.agartha.entity.WhaleHelmBlock.FACING, net.minecraft.core.Direction.SOUTH));
                    // Storage and a crafting table near the player, and a stub of wall and a pane run.
                    var south = net.minecraft.core.Direction.SOUTH;
                    deck.put(new net.minecraft.core.BlockPos(2, 0, -5), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.ChestBlock.FACING, south));
                    deck.put(new net.minecraft.core.BlockPos(3, 0, -5), net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
                    deck.put(new net.minecraft.core.BlockPos(4, 0, -5), net.minecraft.world.level.block.Blocks.ENDER_CHEST.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.EnderChestBlock.FACING, south));
                    deck.put(new net.minecraft.core.BlockPos(5, 0, -5), net.minecraft.world.level.block.Blocks.COPPER_CHEST.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.ChestBlock.FACING, south));
                    deck.put(new net.minecraft.core.BlockPos(-3, 0, -5), net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState());
                    for (int x = -6; x <= -4; x++) deck.put(new net.minecraft.core.BlockPos(x, 0, -3), net.minecraft.world.level.block.Blocks.COBBLESTONE_WALL.defaultBlockState());
                    for (int x = 4; x <= 6; x++) deck.put(new net.minecraft.core.BlockPos(x, 0, -3), net.minecraft.world.level.block.Blocks.GLASS_PANE.defaultBlockState());
                    // A fence pen for the sheep.
                    for (int x = -5; x <= -2; x++)
                        for (int z = -9; z <= -6; z++)
                            if (x == -5 || x == -2 || z == -9 || z == -6)
                                deck.put(new net.minecraft.core.BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.OAK_FENCE.defaultBlockState());
                    level.addFreshEntity(w);
                    // The plot owns the blocks. Let vanilla connect the fences, walls and panes.
                    var plot = java.util.Objects.requireNonNull(w.plot(), "Missing whale deck plot");
                    for (var cell : deck.cells()) {
                        var pos = plot.toPlot(cell.pos());
                        plot.level().setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(cell.state(), plot.level(), pos));
                    }
                    whale = w.getUUID();
                    var on = w.frame().toWorld(new net.minecraft.world.phys.Vec3(0.5, dev.agartha.entity.WhaleDeck.DECK_Y + 0.05, -2.5));
                    player.teleportTo(level, on.x, on.y, on.z, java.util.Set.of(), 0F, 25F, true);
                    // Facing the head (the whale's yaw is 0), looking down the deck.
                    server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "tp @s ~ ~ ~ 0 35");
                    report.add("whale at " + w.position() + " deck cells=" + deck.size() + " player=" + on);
                    // Cargo: a dropped item and a sheep, which the server must hold up and carry.
                    var itemAt = w.frame().toWorld(new net.minecraft.world.phys.Vec3(5.5, dev.agartha.entity.WhaleDeck.DECK_Y + 1.5, 2.5));
                    var item = new net.minecraft.world.entity.item.ItemEntity(level, itemAt.x, itemAt.y, itemAt.z,
                            new ItemStack(net.minecraft.world.item.Items.DIAMOND));
                    item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    level.addFreshEntity(item);
                    cargoItem = item.getUUID();
                    var sheepAt = w.frame().toWorld(new net.minecraft.world.phys.Vec3(-3.5, dev.agartha.entity.WhaleDeck.DECK_Y + 1, -7.5));
                    var sheep = net.minecraft.world.entity.EntityType.SHEEP.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    sheep.snapTo(sheepAt.x, sheepAt.y, sheepAt.z, 0F, 0F);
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
                    if (whale == null || !(server.overworld().getEntity(whale) instanceof dev.agartha.entity.SkyWhale w)) return;
                    if (sendWalk) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(server.getPlayerList().getPlayer(id),
                            new dev.agartha.network.WhaleDeckWalkPayload(-1000, w.getId(), OBSERVED));
                    var ahead = w.frame().direction(new net.minecraft.world.phys.Vec3(0, 0.05, 0.5), false);
                    w.setPos(w.getX() + ahead.x, w.getY() + ahead.y, w.getZ() + ahead.z);
                    w.setYRot(w.getYRot() + 1.5F);
                });
                if (swum % 30 == 0) cargoReport("t" + swum, server);
                if (swum % 10 == 0) {
                    whaleReport("t" + swum, client);
                    report.add("    delta=" + client.player.getDeltaMovement() + " input=" + client.player.input.getMoveVector()
                            + " jump=" + client.player.input.keyPresses.jump());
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
                if (ticks < 120) return;
                client.level.removeEntity(observerTarget.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (!(server.overworld().getEntity(whale) instanceof dev.agartha.entity.SkyWhale w) || player == null) return;
                    var plot = java.util.Objects.requireNonNull(w.plot());
                    if (plot.level().getBlockEntity(plot.toPlot(FURNACE)) instanceof net.minecraft.world.Container furnace) {
                        report.add("smelted=" + furnace.getItem(2) + " input=" + furnace.getItem(0) + " fuel=" + furnace.getItem(1)
                                + " after " + (plot.level().getGameTime() - furnaceStart) + " ticks, " + w.deck().get(FURNACE));
                    }
                    // Build: stone on the deck, then take the helm.
                    player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.STONE, 4));
                    player.getInventory().setSelectedSlot(0);
                    w.deckAction(player, useDeckTop(w.getId(), new BlockPos(3, -1, -3)));
                    report.add("placed stone: " + w.deck().get(new net.minecraft.core.BlockPos(3, 0, -3))
                            + " stone left=" + player.getInventory().getItem(0).getCount());
                    // Within reach of the helm.
                    var near = w.frame().toWorld(new net.minecraft.world.phys.Vec3(0.5, dev.agartha.entity.WhaleDeck.DECK_Y + 0.05, 6.5));
                    player.teleportTo(near.x, near.y, near.z);
                });
                ticks = 0;
                stage = 8;
            }
            case 8 -> {
                // Reach uses the player's last deck-local position, updated after the teleport.
                if (ticks == 10) server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (!(server.overworld().getEntity(whale) instanceof dev.agartha.entity.SkyWhale w) || player == null) return;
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
                    if (!(server.overworld().getEntity(whale) instanceof dev.agartha.entity.SkyWhale w) || player == null) return;
                    player.stopRiding();
                    player.setGameMode(GameType.SPECTATOR);
                    var deck = w.frame().toWorld(new net.minecraft.world.phys.Vec3(0, dev.agartha.entity.WhaleDeck.DECK_Y, 2));
                    var eye = w.frame().toWorld(new net.minecraft.world.phys.Vec3(18, dev.agartha.entity.WhaleDeck.DECK_Y + 14, 2));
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
            if (whale == null || !(level.getEntity(whale) instanceof dev.agartha.entity.SkyWhale w)) return;
            for (var id : new java.util.UUID[] {cargoItem, cargoSheep}) {
                var e = id == null ? null : level.getEntity(id);
                if (e == null) {
                    report.add("cargo " + label + ": gone");
                    continue;
                }
                var local = w.frame().toLocal(e.position());
                report.add(String.format(java.util.Locale.ROOT, "cargo %s %s: local=(%.2f, %.2f, %.2f) aboard=%s onGround=%s",
                        label, e.getType().toShortString(), local.x, local.y, local.z,
                        dev.agartha.entity.WhaleDeck.aboard(local), e.onGround()));
            }
        });
    }

    private void whaleReport(String label, Minecraft client) {
        var player = client.player;
        var w = whale == null ? null : client.level.getEntitiesOfClass(dev.agartha.entity.SkyWhale.class,
                player.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
        if (w == null) {
            report.add(label + ": no whale on the client");
            return;
        }
        var local = w.frame().toLocal(player.position());
        report.add(String.format(java.util.Locale.ROOT,
                "%s: local=(%.3f, %.3f, %.3f) deckY=%.2f aboard=%s onGround=%s passenger=%s clientCells=%d whaleYaw=%.1f playerYaw=%.1f",
                label, local.x, local.y, local.z, dev.agartha.entity.WhaleDeck.DECK_Y,
                dev.agartha.entity.WhaleDeck.aboard(local), player.onGround(), player.isPassenger(), w.deck().size(),
                w.getYRot(), player.getYRot()));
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

    private static final String[][] RELIC_SLOTS = {
            {"sunwarden_signet", "ring"}, {"threshold_ward", "necklace"}, {"hollow_court_bracelet", "bracelet"},
            {"galefeather_cloak", "back"}, {"corona_charm", "charm"}};

    private static net.minecraft.world.item.Item relicItem(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(Agartha.MOD_ID, id));
    }

    /** Equip (stage 1), let the charm settle, then test each relic on the server (stage 3), then finish. */
    private void relicsTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        if (stage == 1 && ticks > 100) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null) return;
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "difficulty normal");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                player.setGameMode(GameType.SURVIVAL);
                report.add("curios loaded=" + net.neoforged.fml.ModList.get().isLoaded("curios"));
                for (String[] relic : RELIC_SLOTS) {
                    var stack = new ItemStack(relicItem(relic[0]));
                    boolean accepted = dev.agartha.compat.CuriosCompat.canEquip(player, relic[1], stack);
                    String equipped = dev.agartha.compat.CuriosCompat.equip(player, relic[1], stack);
                    report.add(relic[0] + " -> " + relic[1] + ": slot accepts=" + accepted
                            + " equip=" + (equipped.isEmpty() ? "ok" : equipped)
                            + " worn=" + dev.agartha.boss.RelicEffects.wears(player, stack.getItem()));
                }
            });
            ticks = 0;
            stage = 2;
            return;
        }
        if (stage == 2 && ticks > 60) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null) return;
                var level = player.level();
                // Corona Charm: two more hearts.
                report.add("corona: max health=" + player.getMaxHealth() + " (expect 24)");
                // Sunwarden's Signet: a melee hit sets the foe alight.
                var pig = net.minecraft.world.entity.EntityType.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                pig.snapTo(player.getX() + 1.5, player.getY(), player.getZ(), 0, 0);
                level.addFreshEntity(pig);
                player.attack(pig);
                report.add("signet: struck pig on fire=" + pig.isOnFire() + " (expect true)");
                pig.discard();
                // Galefeather Cloak: half the fall damage.
                player.setHealth(player.getMaxHealth());
                float before = player.getHealth();
                player.causeFallDamage(20, 1F, player.damageSources().fall());
                report.add("cloak: health after a 20-block fall " + before + " -> " + player.getHealth() + " (expect 8 less)");
                // Threshold Ward: a killing blow leaves you at 4 health.
                player.hurtServer(level, player.damageSources().generic(), 1000F);
                report.add("ward: after a 1000 damage blow alive=" + player.isAlive() + " health=" + player.getHealth() + " (expect alive, 4)");
                // Bracelet of the Hollow Court: a Hollowed will not take you as its target.
                var foe = dev.agartha.registry.AgarthaEntities.HOLLOWED.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                foe.snapTo(player.getX() + 3, player.getY(), player.getZ(), 0, 0);
                foe.setPersistenceRequired();
                level.addFreshEntity(foe);
                foe.setTarget(player);
                report.add("bracelet: Hollowed told to target the wearer -> target is player=" + (foe.getTarget() == player) + " (expect false)");
                relicFoe = foe.getUUID();
                // Control: without the bracelet it does.
                dev.agartha.compat.CuriosCompat.equip(player, "bracelet", ItemStack.EMPTY);
                foe.setTarget(player);
                report.add("bracelet control: without it -> target is player=" + (foe.getTarget() == player) + " (expect true)");
                foe.discard();
                // Hollow Crown: in the Curios head slot, with the Executioner in hand, it counts as the regalia.
                var crown = new ItemStack(dev.agartha.registry.AgarthaItems.HOLLOW_CROWN.get());
                boolean crownAccepted = dev.agartha.compat.CuriosCompat.canEquip(player, "head", crown);
                String crownEquipped = dev.agartha.compat.CuriosCompat.equip(player, "head", crown);
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        new ItemStack(dev.agartha.registry.AgarthaItems.KINGS_EXECUTIONER.get()));
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                report.add("hollow_crown -> head: slot accepts=" + crownAccepted + " equip="
                        + (crownEquipped.isEmpty() ? "ok" : crownEquipped) + " helmet slot empty="
                        + player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()
                        + " wears regalia=" + dev.agartha.quest.AdventureEvents.wearsRegalia(player) + " (expect true)");
            });
            ticks = 0;
            stage = 3;
            return;
        }
        if (stage == 3 && ticks > 20) {
            stage = -1;
            try {
                Files.write(out.resolve("report.txt"), report);
                Files.createFile(out.resolve("complete"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            client.stop();
        }
    }

    /** Stage 1 builds the wall; then each shot is three stages: start a set, wait, capture. */
    private void pitonTurnTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        if (stage == 1) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null) return;
                var level = player.level();
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                player.setGameMode(GameType.SURVIVAL);
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                var base = player.blockPosition().above(20);
                pitonSpot = base;
                for (int x = -3; x <= 3; x++) for (int y = -2; y <= 4; y++) {
                    for (int z = -1; z <= 2; z++) level.setBlock(base.offset(x, y, -z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(base.offset(x, y, -2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                }
                player.getInventory().setItem(0, new ItemStack(dev.agartha.registry.AgarthaBlocks.IRON_PITON.get().asItem(), 64));
                player.getInventory().setSelectedSlot(0);
                player.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, java.util.Set.of(), 180F, 10F, false);
            });
            ticks = 0;
            stage = 2;
            return;
        }
        if (stage == 2) {
            if (ticks > 200) { stage = 3; ticks = 0; }
            return;
        }
        if (stage < 0) return;
        if (pitonShot >= PITON_SHOTS.length) {
            stage = -1;
            client.options.keyUse.setDown(false);
            try {
                Files.write(out.resolve("report.txt"), report);
                Files.createFile(out.resolve("complete"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            client.stop();
            return;
        }
        int step = (stage - 3) % 3;
        if (step == 0) {
            // Clear any piton already set, then start a fresh set on the wall in front.
            client.options.keyUse.setDown(false);
            if (client.player.isUsingItem()) client.gameMode.releaseUsingItem(client.player);
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null) return;
                var at = pitonSpot == null ? player.blockPosition() : pitonSpot;
                for (int y = 0; y <= 2; y++) for (int z = 0; z <= 1; z++)
                    player.level().setBlock(at.above(y).north(z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                // Back in front of the wall, facing it, hovering, every shot.
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(player.level(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 180F, 10F, false);
            });
            if (ticks < 10) return;
            if (client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                    && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                client.options.keyUse.setDown(true);
                client.gameMode.useItemOn(client.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            }
            ticks = 0;
            stage++;
        } else if (step == 1) {
            if (ticks >= PITON_SHOTS[pitonShot]) {
                report.add("shot t" + PITON_SHOTS[pitonShot] + " using=" + client.player.isUsingItem()
                        + " useTicks=" + client.player.getTicksUsingItem() + " hit=" + client.hitResult.getType());
                pending = "piton_t" + PITON_SHOTS[pitonShot];
                pitonShot++;
                stage++;
            }
        }
        // step 2 waits for the capture, which moves the stage on.
        else ticks = 0;
    }

    /** Stage 1 summons the Avatar in a cleared box at noon; then each shot: set pose, wait for the blend, capture. */
    private void avatarTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        var id = client.player.getUUID();
        if (stage == 1) {
            if (ticks < 60) return;
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null) return;
                var level = player.level();
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamerule doMobSpawning false");
                var base = player.blockPosition().above(40);
                for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(base.offset(-12, -1, -12), base.offset(12, 16, 12)))
                    level.setBlock(pos, pos.getY() == base.getY() - 1 ? net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState()
                            : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                var mob = net.minecraft.world.entity.EntityType.WITHER_SKELETON.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (mob == null) return;
                mob.setNoAi(true);
                mob.setNoGravity(true);
                mob.setInvulnerable(true);
                var scale = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
                if (scale != null) scale.setBaseValue(2.4);
                mob.snapTo(base.getX() + .5, base.getY() + 1, base.getZ() + .5, 180F, 0F);
                mob.setYHeadRot(180F);
                mob.setYBodyRot(180F);
                mob.setData(dev.agartha.crossing.AgarthaAttachments.BOSS_POSE.get(), dev.agartha.boss.BossPose.IDLE);
                level.addFreshEntity(mob);
                avatarId = mob.getUUID();
                player.setGameMode(GameType.SPECTATOR);
                shownAt = new net.minecraft.world.phys.Vec3(base.getX() + .5, base.getY() + 2.5, base.getZ() + .5);
            });
            client.options.hideGui = true;
            ticks = 0;
            stage = 2;
            return;
        }
        if (stage == 2) { if (ticks > 80) { stage = 3; ticks = 0; } return; }
        if (stage < 0) return;
        if (avatarShot >= AVATAR_POSES.length * 2) {
            stage = -1;
            try {
                Files.write(out.resolve("report.txt"), report);
                Files.createFile(out.resolve("complete"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            client.stop();
            return;
        }
        int step = (stage - 3) % 3;
        var pose = AVATAR_POSES[avatarShot / 2];
        boolean front = avatarShot % 2 == 0;
        if (step == 0) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null || avatarId == null || shownAt == null) return;
                var mob = player.level().getEntity(avatarId);
                if (mob != null) mob.setData(dev.agartha.crossing.AgarthaAttachments.BOSS_POSE.get(), pose);
                look(server, player, front ? 0 : -7, front ? -10 : -7.5);
            });
            ticks = 0;
            stage++;
        } else if (step == 1) {
            if (ticks < (front ? 60 : 20)) return;
            report.add("avatar " + pose + (front ? " front" : " three_quarter"));
            pending = "avatar_" + pose.name().toLowerCase(java.util.Locale.ROOT) + (front ? "_front" : "_34");
            avatarShot++;
            stage++;
        } else ticks = 0;
    }

    private void galeRingTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        String name = client.player.getScoreboardName();
        double cx = 1433.5, cy = 587, cz = 669.5;
        if (!VIEWS.isBlank() && customViews == null) {
            List<double[]> views = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (String view : VIEWS.split(";")) {
                String[] parts = view.split(":");
                String[] n = parts[1].split(",");
                double[] v = new double[7];
                for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(n[i]);
                v[6] = n.length > 6 ? Double.parseDouble(n[6]) : 6000;
                views.add(v);
                labels.add(parts[0]);
            }
            customViews = views;
            customNames = labels;
        }
        if (stage == 1) {
            if (ticks < 60) return;
            server.execute(() -> {
                var c = server.getCommands(); var src = server.createCommandSourceStack();
                c.performPrefixedCommand(src, "gamemode spectator " + name);
                c.performPrefixedCommand(src, "weather clear 1000000");
            });
            client.options.hideGui = true;
            stage = 2;
            ticks = 0;
            return;
        }
        if (stage < 0) return;
        int count = customViews != null ? customViews.size() : RING_VIEWS.length;
        if (ringShot >= count) {
            stage = -1;
            try {
                Files.write(out.resolve("report.txt"), report);
                Files.createFile(out.resolve("complete"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            client.stop();
            return;
        }
        int step = (stage - 2) % 3;
        double[] v = customViews != null ? customViews.get(ringShot) : RING_VIEWS[ringShot];
        String shotName = customNames != null ? customNames.get(ringShot) : RING_NAMES[ringShot];
        if (customViews != null && step == 0) {
            server.execute(() -> {
                var c = server.getCommands(); var src = server.createCommandSourceStack();
                c.performPrefixedCommand(src, "time set " + (int) v[6]);
                c.performPrefixedCommand(src, String.format(java.util.Locale.ROOT, "execute in agartha:agartha run tp %s %.2f %.2f %.2f facing %.2f %.2f %.2f",
                        name, v[0], v[1], v[2], v[3], v[4], v[5]));
            });
            ticks = 0;
            stage++;
        } else if (step == 0) {
            server.execute(() -> {
                var c = server.getCommands(); var src = server.createCommandSourceStack();
                c.performPrefixedCommand(src, "time set " + (int) v[4]);
                c.performPrefixedCommand(src, String.format(java.util.Locale.ROOT, "execute in agartha:agartha run tp %s %.1f %.1f %.1f facing %.1f %.1f %.1f",
                        name, cx + v[0], cy + v[1], cz + v[2], cx, cy + v[3], cz));
            });
            ticks = 0;
            stage++;
        } else if (step == 1) {
            // The first view waits for the castle to generate around it; later ones only to render.
            if (ticks < (ringShot == 0 ? 1400 : 200)) return;
            report.add(shotName + ": " + client.player.blockPosition() + " block light here "
                    + client.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, client.player.blockPosition()));
            pending = shotName;
            ringShot++;
            stage++;
        } else ticks = 0;
    }

    private static String skyName(int shot) {
        return SKY_ROWS[shot / SKY_TIMES.length] + "_" + SKY_TIMES[shot % SKY_TIMES.length];
    }

    /** Stage 1 goes to Agartha's sky; then each shot is three stages: set the sky, wait, capture. */
    private void sunStagesTick(Minecraft client, net.minecraft.server.MinecraftServer server) {
        String name = client.player.getScoreboardName();
        var commands = server.getCommands();
        if (stage == 1) {
            if (ticks < 60) return;
            server.execute(() -> {
                var source = server.createCommandSourceStack();
                commands.performPrefixedCommand(source, "gamemode spectator " + name);
                commands.performPrefixedCommand(source, "weather clear 1000000");
                // High above the ground, looking at the horizon and up into the sky.
                commands.performPrefixedCommand(source, "execute in agartha:agartha run tp " + name + " 0.5 330 0.5 0 -20");
            });
            client.options.hideGui = true;
            ticks = 0;
            stage = 2;
            return;
        }
        if (stage == 2) {
            // The first view waits for the dimension and its terrain to load.
            if (ticks > 400) { stage = 3; ticks = 0; }
            return;
        }
        if (stage < 0) return;
        int total = SKY_ROWS.length * SKY_TIMES.length;
        if (skyShot >= total) {
            stage = -1;
            server.execute(() -> commands.performPrefixedCommand(server.createCommandSourceStack(), "agartha sun reset"));
            try {
                writeSkyComparison(total);
                Files.write(out.resolve("report.txt"), report);
                Files.createFile(out.resolve("complete"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            client.stop();
            return;
        }
        int step = (stage - 3) % 3;
        String row = SKY_ROWS[skyShot / SKY_TIMES.length];
        int time = SKY_TICKS[skyShot % SKY_TIMES.length];
        if (step == 0) {
            server.execute(() -> {
                var source = server.createCommandSourceStack();
                if (row.startsWith("stage_")) {
                    commands.performPrefixedCommand(source, "agartha sun ending none");
                    commands.performPrefixedCommand(source, "agartha sun stage " + row.substring(6));
                } else {
                    commands.performPrefixedCommand(source, "agartha sun stage black_noon");
                    commands.performPrefixedCommand(source, "agartha sun ending " + row.substring(7));
                }
                commands.performPrefixedCommand(source, "time set " + time);
            });
            ticks = 0;
            stage++;
        } else if (step == 1) {
            // Let the sky settle (the stage and ending are synced, and the light eases between skies).
            if (ticks < 50) return;
            server.execute(() -> commands.performPrefixedCommand(server.createCommandSourceStack(), "time set " + time));
            if (ticks < 54) return;
            report.add(skyName(skyShot) + ": dim=" + client.level.dimension().identifier()
                    + " clock=" + Math.floorMod(client.level.getOverworldClockTime(), 24_000L)
                    + " stage=" + client.player.getData(dev.agartha.crossing.AgarthaAttachments.SUN_STAGE.get())
                    + " ending=" + client.player.getData(dev.agartha.crossing.AgarthaAttachments.SUN_ENDING.get()));
            pending = skyName(skyShot);
            skyShot++;
            stage++;
        } else ticks = 0;
    }

    /** Reads the saved shots back: brightness per shot (csv), a contact sheet and a labelled HTML grid. */
    private void writeSkyComparison(int total) throws IOException {
        int cellW = 320, cellH = 180;
        var sheet = new com.mojang.blaze3d.platform.NativeImage(cellW * SKY_TIMES.length, cellH * SKY_ROWS.length, false);
        List<String> csv = new ArrayList<>();
        csv.add("row,time,clock,sky_luma,view_luma,sky_r,sky_g,sky_b");
        double[][] skyLuma = new double[SKY_ROWS.length][SKY_TIMES.length];
        for (int shot = 0; shot < total; shot++) {
            Path file = out.resolve(skyName(shot) + ".png");
            if (!Files.exists(file)) { report.add("missing " + file.getFileName()); continue; }
            try (var in = Files.newInputStream(file); var image = com.mojang.blaze3d.platform.NativeImage.read(in)) {
                int w = image.getWidth(), h = image.getHeight();
                double sr = 0, sg = 0, sb = 0, all = 0; long skyN = 0, allN = 0;
                for (int y = 0; y < h; y += 2) for (int x = 0; x < w; x += 2) {
                    int c = image.getPixel(x, y); // ARGB
                    int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                    double l = 0.2126 * r + 0.7152 * g + 0.0722 * b;
                    all += l; allN++;
                    if (y < h * 0.35) { sr += r; sg += g; sb += b; skyN++; }
                }
                int rowI = shot / SKY_TIMES.length, col = shot % SKY_TIMES.length;
                double luma = (0.2126 * sr + 0.7152 * sg + 0.0722 * sb) / skyN;
                skyLuma[rowI][col] = luma;
                csv.add(String.format(java.util.Locale.ROOT, "%s,%s,%d,%.1f,%.1f,%.0f,%.0f,%.0f", SKY_ROWS[rowI], SKY_TIMES[col],
                        SKY_TICKS[col], luma, all / allN, sr / skyN, sg / skyN, sb / skyN));
                for (int y = 0; y < cellH; y++) for (int x = 0; x < cellW; x++)
                    sheet.setPixel(col * cellW + x, rowI * cellH + y, image.getPixel(x * w / cellW, y * h / cellH));
            }
        }
        sheet.writeToFile(out.resolve("sunstages_sheet.png"));
        sheet.close();
        Files.write(out.resolve("sunstages.csv"), csv);
        StringBuilder html = new StringBuilder("<!DOCTYPE html><meta charset=utf-8><title>Sun Stages</title><style>"
                + "body{background:#111;color:#ddd;font:14px system-ui;margin:16px}table{border-collapse:collapse}"
                + "td,th{padding:4px;text-align:center;vertical-align:top}img{width:320px;display:block}"
                + "small{color:#999}</style><h1>Sun Stages and endings by time of day</h1>"
                + "<p>Sky brightness is the mean luma (0–255) of the top 35% of the view.</p><table><tr><th></th>");
        for (int c = 0; c < SKY_TIMES.length; c++) html.append("<th>").append(SKY_TIMES[c]).append("<br><small>").append(SKY_TICKS[c]).append("</small></th>");
        html.append("</tr>");
        for (int r = 0; r < SKY_ROWS.length; r++) {
            html.append("<tr><th>").append(SKY_ROWS[r].replace('_', ' ')).append("</th>");
            for (int c = 0; c < SKY_TIMES.length; c++) {
                String n = SKY_ROWS[r] + "_" + SKY_TIMES[c];
                html.append(String.format(java.util.Locale.ROOT, "<td><a href=\"%s.png\"><img src=\"%s.png\"></a><small>sky %.0f", n, n, skyLuma[r][c]));
                if (r > 0 && r < 4) html.append(String.format(java.util.Locale.ROOT, " (%+.0f%% vs waning)",
                        skyLuma[0][c] == 0 ? 0 : 100 * (skyLuma[r][c] / skyLuma[0][c] - 1)));
                html.append("</small></td>");
            }
            html.append("</tr>");
        }
        html.append("</table>");
        Files.writeString(out.resolve("sunstages.html"), html);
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
