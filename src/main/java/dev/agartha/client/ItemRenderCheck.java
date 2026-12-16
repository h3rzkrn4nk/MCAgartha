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
 *  in the hotbar and inventory, plus a report of the compass's target. Also exercises chest items, enchanted Vael armour,
 *  the wings layer and the GeckoLib creature renderer. */
final class ItemRenderCheck {
    private final Path out;
    private final List<String> report = new ArrayList<>();
    private int stage;
    private int ticks;
    private boolean capturing;
    private String pending;
    private volatile java.util.UUID renderSkiff;
    private final List<Float> compassAngles = new ArrayList<>();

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
            if (!client.isGameLoadFinished() || !(client.screen instanceof TitleScreen)) return;
            stage = 1;
            client.options.pauseOnLostFocus = false;
            var settings = new LevelSettings("Polar Compass Check", GameType.CREATIVE, false,
                    net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(),
                    WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("compass_check", settings, new WorldOptions(24680L, false, false),
                    access -> (Boolean.getBoolean("agartha.renderRegression") || Boolean.getBoolean("agartha.compassCheck"))
                            ? access.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions()
                            : WorldPresets.createNormalWorldDimensions(access), client.screen);
            return;
        }
        var server = client.getSingleplayerServer();
        if (server != null && client.screen instanceof PauseScreen) client.setScreen(null);
        if (client.player == null || server == null || capturing) return;
        ticks++;
        switch (stage) {
            case 1 -> {
                if (Boolean.getBoolean("agartha.renderRegression")) {
                    setupRenderRegression(client, server);
                    stage = 20;
                    ticks = 0;
                    return;
                }
                var id = client.player.getUUID();
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    player.getInventory().setItem(0, new ItemStack(AgarthaItems.POLAR_COMPASS.get()));
                    player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.COMPASS));
                    player.getInventory().setItem(2, new ItemStack(dev.agartha.registry.AgarthaFlora.block("spiritwood_chest")));
                    ItemStack winged = new ItemStack(AgarthaItems.VAEL_WINGED_CHESTPLATE.get());
                    var protection = player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION);
                    winged.enchant(protection, 1);
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, winged);
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(AgarthaItems.VAEL_HELMET.get()));
                    server.overworld().setDayTime(6000);
                    player.getInventory().selected = 0;
                    player.setXRot(20);
                    if (Boolean.getBoolean("agartha.compassCheck")) {
                        player.getAbilities().flying = true;
                        player.onUpdateAbilities();
                        player.teleportTo(server.overworld(), 0.5, 65, -12.5, 0, 20);
                    }
                });
                stage = 2;
                ticks = 0;
            }
            // Wait for terrain and at least a few compass updates (every 10 ticks).
            case 2 -> {
                if (Boolean.getBoolean("agartha.compassCheck") && ticks == 100) {
                    report.add("before-maw=" + client.player.getMainHandItem().get(DataComponents.LODESTONE_TRACKER));
                    server.execute(() -> {
                        var level = server.overworld();
                        for (int x = -12; x <= 28; x++) for (int z = -12; z <= 28; z++)
                            level.setBlock(new net.minecraft.core.BlockPos(x, 63, z),
                                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                        dev.agartha.world.PolarMawFeature.ensureReturnPlatform(level, 8, 8);
                    });
                }
                if (Boolean.getBoolean("agartha.compassCheck") && ticks >= 250) {
                    ItemStack held = client.player.getMainHandItem();
                    var property = net.minecraft.client.renderer.item.ItemProperties.getProperty(held,
                            net.minecraft.resources.ResourceLocation.withDefaultNamespace("angle"));
                    float angle = property.call(held, client.level, client.player, 0);
                    compassAngles.add(angle);
                    report.add("tick=" + ticks + " angle=" + angle
                            + " yaw=" + client.player.getYRot() + " tracker=" + held.get(DataComponents.LODESTONE_TRACKER));
                }
                if (ticks > (Boolean.getBoolean("agartha.compassCheck") ? 300 : 200)) { pending = "hand"; stage = 3; }
            }
            case 4 -> {
                ItemStack held = client.player.getInventory().getItem(0);
                report.add("slot0=" + held.getItem() + " name=" + held.getHoverName().getString()
                        + " tracker=" + held.get(DataComponents.LODESTONE_TRACKER)
                        + " player=" + client.player.blockPosition());
                if (Boolean.getBoolean("agartha.compassCheck")) {
                    try {
                        Files.write(out.resolve("compass-trace.txt"), report);
                    } catch (IOException e) { throw new RuntimeException(e); }
                    var target = held.get(DataComponents.LODESTONE_TRACKER);
                    if (target == null || target.target().isEmpty()
                            || target.target().get().pos().getX() != 8 || target.target().get().pos().getZ() != 8)
                        throw new IllegalStateException("Compass did not discover the newly built Overworld Maw: " + target);
                    // Compass angles wrap at north: 0.999 and 0.001 are neighbours.
                    float anchor = compassAngles.getFirst();
                    List<Float> deltas = compassAngles.stream()
                            .map(angle -> net.minecraft.util.Mth.wrapDegrees((angle - anchor) * 360F) / 360F).toList();
                    float min = java.util.Collections.min(deltas), max = java.util.Collections.max(deltas);
                    if (max - min > 0.005F) throw new IllegalStateException("Compass keeps spinning: " + min + ".." + max);
                    report.add("PASS: newly built Overworld Maw discovered after cached empty search; needle settled, range=" + (max - min));
                    stage = 16;
                    return;
                }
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
                client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                ticks = 0;
                stage = 11;
            }
            case 11 -> { if (ticks > 20) { pending = "wings"; stage = 12; } }
            case 13 -> {
                var id = client.player.getUUID();
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player == null) return;
                    var level = player.serverLevel();
                    var deer = dev.agartha.registry.AgarthaEntities.SPIRIT_DEER.get().create(level);
                    if (deer == null) throw new IllegalStateException("Spirit deer unavailable");
                    deer.moveTo(player.getX(), player.getY(), player.getZ() + 3, 180, 0);
                    deer.setNoAi(true);
                    level.addFreshEntity(deer);
                    net.minecraft.world.entity.Entity[] others = {
                            dev.agartha.registry.AgarthaEntities.HOLLOWED.get().create(level),
                            dev.agartha.registry.AgarthaEntities.VAEL_NPC.get().create(level),
                            dev.agartha.registry.AgarthaEntities.SPIRIT_SKIFF.get().create(level)
                    };
                    for (int i = 0; i < others.length; i++) {
                        var entity = others[i];
                        if (entity == null) throw new IllegalStateException("Test entity unavailable");
                        entity.moveTo(player.getX() - 3 + i * 3, player.getY(), player.getZ() + 6, 180, 0);
                        if (entity instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);
                        level.addFreshEntity(entity);
                    }
                    level.setBlock(player.blockPosition().offset(2, 0, 3),
                            dev.agartha.registry.AgarthaFlora.block("spiritwood_chest").defaultBlockState(), 3);
                    player.teleportTo(level, player.getX(), player.getY(), player.getZ(), 0, 0);
                });
                client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                ticks = 0;
                stage = 14;
            }
            case 14 -> { if (ticks > 40) { pending = "spirit_deer"; stage = 15; } }
            case 20 -> {
                if (ticks > 80) {
                    checkPlantLayers(client);
                    pending = "plants-skiff-0";
                    stage = 21;
                }
            }
            case 22 -> { rotateSkiff(server, 90); ticks = 0; stage = 23; }
            case 23 -> { if (ticks > 20) { pending = "skiff-90"; stage = 24; } }
            case 25 -> { rotateSkiff(server, -90); ticks = 0; stage = 26; }
            case 26 -> { if (ticks > 20) { pending = "skiff-minus90"; stage = 27; } }
            case 28 -> { stage = 16; }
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

    private void setupRenderRegression(Minecraft client, net.minecraft.client.server.IntegratedServer server) {
        var uuid = client.player.getUUID();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(uuid);
            if (player == null) throw new IllegalStateException("Player unavailable");
            var level = player.serverLevel();
            level.setDayTime(6000);
            for (int x = 2; x <= 8; x++) for (int z = 4; z <= 12; z++) {
                level.setBlock(new net.minecraft.core.BlockPos(x, 2, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(new net.minecraft.core.BlockPos(x, 3, z), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
            }
            var plants = java.util.List.of(dev.agartha.registry.AgarthaBlocks.HEALING_HERBS.get(),
                    dev.agartha.registry.AgarthaBlocks.GLOW_FUNGI.get(), dev.agartha.registry.AgarthaBlocks.ASH_FLOWER.get(),
                    dev.agartha.registry.AgarthaBlocks.DEAD_VAEL_ROOTS.get());
            for (int i = 0; i < plants.size(); i++) {
                var pos = new net.minecraft.core.BlockPos(-3 + i, 4, 5 + i);
                level.setBlock(pos, plants.get(i).defaultBlockState(), 3);
            }
            var fern = new net.minecraft.core.BlockPos(-4, 4, 8);
            net.minecraft.world.level.block.DoublePlantBlock.placeAt(level,
                    dev.agartha.registry.AgarthaBlocks.GIANT_FERN.get().defaultBlockState(), fern, 3);
            var skiff = dev.agartha.registry.AgarthaEntities.SPIRIT_SKIFF.get().create(level);
            if (skiff == null) throw new IllegalStateException("Skiff unavailable");
            skiff.moveTo(5.5, 4, 8.5, 0, 0);
            level.addFreshEntity(skiff);
            renderSkiff = skiff.getUUID();
            player.teleportTo(level, 0.5, 4, -2.5, 0, 15);
        });
    }

    private void checkPlantLayers(Minecraft client) {
        var states = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>();
        states.add(dev.agartha.registry.AgarthaBlocks.HEALING_HERBS.get().defaultBlockState());
        states.add(dev.agartha.registry.AgarthaBlocks.GLOW_FUNGI.get().defaultBlockState());
        states.add(dev.agartha.registry.AgarthaBlocks.ASH_FLOWER.get().defaultBlockState());
        states.add(dev.agartha.registry.AgarthaBlocks.DEAD_VAEL_ROOTS.get().defaultBlockState());
        for (var crop : java.util.List.of(dev.agartha.registry.AgarthaBlocks.DREAMROOT.get(),
                dev.agartha.registry.AgarthaBlocks.LANTERNFRUIT.get(),
                dev.agartha.registry.AgarthaBlocks.DEEPWHEAT.get())) {
            states.addAll(crop.getStateDefinition().getPossibleStates());
        }
        states.addAll(dev.agartha.registry.AgarthaVrilItems.VRIL_LANTERN.get().getStateDefinition().getPossibleStates());
        states.addAll(dev.agartha.registry.AgarthaVrilItems.HOLLOWBONE_LANTERN.get().getStateDefinition().getPossibleStates());
        var fern = dev.agartha.registry.AgarthaBlocks.GIANT_FERN.get().defaultBlockState();
        states.add(fern);
        states.add(fern.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        for (var state : states) {
            var types = client.getBlockRenderer().getBlockModel(state).getRenderTypes(state,
                    net.minecraft.util.RandomSource.create(0), net.neoforged.neoforge.client.model.data.ModelData.EMPTY);
            if (!types.contains(net.minecraft.client.renderer.RenderType.cutout())) {
                throw new IllegalStateException("Plant missing cutout layer: " + state);
            }
            report.add("cutout=" + state);
        }
    }

    private void rotateSkiff(net.minecraft.client.server.IntegratedServer server, float yaw) {
        server.execute(() -> {
            var skiff = server.overworld().getEntity(renderSkiff);
            if (skiff == null) throw new IllegalStateException("Skiff unavailable");
            skiff.setYRot(yaw);
            skiff.yRotO = yaw;
            report.add("skiff_yaw=" + yaw);
        });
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
        Agartha.LOGGER.info("[ItemRenderCheck] captured {}", destination.getFileName());
        client.execute(() -> { capturing = false; stage++; });
    }

    /** A fresh game directory opens on the accessibility onboarding screen instead of the title screen. */
    static void skipOnboarding(net.minecraft.client.Minecraft client) {
        if (client.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
            client.options.onboardAccessibility = false;
            client.options.save();
            client.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        }
    }
}
