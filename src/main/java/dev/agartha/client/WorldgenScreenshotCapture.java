package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.boss.DangerZone;
import dev.agartha.network.DangerZonePayload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Opt-in client driver for tools/sample_screenshots.py. An optional {@code commands.txt} in the job holds server
 * commands to run at the camera once a shot is in place, each as {@code shot name<TAB>command}. Four commands
 * change the client instead, from that shot on: {@code !curvature <0..2>}, {@code !graphics <fast|fancy|fabulous>},
 * {@code !fog <none|vanilla|biome>} (no fog at all, only Minecraft's own, or everything as players see it) and
 * {@code !markers <below> [south]} (one boss floor marking of each kind, that many blocks below the camera and
 * starting that many farther south).
 * A shot of biome {@code at} stands exactly at its x and z with the elevation as its height, for looking inside a building.
 * With a file {@code live} in the job the client stays open after its shots and takes those of every {@code more.tsv} that
 * is moved there (lines as in shots.tsv, and {@code >shot name<TAB>command}), until there is a file {@code stop}.
 */
final class WorldgenScreenshotCapture {
    private static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));
    private final Path job;
    private final long seed;
    private final long settleNanos;
    private final int lodDistance;
    private final List<String[]> commands = new ArrayList<>();
    private final boolean sodium = ModList.get().isLoaded("sodium");
    private final ArrayDeque<List<Shot>> shots = new ArrayDeque<>();
    private boolean started;
    private boolean finished;
    private boolean positioning;
    private boolean saving;
    private Shot shot;
    private BlockPos camera;
    private long readySince;
    private long nextLodCheck;
    private long nextLook;
    private long nextNote;
    private boolean lodReady;
    private CompletableFuture<Boolean> lodCheck;

    private WorldgenScreenshotCapture(Path job) throws IOException {
        this.job = job;
        var lines = Files.readAllLines(job.resolve("shots.tsv"));
        seed = Long.parseLong(lines.get(0));
        settleNanos = TimeUnit.SECONDS.toNanos(Long.parseLong(lines.get(1)));
        lodDistance = Integer.parseInt(lines.get(2));
        Path script = job.resolve("commands.txt");
        if (Files.exists(script)) for (String line : Files.readAllLines(script)) commands.add(line.split("\t", 2));
        add(lines.subList(3, lines.size()));
    }

    private void add(List<String> lines) {
        for (String line : lines) {
            if (line.startsWith(">")) {
                commands.add(line.substring(1).split("\t", 2));
                continue;
            }
            var alternatives = new ArrayList<Shot>();
            for (String candidate : line.split("\\|")) {
                String[] fields = candidate.split("\t");
                alternatives.add(new Shot(fields[0], fields[1], Integer.parseInt(fields[2]), Integer.parseInt(fields[3]),
                        Integer.parseInt(fields[4]), Integer.parseInt(fields[5]),
                        Float.parseFloat(fields[6]), Float.parseFloat(fields[7])));
            }
            shots.add(alternatives);
        }
    }

    /** Whether a live job goes on: takes in the next shots if they are there. */
    private boolean live() {
        if (!Files.exists(job.resolve("live")) || Files.exists(job.resolve("stop"))) return false;
        Path more = job.resolve("more.tsv");
        if (System.nanoTime() < nextLook || !Files.exists(more)) return true;
        nextLook = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
        try {
            var lines = Files.readAllLines(more);
            Files.delete(more);
            add(lines);
        } catch (IOException e) {
            Agartha.LOGGER.error("Could not read more screenshots", e);
        }
        return true;
    }

    /** Set with {@code !loose on}: takes the picture even if something has pushed the player away. */
    private static boolean loose;

    static void register() {
        String directory = System.getProperty("agartha.screenshotJob");
        if (directory == null) return;
        try {
            var capture = new WorldgenScreenshotCapture(Path.of(directory));
            NeoForge.EVENT_BUS.addListener(capture::lockInput);
            NeoForge.EVENT_BUS.addListener(capture::tick);
            NeoForge.EVENT_BUS.addListener(capture::captureFrame);
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, WorldgenScreenshotCapture::logSound);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read screenshot job", e);
        }
    }

    /** Ambience, weather and Agartha's own sounds, for checking them without listening. */
    private static void logSound(net.neoforged.neoforge.client.event.sound.PlaySoundEvent event) {
        ResourceLocation sound = event.getOriginalSound().getLocation();
        if (!sound.getPath().startsWith("ambient.") && !sound.getNamespace().equals(Agartha.MOD_ID)
                && event.getOriginalSound().getSource() != net.minecraft.sounds.SoundSource.WEATHER) return;
        Agartha.LOGGER.info("Sound {}{}", sound, event.getSound() == null ? " (muted)" : "");
    }

    private void lockInput(ClientTickEvent.Pre event) {
        Minecraft client = Minecraft.getInstance();
        if (client.getSingleplayerServer() != null && !finished) {
            KeyMapping.releaseAll();
            if (client.mouseHandler.isMouseGrabbed()) client.mouseHandler.releaseMouse();
        }
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished) return;
        Minecraft client = Minecraft.getInstance();
        if (!started && client.isGameLoadFinished()) ItemRenderCheck.skipOnboarding(client);
        if (!started && client.isGameLoadFinished() && client.screen instanceof TitleScreen) {
            started = true;
            client.options.hideGui = true;
            client.options.pauseOnLostFocus = false;
            client.options.cloudStatus().set(CloudStatus.OFF);
                var settings = new LevelSettings("Agartha Screenshot Survey", GameType.SPECTATOR, false,
                    Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("survey", settings, new WorldOptions(seed, true, false),
                    WorldPresets::createNormalWorldDimensions, client.screen);
            return;
        }
        var server = client.getSingleplayerServer();
        if (server != null && client.screen instanceof PauseScreen) client.setScreen(null);
        if (client.player == null || server == null || client.screen != null || shot != null || positioning || saving) return;
        var alternatives = shots.poll();
        if (alternatives == null) {
            if (live()) return;
            finished = true;
            try {
                Files.createFile(job.resolve("complete"));
            } catch (IOException e) {
                throw new IllegalStateException("Could not mark screenshot job complete", e);
            }
            client.stop();
            return;
        }
        positioning = true;
        lodReady = lodDistance == 0;
        lodCheck = null;
        nextLodCheck = 0;
        var playerId = client.player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player == null) throw new IllegalStateException("Player unavailable");
                for (Shot next : alternatives) {
                    ServerLevel level = server.getLevel(next.dimension());
                    if (level == null) throw new IllegalStateException("Dimension unavailable: " + next.dimension());
                    BlockPos position = position(level, next);
                    if (position == null) {
                        Agartha.LOGGER.info("No nearby {} for screenshot seed {}", next.biome(), seed);
                        continue;
                    }
                    server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                    // Other dimensions use DerivedLevelData: setDayTime there is a no-op.
                    server.overworld().setDayTime(next.time());
                    level.resetWeatherCycle();
                    player.teleportTo(level, position.getX() + 0.5, position.getY(), position.getZ() + 0.5,
                            next.yaw(), next.pitch());
                    Agartha.LOGGER.info("Preparing screenshot {} at {} (clock {})", next.name(), position, next.time());
                    for (String[] command : commands) {
                        if (!command[0].equals(next.name())) continue;
                        if (command[1].startsWith("!")) client.execute(() -> clientCommand(client, command[1], position));
                        else server.getCommands().performPrefixedCommand(
                                player.createCommandSourceStack().withPermission(4), command[1]);
                    }
                    client.execute(() -> {
                        camera = position;
                        readySince = 0;
                        shot = next;
                        positioning = false;
                    });
                    return;
                }
                throw new IllegalStateException("No biome available for " + alternatives.getFirst().name());
            } catch (RuntimeException e) {
                Agartha.LOGGER.error("Could not prepare screenshot", e);
                client.execute(() -> {
                    finished = true;
                    client.stop();
                });
            }
        });
    }

    private static void clientCommand(Minecraft client, String command, BlockPos camera) {
        String[] words = command.split(" ");
        switch (words[0]) {
            case "!curvature" -> dev.agartha.config.AgarthaConfig.HOLLOW_CURVATURE.set(Double.parseDouble(words[1]));
            case "!graphics" -> client.options.graphicsMode().set(
                    net.minecraft.client.GraphicsStatus.valueOf(words[1].toUpperCase(java.util.Locale.ROOT)));
            // 1.21.1 cannot turn fog off altogether: biome or vanilla.
            case "!fog" -> dev.agartha.config.AgarthaConfig.BIOME_FOG.set(words[1].equals("biome"));
            case "!markers" -> {
                double x = camera.getX() + .5, y = camera.getY() - Integer.parseInt(words[1]), z = camera.getZ() + .5
                        + (words.length > 2 ? Integer.parseInt(words[2]) : 0);
                // A two-minute warning, so that the fill is somewhere on its way in the picture.
                int ticks = 2400, hold = 1_000_000;
                var zones = List.of(
                        DangerZone.sector(DangerZone.Kind.DANGER, x - 9, y, z + 6, 0, 8, Math.PI / 2, .7, ticks),
                        DangerZone.disc(DangerZone.Kind.SAFE, x - 2, y, z + 11, 3, ticks),
                        DangerZone.ring(DangerZone.Kind.JUMP, x + 7, y, z + 11, 2, 5, ticks),
                        DangerZone.lane(DangerZone.Kind.SUMMON, x - 9, y, z + 19, 0, 18, 1.5, ticks));
                for (int i = 0; i < zones.size(); i++)
                    DangerZoneRenderer.receive(new DangerZonePayload(-1, i, zones.get(i).holding(hold)));
            }
            case "!plants" -> dev.agartha.config.AgarthaConfig.PLANTS_3D.set(words[1].equals("3d"));
            case "!loose" -> loose = words[1].equals("on");
            case "!hud" -> client.options.hideGui = !words[1].equals("on");
            default -> throw new IllegalArgumentException(command);
        }
    }

    private static BlockPos position(ServerLevel level, Shot shot) {
        if (shot.isMaw()) return mawSeamView(level, shot);
        if (shot.biome().equals("at")) {
            level.getChunk(shot.x() >> 4, shot.z() >> 4);
            return new BlockPos(shot.x(), shot.elevation(), shot.z());
        }
        var key = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, shot.biome()));
        var origin = new BlockPos(shot.x(), 192, shot.z());
        var biomeSource = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        if (!biomeSource.getNoiseBiome(origin.getX() >> 2, origin.getY() >> 2, origin.getZ() >> 2, sampler).is(key)) {
            var found = biomeSource.findBiomeHorizontal(origin.getX(), origin.getY(), origin.getZ(), 24000,
                    16, biome -> biome.is(key), RandomSource.create(0), true, sampler);
            if (found == null) return null;
            origin = found.getFirst();
        }
        int x = origin.getX();
        int z = origin.getZ();
        // Bring the target chunk to FULL before reading its surface height.
        level.getChunk(x >> 4, z >> 4);
        int height = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        return new BlockPos(x, height + shot.elevation(), z);
    }

    /** A view down onto a Maw seam: {@code elevation} blocks above the seam at the Maw's
     *  centre. Agartha's hub Maw first (every crossing arrives there), else the nearest
     *  seed-chosen Maw site to the shot's x/z. */
    private static BlockPos mawSeamView(ServerLevel level, Shot shot) {
        java.util.List<BlockPos> candidates = new ArrayList<>();
        if (level.dimension().equals(AGARTHA_LEVEL)) {
            // The hub Maw is built by the first crossing; build it as a crossing would.
            BlockPos hub = dev.agartha.crossing.AgarthaCrossing.agarthaHubMaw(level);
            dev.agartha.world.PolarMawFeature.ensureReturnPlatform(level, hub.getX(), hub.getZ());
            candidates.add(hub);
        }
        BlockPos site = nearestMawSite(level, shot.x(), shot.z());
        if (site != null) candidates.add(site);
        for (BlockPos centre : candidates) {
            level.getChunk(centre.getX() >> 4, centre.getZ() >> 4); // generates the Maw
            BlockPos seam = new BlockPos(centre.getX(), level.getMinBuildHeight(), centre.getZ());
            if (level.getBlockState(seam).getBlock() instanceof dev.agartha.registry.MawSkyViewBlock) {
                return seam.above(shot.elevation());
            }
            Agartha.LOGGER.info("No seam at Maw candidate {} in {}", centre, level.dimension().location());
        }
        return null;
    }

    private static BlockPos nearestMawSite(ServerLevel level, int x, int z) {
        int rate = dev.agartha.world.PolarMawLocator.chance(level);
        int originX = x >> 4, originZ = z >> 4;
        for (int ring = 0; ring <= 256; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int chunkX = originX + dx, chunkZ = originZ + dz;
                    if (!dev.agartha.world.PolarMawLocator.isMawChunk(level.getSeed(), chunkX, chunkZ, rate)) continue;
                    int siteX = (chunkX << 4) + 8, siteZ = (chunkZ << 4) + 8;
                    if (dev.agartha.world.PolarMawFeature.predictSite(level, siteX, siteZ)) return new BlockPos(siteX, 0, siteZ);
                }
            }
        }
        return null;
    }

    private void captureFrame(RenderFrameEvent.Post event) {
        if (shot == null || positioning || saving) return;
        Minecraft client = Minecraft.getInstance();
        if (client.screen != null || client.getOverlay() != null || client.player == null || client.level == null
                || !client.level.dimension().equals(shot.dimension())
                || !loose && client.player.distanceToSqr(camera.getX() + 0.5, camera.getY(), camera.getZ() + 0.5) > 4) {
            readySince = 0;
            waiting("the player, at " + (client.player == null ? null : client.player.position()) + " behind " + client.screen);
            return;
        }
        long now = System.nanoTime();
        if (!terrainReady(client) || !distantTerrainReady(now)) return;
        if (readySince == 0) {
            readySince = now;
            Agartha.LOGGER.info("Terrain ready for {}", shot.name());
        }
        if (now - readySince < settleNanos) return;
        saving = true;
        Path destination = job.resolve(shot.name() + ".png");
        try (var image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            image.writeToFile(destination);
        } catch (IOException e) {
            throw new IllegalStateException("Could not save " + destination, e);
        }
        Agartha.LOGGER.info("Captured {}", destination.getFileName());
        shot = null;
        saving = false;
    }

    /** Says every ten seconds what a picture is waiting for. */
    private void waiting(String what) {
        long now = System.nanoTime();
        if (now < nextNote) return;
        nextNote = now + TimeUnit.SECONDS.toNanos(10);
        Agartha.LOGGER.info("Screenshot waits for {}", what);
    }

    private boolean terrainReady(Minecraft client) {
        int cx = camera.getX() >> 4;
        int cz = camera.getZ() >> 4;
        int viewDistance = client.options.getEffectiveRenderDistance();
        for (int dx = -viewDistance; dx <= viewDistance; dx++) {
            for (int dz = -viewDistance; dz <= viewDistance; dz++) {
                if (ChunkTrackingView.isInViewDistance(cx, cz, viewDistance, cx + dx, cz + dz)
                        && client.level.getChunkSource().getChunk(cx + dx, cz + dz, ChunkStatus.FULL, false) == null) {
                    waiting("chunk " + (cx + dx) + " " + (cz + dz));
                    return false;
                }
            }
        }
        if (client.levelRenderer.countRenderedSections() == 0) {
            waiting("anything to see");
            return shot.pitch() < -60; // nothing but sky up there
        }
        return client.levelRenderer.hasRenderedAllSections();
    }

    private boolean distantTerrainReady(long now) {
        if (lodReady) return true;
        if (lodCheck != null && lodCheck.isDone()) {
            lodReady = lodCheck.join();
            lodCheck = null;
            if (lodReady) return true;
        }
        if (lodCheck == null && now >= nextLodCheck) {
            nextLodCheck = now + TimeUnit.SECONDS.toNanos(3);
            BlockPos center = camera;
            lodCheck = CompletableFuture.supplyAsync(() -> DistantTerrainReadiness.ready(center, lodDistance));
        }
        return false;
    }

    /** A biome view in Agartha, or with biome {@code maw:overworld} / {@code maw:agartha} a
     *  view down onto a Maw seam in that dimension. */
    private record Shot(String name, String biome, int x, int z, int time, int elevation, float yaw, float pitch) {
        boolean isMaw() {
            return biome.startsWith("maw:");
        }

        ResourceKey<Level> dimension() {
            return biome.equals("maw:overworld") ? Level.OVERWORLD : AGARTHA_LEVEL;
        }
    }
}
