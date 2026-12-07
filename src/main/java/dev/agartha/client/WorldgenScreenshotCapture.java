package dev.agartha.client;

import dev.agartha.Agartha;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameType;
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

/** Opt-in client driver for tools/sample_screenshots.py. */
final class WorldgenScreenshotCapture {
    private static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));
    private final Path job;
    private final long seed;
    private final long settleNanos;
    private final int lodDistance;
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
    private boolean lodReady;
    private CompletableFuture<Boolean> lodCheck;

    private WorldgenScreenshotCapture(Path job) throws IOException {
        this.job = job;
        var lines = Files.readAllLines(job.resolve("shots.tsv"));
        seed = Long.parseLong(lines.get(0));
        settleNanos = TimeUnit.SECONDS.toNanos(Long.parseLong(lines.get(1)));
        lodDistance = Integer.parseInt(lines.get(2));
        for (String line : lines.subList(3, lines.size())) {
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

    static void register() {
        String directory = System.getProperty("agartha.screenshotJob");
        if (directory == null) return;
        try {
            var capture = new WorldgenScreenshotCapture(Path.of(directory));
            NeoForge.EVENT_BUS.addListener(capture::lockInput);
            NeoForge.EVENT_BUS.addListener(capture::tick);
            NeoForge.EVENT_BUS.addListener(capture::captureFrame);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read screenshot job", e);
        }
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
        if (!started && client.isGameLoadFinished() && client.gui.screen() instanceof TitleScreen) {
            started = true;
            if (!client.gui.hud.isHidden()) client.gui.hud.toggle();
            client.options.pauseOnLostFocus = false;
            client.options.cloudStatus().set(CloudStatus.OFF);
            var settings = new LevelSettings("Agartha Screenshot Survey", GameType.SPECTATOR,
                    LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("survey", settings, new WorldOptions(seed, true, false),
                    WorldPresets::createNormalWorldDimensions, client.gui.screen());
            return;
        }
        var server = client.getSingleplayerServer();
        if (server != null && client.gui.screen() instanceof PauseScreen) client.gui.setScreen(null);
        if (client.player == null || server == null || client.gui.screen() != null || shot != null || positioning || saving) return;
        var alternatives = shots.poll();
        if (alternatives == null) {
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
                    var clock = level.dimensionType().defaultClock().orElseThrow();
                    server.clockManager().setPaused(clock, true);
                    server.clockManager().setTotalTicks(clock, next.time());
                    level.resetWeatherCycle();
                    if (!player.teleportTo(level, position.getX() + 0.5, position.getY(), position.getZ() + 0.5,
                            Set.of(), next.yaw(), next.pitch(), true)) {
                        throw new IllegalStateException("Could not teleport to " + next.biome());
                    }
                    Agartha.LOGGER.info("Preparing screenshot {} at {} (clock {})", next.name(), position, next.time());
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

    private static BlockPos position(ServerLevel level, Shot shot) {
        if (shot.isMaw()) return mawSeamView(level, shot);
        var key = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, shot.biome()));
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
            BlockPos seam = new BlockPos(centre.getX(), level.getMinY(), centre.getZ());
            if (level.getBlockState(seam).getBlock() instanceof dev.agartha.registry.MawSkyViewBlock) {
                return seam.above(shot.elevation());
            }
            Agartha.LOGGER.info("No seam at Maw candidate {} in {}", centre, level.dimension().identifier());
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
        if (client.gui.screen() != null || client.gui.overlay() != null || client.player == null || client.level == null
                || !client.level.dimension().equals(shot.dimension())
                || client.player.distanceToSqr(camera.getX() + 0.5, camera.getY(), camera.getZ() + 0.5) > 4) {
            readySince = 0;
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
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(destination);
            } catch (IOException e) {
                throw new IllegalStateException("Could not save " + destination, e);
            }
            Agartha.LOGGER.info("Captured {}", destination.getFileName());
            client.execute(() -> {
                shot = null;
                saving = false;
            });
        });
    }

    private boolean terrainReady(Minecraft client) {
        int cx = camera.getX() >> 4;
        int cz = camera.getZ() >> 4;
        int viewDistance = client.options.getEffectiveRenderDistance();
        for (int dx = -viewDistance; dx <= viewDistance; dx++) {
            for (int dz = -viewDistance; dz <= viewDistance; dz++) {
                if (ChunkTrackingView.isInViewDistance(cx, cz, viewDistance, cx + dx, cz + dz)
                        && client.level.getChunkSource().getChunk(cx + dx, cz + dz, ChunkStatus.FULL, false) == null) {
                    return false;
                }
            }
        }
        if (client.levelRenderer.visibleSections().isEmpty()) return false;
        if (sodium) return client.levelRenderer.hasRenderedAllSections();
        // Vanilla's global queue also contains translucency resort jobs. Those can
        // keep running after the visible terrain meshes have already been built.
        for (var section : client.levelRenderer.visibleSections()) {
            if (hasAllNeighbors(client, section.getSectionNode()) && section.getSectionMesh() == CompiledSectionMesh.UNCOMPILED) return false;
        }
        return true;
    }

    /** 26.2 dropped RenderSection.hasAllNeighbors: a section only meshes once its eight neighbouring chunks are loaded. */
    private static boolean hasAllNeighbors(Minecraft client, long sectionNode) {
        int x = net.minecraft.core.SectionPos.x(sectionNode);
        int z = net.minecraft.core.SectionPos.z(sectionNode);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0)
                        && client.level.getChunkSource().getChunk(x + dx, z + dz, ChunkStatus.FULL, false) == null) return false;
            }
        }
        return true;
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
