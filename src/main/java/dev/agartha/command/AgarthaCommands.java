package dev.agartha.command;

import com.electronwill.nightconfig.toml.TomlParser;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.datafixers.util.Pair;
import dev.agartha.Agartha;
import dev.agartha.climbing.Climbing;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.crossing.CrossingAttachment;
import dev.agartha.network.CrossingStartedPayload;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.world.PolarMawFeature;
import dev.agartha.world.PolarMawFeature.MawType;
import dev.agartha.world.WorldgenProfiler;
import dev.agartha.world.WorldgenWarmup;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class AgarthaCommands {
    private static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
            Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
    );
    private static final List<String> MAW_TARGETS = java.util.stream.Stream.concat(
            java.util.stream.Stream.of("polar_maw"),
            java.util.Arrays.stream(MawType.values()).map(MawType::commandName)
    ).toList();
    private static final int MAW_SEARCH_RADIUS_CHUNKS = 64;
    /** {@code leyline}: the closest point on any line; {@code leyline_node}: the closest node;
     *  {@code leyline_far} (debug): the point within a grid cell of the player furthest from
     *  every line, where vegetation is thinnest and laced trees rarest. */
    private static final List<String> LEYLINE_TARGETS = List.of("leyline", "leyline_node", "leyline_far");
    private static final int WARMUP_RADIUS = 2;
    private static final int WARMUP_REGION_CHUNKS = (WARMUP_RADIUS * 2 + 1) * (WARMUP_RADIUS * 2 + 1);
    private static final int BIOME_SEARCH_RADIUS = 16_000;
    private static final int BIOME_SAMPLE_RESOLUTION_HORIZONTAL = 32;
    private static final int BIOME_SAMPLE_RESOLUTION_VERTICAL = 16;
    private static final int CLIMATE_LOG_CAP = 12;
    private static final double LAND_CONTINENTALNESS_MIN = -0.32;
    private static final double HIGH_VERTICALITY_MAX_EROSION = -0.35;
    private static final double MEDIUM_VERTICALITY_MAX_EROSION = 0.35;
    private static final String[] CLIMATE_PARAMETER_NAMES = {"T", "H", "C", "E", "D", "W"};
    private static final Set<String> DEPTH_RESTRICTED_BIOMES = Set.of(
            "agartha:dreaming_deep",
            "agartha:azure_caverns",
            "agartha:understory"
    );
    private static final SuggestionProvider<CommandSourceStack> BIOME_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(
                    findTargets(context.getSource().registryAccess()),
                    builder
            );

    private AgarthaCommands() {
    }

    private static boolean isMawTarget(String name) {
        return name.equals("polar_maw") || MawType.fromCommandName(name) != null;
    }

    private static List<String> findTargets(RegistryAccess registryAccess) {
        Stream<String> biomes = registryAccess.registryOrThrow(Registries.BIOME).keySet().stream()
                .filter(identifier -> identifier.getNamespace().equals(Agartha.MOD_ID))
                .map(ResourceLocation::getPath)
                .sorted();
        return Stream.concat(Stream.concat(biomes, MAW_TARGETS.stream()), LEYLINE_TARGETS.stream()).toList();
    }

    private static boolean isAgarthaBiome(ServerLevel level, String name) {
        return level.registryAccess().registryOrThrow(Registries.BIOME).keySet().stream()
                .anyMatch(key -> key.getNamespace().equals(Agartha.MOD_ID)
                        && key.getPath().equals(name));
    }

    private static Component mawTypeName(MawType type) {
        String suffix = type.commandName().substring("polar_maw_".length());
        return Component.translatable("commands.agartha.maw.type." + suffix);
    }

    private static PolarMawLocation findNearestPolarMaw(CommandSourceStack source, MawType requestedType) {
        ServerPlayer player = source.getPlayer();
        ServerLevel level = player != null && player.serverLevel().dimension().equals(AGARTHA_LEVEL)
            ? player.serverLevel()
                : source.getServer().overworld();
        BlockPos origin = player != null && player.serverLevel() == level
                ? player.blockPosition()
                : BlockPos.ZERO;
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        long maxDistanceSquared = (long) MAW_SEARCH_RADIUS_CHUNKS * MAW_SEARCH_RADIUS_CHUNKS;
        long nearestDistanceSquared = Long.MAX_VALUE;
        PolarMawLocation nearest = null;

        for (int chunkX = originChunkX - MAW_SEARCH_RADIUS_CHUNKS;
             chunkX <= originChunkX + MAW_SEARCH_RADIUS_CHUNKS;
             chunkX++) {
            for (int chunkZ = originChunkZ - MAW_SEARCH_RADIUS_CHUNKS;
                 chunkZ <= originChunkZ + MAW_SEARCH_RADIUS_CHUNKS;
                 chunkZ++) {
                long dx = (long) chunkX - originChunkX;
                long dz = (long) chunkZ - originChunkZ;
                if (dx * dx + dz * dz > maxDistanceSquared) {
                    continue;
                }
                var chunk = level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }

                int minX = chunkX << 4;
                int minZ = chunkZ << 4;
                for (int localX = 4; localX <= 11; localX++) {
                    for (int localZ = 4; localZ <= 11; localZ++) {
                        int x = minX + localX;
                        int z = minZ + localZ;
                        long candidateDx = (long) x - origin.getX();
                        long candidateDz = (long) z - origin.getZ();
                        long distanceSquared = candidateDx * candidateDx + candidateDz * candidateDz;
                        if (distanceSquared >= nearestDistanceSquared) {
                            continue;
                        }
                        int rimRadius = polarMawRimRadius(level, x, z, level.getMinBuildHeight());
                        if (rimRadius == 0) {
                            continue;
                        }
                        MawType type = PolarMawFeature.findMawType(level, x, z, rimRadius);
                        if (requestedType != null && type != requestedType) {
                            continue;
                        }
                        nearestDistanceSquared = distanceSquared;
                        nearest = new PolarMawLocation(level, new BlockPos(x, level.getMinBuildHeight(), z), type);
                    }
                }
            }
        }
        return nearest;
    }

    private static int polarMawRimRadius(
            ServerLevel level,
            int x,
            int z,
            int seamY
    ) {
        int viewRadius = PolarMawFeature.mawViewCentreRadius(level.getBlockState(new BlockPos(x, seamY, z)));
        if (viewRadius != 0) {
            return viewRadius + 1;
        }
        int radius = completeMawRimRadius(
                level,
                x,
                seamY,
                z,
                new int[]{3, 6, PolarMawFeature.LARGE_OPENING_RADIUS + 1}
        );
        if (radius == 0 && level.dimension().equals(Level.OVERWORLD) && level.getMinBuildHeight() < 0) {
            return completeMawRimRadius(level, x, 0, z, new int[]{3, 6});
        }
        return radius;
    }

    private static int completeMawRimRadius(
            ServerLevel level,
            int x,
            int y,
            int z,
            int[] radii
    ) {
        if (!level.isEmptyBlock(new BlockPos(x, y, z))) {
            return 0;
        }
        for (int radius : radii) {
            boolean completeRim = true;
            for (int dx = -radius; dx <= radius && completeRim; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == radius
                            && (!level.hasChunkAt(new BlockPos(x + dx, y, z + dz))
                                    || !level.getBlockState(new BlockPos(x + dx, y, z + dz))
                                            .is(AgarthaBlocks.CRUSTGLASS.get()))) {
                        completeRim = false;
                        break;
                    }
                }
            }
            if (completeRim) {
                return radius;
            }
        }
        return 0;
    }

    private static Runnable reloadBalance = () -> {};

    public static void setBalanceReload(Runnable reload) {
        reloadBalance = reload;
    }

    private static int reload(CommandSourceStack source) {
        try {
            var serverConfig = ModConfigs.getModConfigs(Agartha.MOD_ID).stream()
                    .filter(config -> config.getSpec() == AgarthaConfig.SERVER_SPEC)
                    .findFirst().orElseThrow();
            try (var reader = Files.newBufferedReader(serverConfig.getFullPath())) {
                var saved = new TomlParser().parse(reader);
                if (!AgarthaConfig.SERVER_SPEC.isCorrect(saved)) {
                    throw new IllegalArgumentException("Invalid " + serverConfig.getFileName());
                }
                reloadBalance.run();
                serverConfig.getLoadedConfig().config().putAll(saved);
                AgarthaConfig.SERVER_SPEC.afterReload();
            }
        } catch (IOException | RuntimeException error) {
            Agartha.LOGGER.error("Could not reload Agartha settings", error);
            source.sendFailure(Component.literal("Agartha settings reload failed. Check the server log."));
            return 0;
        }
        var server = source.getServer();
        var selected = List.copyOf(server.getPackRepository().getSelectedIds());
        source.sendSuccess(() -> Component.literal("Agartha settings reloaded. Reloading active data packs…"), false);
        server.reloadResources(selected).whenCompleteAsync((ignored, error) -> {
            if (error != null) {
                Agartha.LOGGER.error("Data pack reload failed", error);
                source.sendFailure(Component.literal("Data pack reload failed. See the server log."));
            } else {
                source.sendSuccess(() -> Component.literal("Agartha reload complete. Startup-only settings, registries and world generation require a restart."), true);
            }
        }, server);
        return 1;
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("agartha")
                .then(Commands.literal("toggle")
                        .then(Commands.literal("climbing").executes(context -> toggleClimbing(context.getSource()))))
                .then(Commands.literal("reload").requires(AgarthaCommands::operator)
                        .executes(context -> reload(context.getSource())))
                .then(dev.agartha.vril.ShrineTravel.command())
                .then(dev.agartha.vril.ShrineTravel.nameCommand())
                .then(dev.agartha.world.weather.WeatherEffects.command().requires(AgarthaCommands::operator))
                .then(dev.agartha.world.weather.VolcanoEruptions.command().requires(AgarthaCommands::operator))
                .then(Commands.literal("tp").requires(AgarthaCommands::operator)
                        .executes(context -> teleportToSurface(context.getSource()))
                        .then(Commands.argument("biome", StringArgumentType.word())
                                .suggests(BIOME_SUGGESTIONS)
                                .executes(context -> teleportToBiome(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "biome")
                                )))
                        .then(Commands.argument("x", DoubleArgumentType.doubleArg(-30_000_000, 30_000_000))
                                .then(Commands.argument("y", DoubleArgumentType.doubleArg(0, 767))
                                        .then(Commands.argument("z", DoubleArgumentType.doubleArg(-30_000_000, 30_000_000))
                                                .executes(context -> teleport(
                                                        context.getSource(),
                                                        DoubleArgumentType.getDouble(context, "x"),
                                                        DoubleArgumentType.getDouble(context, "y"),
                                                        DoubleArgumentType.getDouble(context, "z")
                                                ))))))
                .then(Commands.literal("find").requires(AgarthaCommands::operator)
                        .then(Commands.argument("biome", StringArgumentType.word())
                                .suggests(BIOME_SUGGESTIONS)
                                .executes(context -> findBiome(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "biome")
                                ))))
                .then(BossCommands.node().requires(AgarthaCommands::operator))
                .then(SunCommands.node().requires(AgarthaCommands::operator))
                .then(VrilCommands.node().requires(AgarthaCommands::operator))
                .then(NpcCommands.node().requires(AgarthaCommands::operator))
                .then(QuestCommands.node().requires(AgarthaCommands::operator))
                .then(Commands.literal("debug").requires(AgarthaCommands::operator)
                        .then(Commands.literal("surface")
                                .executes(context -> debugSurface(context.getSource(), 64))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(16, 512))
                                        .executes(context -> debugSurface(
                                                context.getSource(),
                                                IntegerArgumentType.getInteger(context, "radius")
                                        ))))
                        .then(Commands.literal("worldgen")
                                .then(Commands.literal("start")
                                .executes(context -> startWorldgenProfiling(context.getSource(), 10))
                                .then(Commands.argument("intervalSeconds", IntegerArgumentType.integer(1, 3600))
                                    .executes(context -> startWorldgenProfiling(
                                        context.getSource(),
                                        IntegerArgumentType.getInteger(context, "intervalSeconds")
                                    ))))
                                .then(Commands.literal("stop")
                                        .executes(context -> stopWorldgenProfiling(context.getSource())))
                                .then(Commands.literal("report")
                                        .executes(context -> reportWorldgenProfiling(context.getSource())))
                                .then(Commands.literal("reset")
                                        .executes(context -> resetWorldgenProfiling(context.getSource()))))
                        .then(Commands.literal("crossing_trigger")
                                .then(Commands.literal("status")
                                        .executes(context -> crossingTriggerStatus(context.getSource())))
                                .then(Commands.literal("place")
                                        .then(Commands.argument("x", IntegerArgumentType.integer(-30_000_000, 30_000_000))
                                                .then(Commands.argument("y", IntegerArgumentType.integer(-2048, 2048))
                                                        .then(Commands.argument("z", IntegerArgumentType.integer(-30_000_000, 30_000_000))
                                                                .executes(context -> placeCrossingTrigger(
                                                                        context.getSource(),
                                                                        IntegerArgumentType.getInteger(context, "x"),
                                                                        IntegerArgumentType.getInteger(context, "y"),
                                                                        IntegerArgumentType.getInteger(context, "z")))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("x", IntegerArgumentType.integer(-30_000_000, 30_000_000))
                                                .then(Commands.argument("y", IntegerArgumentType.integer(-2048, 2048))
                                                        .then(Commands.argument("z", IntegerArgumentType.integer(-30_000_000, 30_000_000))
                                                                .executes(context -> removeCrossingTrigger(
                                                                        context.getSource(),
                                                                        IntegerArgumentType.getInteger(context, "x"),
                                                                        IntegerArgumentType.getInteger(context, "y"),
                                                                        IntegerArgumentType.getInteger(context, "z"))))))))));
    }

    private static boolean operator(CommandSourceStack source) {
        return source.hasPermission(2);
    }

    private static int toggleClimbing(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean enabled = Climbing.toggle(player);
        source.sendSuccess(() -> Component.translatable(
                enabled ? "commands.agartha.toggle_climbing.enabled"
                        : "commands.agartha.toggle_climbing.disabled"), true);
        return enabled ? 1 : 0;
    }

    private static int startWorldgenProfiling(CommandSourceStack source, int intervalSeconds) {
        WorldgenProfiler.start(intervalSeconds);
        source.sendSuccess(() -> Component.literal(
                "Agartha worldgen profiling started; counters reset; live summaries every "
                        + intervalSeconds + "s."), true);
        return 1;
    }

    private static int stopWorldgenProfiling(CommandSourceStack source) {
        WorldgenProfiler.stop();
        source.sendSuccess(() -> Component.literal("Agartha worldgen profiling stopped."), true);
        return reportWorldgenProfiling(source);
    }

    private static int resetWorldgenProfiling(CommandSourceStack source) {
        WorldgenProfiler.reset();
        source.sendSuccess(() -> Component.literal("Agartha worldgen profiling counters reset."), true);
        return 1;
    }

    private static int crossingTriggerStatus(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(
                "Agartha crossing debug trigger: " + (AgarthaConfig.debugCrossingBlock() ? "enabled" : "disabled")
                        + "; use /agartha debug crossing_trigger place <x> <y> <z> to place one."), false);
        return 1;
    }

    private static int placeCrossingTrigger(CommandSourceStack source, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        ServerLevel level = source.getLevel();
        if (!level.hasChunkAt(pos)) {
            source.sendFailure(Component.literal("The target chunk is not loaded."));
            return 0;
        }
        level.setBlock(pos, AgarthaBlocks.CROSSING_DEBUG_TRIGGER.get().defaultBlockState(), 3);
        source.sendSuccess(() -> Component.literal("Placed Agartha crossing debug trigger at " + pos + "."), true);
        return 1;
    }

    private static int removeCrossingTrigger(CommandSourceStack source, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        ServerLevel level = source.getLevel();
        if (!level.getBlockState(pos).is(AgarthaBlocks.CROSSING_DEBUG_TRIGGER)) {
            source.sendFailure(Component.literal("No Agartha crossing debug trigger is present at " + pos + "."));
            return 0;
        }
        level.removeBlock(pos, false);
        source.sendSuccess(() -> Component.literal("Removed Agartha crossing debug trigger at " + pos + "."), true);
        return 1;
    }

    private static int reportWorldgenProfiling(CommandSourceStack source) {
        List<WorldgenProfiler.Snapshot> snapshots = WorldgenProfiler.snapshots();
        List<String> lines = new ArrayList<>();
        lines.add(String.format(
            "Agartha custom worldgen feature timing (%s, live every %ds, elapsed %ds):",
            WorldgenProfiler.isEnabled() ? "running" : "stopped",
            WorldgenProfiler.liveIntervalSeconds(),
            WorldgenProfiler.elapsedSeconds()));
        if (snapshots.isEmpty()) {
            lines.add("  no placements recorded; start profiling and generate new chunks");
        } else {
            for (WorldgenProfiler.Snapshot snapshot : snapshots) {
                lines.add(String.format(
                        "  %-28s %s",
                        snapshot.name(), snapshot.format()));
            }
        }
        for (String line : lines) {
            Agartha.LOGGER.info(line);
        }
        source.sendSuccess(() -> Component.literal(String.join("\n", lines)), false);
        return 1;
    }

    private static int debugSurface(CommandSourceStack source, int radius) {
        ServerLevel level = getAgarthaLevel(source);
        if (level == null) {
            return 0;
        }
        BlockPos center = source.getPlayer() != null ? source.getPlayer().blockPosition() : BlockPos.ZERO;
        int step = 4;
        int minSurface = Integer.MAX_VALUE;
        int maxSurface = Integer.MIN_VALUE;
        int samples = 0;
        Set<Integer> distinctHeights = new HashSet<>();
        Map<String, int[]> perBiome = new LinkedHashMap<>();
        Map<String, double[]> perBiomeProfile = new LinkedHashMap<>();
        double minProfile = Double.POSITIVE_INFINITY;
        double maxProfile = Double.NEGATIVE_INFINITY;
        Climate.Sampler climateSampler = createClimateSampler(level);
        List<String> climateLines = new ArrayList<>();
        int climateLogged = 0;
        int depthBiomeSamples = 0;
        double minDepth = Double.MAX_VALUE;
        double maxDepth = Double.MIN_VALUE;
        int verticalitySamples = 0;
        int[] verticalityCounts = new int[3];
        double minErosion = Double.MAX_VALUE;
        double maxErosion = -Double.MAX_VALUE;
        Map<String, int[]> perBiomeVerticality = new LinkedHashMap<>();
        Map<String, ClimateStats> perBiomeClimate = new LinkedHashMap<>();
        for (int x = center.getX() - radius; x <= center.getX() + radius; x += step) {
            for (int z = center.getZ() - radius; z <= center.getZ() + radius; z += step) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null || !chunk.getHighestGeneratedStatus().isOrAfter(ChunkStatus.FULL)) {
                    continue;
                }
                int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                String biomeName = level.getBiome(new BlockPos(x, surfaceY, z)).getRegisteredName();
                minSurface = Math.min(minSurface, surfaceY);
                maxSurface = Math.max(maxSurface, surfaceY);
                distinctHeights.add(surfaceY);
                int[] stats = perBiome.computeIfAbsent(
                        biomeName, key -> new int[]{0, Integer.MAX_VALUE, Integer.MIN_VALUE});
                stats[0]++;
                stats[1] = Math.min(stats[1], surfaceY);
                stats[2] = Math.max(stats[2], surfaceY);
                double profileY = surfaceY;
                minProfile = Math.min(minProfile, profileY);
                maxProfile = Math.max(maxProfile, profileY);
                double[] profile = perBiomeProfile.computeIfAbsent(biomeName,
                        key -> new double[]{Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY});
                profile[0] = Math.min(profile[0], profileY);
                profile[1] = Math.max(profile[1], profileY);
                samples++;
                if (climateSampler != null) {
                    Climate.TargetPoint climate = climateSampler.sample(
                            QuartPos.fromBlock(x), QuartPos.fromBlock(surfaceY), QuartPos.fromBlock(z));
                    perBiomeClimate.computeIfAbsent(biomeName, key -> new ClimateStats()).add(climate);
                    double continentalness = Climate.unquantizeCoord(climate.continentalness());
                    if (continentalness >= LAND_CONTINENTALNESS_MIN) {
                        double erosion = Climate.unquantizeCoord(climate.erosion());
                        int band = erosion < HIGH_VERTICALITY_MAX_EROSION
                                ? 0
                                : erosion < MEDIUM_VERTICALITY_MAX_EROSION ? 1 : 2;
                        verticalitySamples++;
                        verticalityCounts[band]++;
                        minErosion = Math.min(minErosion, erosion);
                        maxErosion = Math.max(maxErosion, erosion);
                        perBiomeVerticality.computeIfAbsent(biomeName, key -> new int[3])[band]++;
                    }
                    if (DEPTH_RESTRICTED_BIOMES.contains(biomeName)) {
                        double depth = Climate.unquantizeCoord(climate.depth());
                        depthBiomeSamples++;
                        minDepth = Math.min(minDepth, depth);
                        maxDepth = Math.max(maxDepth, depth);
                        if (climateLogged < CLIMATE_LOG_CAP) {
                            climateLines.add(String.format(
                                    "  %-20s @ (%d, %d, %d)  T=%.3f H=%.3f C=%.3f E=%.3f D=%.3f W=%.3f",
                                    biomeName, x, surfaceY, z,
                                    Climate.unquantizeCoord(climate.temperature()),
                                    Climate.unquantizeCoord(climate.humidity()),
                                    continentalness,
                                    Climate.unquantizeCoord(climate.erosion()),
                                    depth,
                                    Climate.unquantizeCoord(climate.weirdness())
                            ));
                            climateLogged++;
                        }
                    }
                }
            }
        }
        if (samples == 0) {
            source.sendFailure(Component.literal("No fully-generated chunks in range; move closer to terrain and retry."));
            return 0;
        }
        List<String> lines = new ArrayList<>();
        lines.add(String.format(
                "Agartha surface sample around (%d, %d): %d samples, radius %d, step %d",
                center.getX(), center.getZ(), samples, radius, step));
        lines.add(String.format(
                "  Overall surface Y (WORLD_SURFACE_WG): min=%d max=%d distinct=%d",
                minSurface, maxSurface, distinctHeights.size()));
        lines.add(String.format(
                "  Current generator terrain profile Y: min=%.2f max=%.2f (before water/vegetation; saved chunks may differ)",
                minProfile, maxProfile));
        for (Map.Entry<String, int[]> entry : perBiome.entrySet()) {
            int[] stats = entry.getValue();
            double[] profile = perBiomeProfile.get(entry.getKey());
            lines.add(String.format(
                    "  %-42s count=%-4d surfaceY min=%d max=%d currentProfileY min=%.2f max=%.2f",
                    entry.getKey(), stats[0], stats[1], stats[2], profile[0], profile[1]));
        }
        if (climateSampler != null) {
            lines.add("  Sampled climate parameter ranges by surface biome (T temperature, H humidity, C continentalness, E erosion, D depth, W weirdness):");
            for (Map.Entry<String, ClimateStats> entry : perBiomeClimate.entrySet()) {
                lines.add(String.format("    %-42s %s", entry.getKey(), entry.getValue().format()));
            }
        }
        if (climateSampler != null) {
            lines.add(String.format(
                    "  Land verticality (C >= %.2f; E high < %.2f, medium < %.2f, otherwise low):",
                    LAND_CONTINENTALNESS_MIN,
                    HIGH_VERTICALITY_MAX_EROSION,
                    MEDIUM_VERTICALITY_MAX_EROSION));
            if (verticalitySamples > 0) {
                lines.add(String.format(
                        "    %d samples, erosion E min=%.3f max=%.3f; high=%d medium=%d low=%d",
                        verticalitySamples, minErosion, maxErosion,
                        verticalityCounts[0], verticalityCounts[1], verticalityCounts[2]));
                for (Map.Entry<String, int[]> entry : perBiomeVerticality.entrySet()) {
                    int[] counts = entry.getValue();
                    lines.add(String.format(
                            "    %-42s high=%-4d medium=%-4d low=%d",
                            entry.getKey(), counts[0], counts[1], counts[2]));
                }
            } else {
                lines.add("    no land samples (continentalness below the land cutoff)");
            }
        }
        if (depthBiomeSamples > 0) {
            lines.add("  Depth-restricted biomes (dreaming_deep/azure_caverns/understory) selected at the sampled surface:");
            lines.add(String.format(
                    "    %d samples, climate depth param min=%.3f max=%.3f",
                    depthBiomeSamples, minDepth, maxDepth));
            lines.add("    Compare D against each biome's depth range in dimension/agartha.json; if D is outside the range yet the biome still wins, its other (wide) ranges are out-scoring the surface biomes.");
            lines.add("    Climate of first " + climateLogged + " such positions (T=temperature H=humidity C=continentalness E=erosion D=depth W=weirdness):");
            lines.addAll(climateLines);
        }
        for (String line : lines) {
            Agartha.LOGGER.info(line);
        }
        source.sendSuccess(() -> Component.literal(String.join("\n", lines)), false);
        return 1;
    }

    private static Climate.Sampler createClimateSampler(ServerLevel level) {
        try {
            return level.getChunkSource().randomState().sampler();
        } catch (RuntimeException e) {
            Agartha.LOGGER.warn("Failed to build climate sampler for /agartha debug surface", e);
            return null;
        }
    }

    private static final class ClimateStats {
        private final double[][] ranges = new double[CLIMATE_PARAMETER_NAMES.length][2];
        private int samples;

        private ClimateStats() {
            for (double[] range : ranges) {
                range[0] = Double.MAX_VALUE;
                range[1] = -Double.MAX_VALUE;
            }
        }

        private void add(Climate.TargetPoint climate) {
            double[] values = {
                Climate.unquantizeCoord(climate.temperature()),
                Climate.unquantizeCoord(climate.humidity()),
                Climate.unquantizeCoord(climate.continentalness()),
                Climate.unquantizeCoord(climate.erosion()),
                Climate.unquantizeCoord(climate.depth()),
                Climate.unquantizeCoord(climate.weirdness())
            };
            for (int index = 0; index < values.length; index++) {
                ranges[index][0] = Math.min(ranges[index][0], values[index]);
                ranges[index][1] = Math.max(ranges[index][1], values[index]);
            }
            samples++;
        }

        private String format() {
            StringBuilder result = new StringBuilder(String.format("samples=%d", samples));
            for (int index = 0; index < ranges.length; index++) {
                result.append(String.format(
                        " %s=[%.3f,%.3f]",
                        CLIMATE_PARAMETER_NAMES[index], ranges[index][0], ranges[index][1]));
            }
            return result.toString();
        }
    }

    private static WorldgenWarmup.ProgressListener progressListener(ServerPlayer player, int session, String message) {
        return (completed, total, chunks) -> {
            int percent = total == 0 ? 0 : (int) (completed * 100L / total);
            player.sendSystemMessage(Component.literal(message + percent + "%"), true);
            PacketDistributor.sendToPlayer(
                    player,
                    CrossingStartedPayload.progress(session, percent, total, chunks)
            );
        };
    }

    private static int teleportToSurface(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel level = getAgarthaLevel(source);
        if (level == null) {
            return 0;
        }

        ServerPlayer player = source.getPlayer();
        if (player != null) {
            CrossingAttachment data = player.getData(AgarthaAttachments.CROSSING);
            int session = data.beginSession();
            BlockPos spawn = new BlockPos(0, level.getMinBuildHeight(), 0);
            PacketDistributor.sendToPlayer(player, CrossingStartedPayload.prepare(
                    session, WARMUP_REGION_CHUNKS, spawn.getX() >> 4, spawn.getZ() >> 4));
            WorldgenWarmup.warmRegion(level, spawn, WARMUP_RADIUS, "spawn_region",
                    progressListener(player, session, "Preparing Agartha spawn region: "))
                .whenComplete((ignored, error) -> level.getServer().execute(() -> {
                    if (error != null) {
                        PacketDistributor.sendToPlayer(player, CrossingStartedPayload.cancel(session));
                        source.sendFailure(Component.literal("Failed to prepare the Agartha spawn chunk."));
                        return;
                    }
                    PacketDistributor.sendToPlayer(player, CrossingStartedPayload.arrive(
                            session, CrossingStartedPayload.PHASE_STANDARD, 0, false, false, false, false, ""));
                    int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
                    int y = AgarthaSpawnHeight.safeSpawnY(surfaceY, level.getMaxBuildHeight());
                    teleport(source, level, 0.5, y, 0.5);
                }));
        }
        source.sendSuccess(() -> Component.literal("Preparing Agartha spawn chunk; teleport will follow when it is ready."), false);
        return 1;
    }

    private static int teleport(CommandSourceStack source, double x, double y, double z) {
        ServerLevel level = getAgarthaLevel(source);
        if (level == null) {
            return 0;
        }
        return teleport(source, level, x, y, z);
    }

    private static int teleport(CommandSourceStack source, ServerLevel level, double x, double y, double z) {
        return teleport(
                source,
                level,
                x,
                y,
                z,
                Component.translatable("commands.agartha.teleport.success", x, y, z)
        );
    }

    private static int teleport(
            CommandSourceStack source,
            ServerLevel level,
            double x,
            double y,
            double z,
            Component successMessage
    ) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("No player is available for teleport."));
            return 0;
        }
        if (!player.teleportTo(level, x, y, z, Set.of(), player.getYRot(), player.getXRot())) {
            source.sendFailure(Component.translatable("commands.agartha.teleport.failed"));
            return 0;
        }

        source.sendSuccess(() -> successMessage, false);
        return 1;
    }

    /** The nearest leyline point or node (x, z) to the player in Agartha, or null outside it. */
    private static double[] nearestLeyline(CommandSourceStack source, ServerLevel level, boolean node) {
        ServerPlayer player = source.getPlayer();
        BlockPos origin = player != null && player.serverLevel() == level ? player.blockPosition() : BlockPos.ZERO;
        var lines = dev.agartha.world.Leylines.forSeed(level.getSeed());
        if (node) {
            var n = lines.nearestNode(origin.getX() + 0.5, origin.getZ() + 0.5);
            return n == null ? null : new double[] {Math.floor(n.x()) + 0.5, Math.floor(n.z()) + 0.5};
        }
        double[] p = lines.nearestPoint(origin.getX() + 0.5, origin.getZ() + 0.5);
        return p == null ? null : new double[] {Math.floor(p[0]) + 0.5, Math.floor(p[1]) + 0.5};
    }

    /** The leyline_far target: the point furthest from every line near the player. */
    private static int findLeylineGap(CommandSourceStack source, ServerLevel level, boolean teleport) {
        ServerPlayer player = source.getPlayer();
        BlockPos origin = player != null && player.serverLevel() == level ? player.blockPosition() : BlockPos.ZERO;
        double[] far = dev.agartha.world.Leylines.forSeed(level.getSeed())
                .farthestPoint(origin.getX() + 0.5, origin.getZ() + 0.5, dev.agartha.world.Leylines.CELL);
        int x = (int) Math.floor(far[0]), z = (int) Math.floor(far[1]);
        int lineDistance = (int) Math.round(far[2]);
        if (!teleport) {
            int distance = (int) Math.round(Math.hypot(x - origin.getX(), z - origin.getZ()));
            source.sendSuccess(() -> Component.translatable("commands.agartha.leyline.far.found",
                    x, z, lineDistance, distance), false);
            return 1;
        }
        var chunk = level.getChunk(x >> 4, z >> 4);
        int y = Math.min(chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1, level.getMaxBuildHeight() - 2);
        return teleport(source, level, x + 0.5, y, z + 0.5,
                Component.translatable("commands.agartha.leyline.far.teleport.success", x, y, z, lineDistance));
    }

    private static int findLeyline(CommandSourceStack source, String target, boolean teleport) {
        ServerLevel level = getAgarthaLevel(source);
        if (level == null) return 0;
        if (target.equals("leyline_far")) return findLeylineGap(source, level, teleport);
        boolean node = target.equals("leyline_node");
        double[] xz = nearestLeyline(source, level, node);
        if (xz == null) {
            source.sendFailure(Component.translatable("commands.agartha.leyline.not_found"));
            return 0;
        }
        int x = (int) Math.floor(xz[0]), z = (int) Math.floor(xz[1]);
        String kind = node ? "commands.agartha.leyline.kind.node" : "commands.agartha.leyline.kind.line";
        if (!teleport) {
            ServerPlayer player = source.getPlayer();
            BlockPos origin = player != null && player.serverLevel() == level ? player.blockPosition() : BlockPos.ZERO;
            int distance = (int) Math.round(Math.hypot(x - origin.getX(), z - origin.getZ()));
            source.sendSuccess(() -> Component.translatable("commands.agartha.leyline.found",
                    Component.translatable(kind), x, z, distance), false);
            return 1;
        }
        // A node's well holds a crystal spire: land in the clearing beside the stone ring instead.
        int landX = node ? x + 10 : x;
        // Load (and generate) the target chunk first: the level's height lookup reports the
        // bottom of the world for chunks that are not loaded yet.
        var chunk = level.getChunk(landX >> 4, z >> 4);
        int surface = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, landX & 15, z & 15);
        // The chunk reports its top block: land on top of it.
        int y = Math.min(surface + 1, level.getMaxBuildHeight() - 2);
        return teleport(source, level, landX + 0.5, y, z + 0.5,
                Component.translatable("commands.agartha.leyline.teleport.success", Component.translatable(kind), landX, y, z));
    }

    private static int findBiome(CommandSourceStack source, String biomeName) {
        if (LEYLINE_TARGETS.contains(biomeName)) return findLeyline(source, biomeName, false);
        if (isMawTarget(biomeName)) {
            MawType requestedType = MawType.fromCommandName(biomeName);
            PolarMawLocation maw = findNearestPolarMaw(source, requestedType);
            if (maw == null) {
                source.sendFailure(requestedType == null
                        ? Component.translatable(
                                "commands.agartha.maw.not_found",
                                MAW_SEARCH_RADIUS_CHUNKS * 16
                        )
                        : Component.translatable(
                                "commands.agartha.maw.not_found_typed",
                                mawTypeName(requestedType),
                                MAW_SEARCH_RADIUS_CHUNKS * 16
                        ));
                return 0;
            }
            source.sendSuccess(() -> requestedType == null
                    ? Component.translatable(
                            "commands.agartha.maw.found",
                            maw.position().getX(),
                            maw.position().getY(),
                            maw.position().getZ(),
                            polarMawDimensionName(maw.level())
                    )
                    : Component.translatable(
                            "commands.agartha.maw.found_typed",
                            mawTypeName(requestedType),
                            maw.position().getX(),
                            maw.position().getY(),
                            maw.position().getZ(),
                            polarMawDimensionName(maw.level())
                    ), false);
            return 1;
        }
        ServerLevel level = getAgarthaLevel(source);
        if (level == null) {
            return 0;
        }

        if (!isAgarthaBiome(level, biomeName)) {
            source.sendFailure(Component.translatable("commands.agartha.biome.unknown", biomeName));
            return 0;
        }

        ResourceKey<Biome> biomeKey = ResourceKey.create(
                Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, biomeName)
        );
        Pair<BlockPos, Holder<Biome>> found = findBiomePosition(level, biomeKey, source.getPlayer());
        if (found == null) {
            source.sendFailure(Component.translatable(
                    "commands.agartha.biome.not_found",
                    Component.translatable("biome.agartha." + biomeName)
            ));
            return 0;
        }

        BlockPos pos = found.getFirst();
        source.sendSuccess(() -> Component.translatable(
                "commands.agartha.biome.found",
                Component.translatable("biome.agartha." + biomeName),
                pos.getX(),
                pos.getY(),
                pos.getZ()
        ), false);
        return 1;
    }

    private static int teleportToBiome(CommandSourceStack source, String biomeName)
            throws CommandSyntaxException {
        if (LEYLINE_TARGETS.contains(biomeName)) return findLeyline(source, biomeName, true);
        if (isMawTarget(biomeName)) {
            MawType requestedType = MawType.fromCommandName(biomeName);
            PolarMawLocation maw = findNearestPolarMaw(source, requestedType);
            if (maw == null) {
                source.sendFailure(requestedType == null
                        ? Component.translatable(
                                "commands.agartha.maw.not_found",
                                MAW_SEARCH_RADIUS_CHUNKS * 16
                        )
                        : Component.translatable(
                                "commands.agartha.maw.not_found_typed",
                                mawTypeName(requestedType),
                                MAW_SEARCH_RADIUS_CHUNKS * 16
                        ));
                return 0;
            }
            ServerLevel level = maw.level();
            BlockPos position = maw.position();
            int surfaceY = level.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    position.getX(),
                    position.getZ()
            );
            int landingY = Math.min(surfaceY + 2, level.getMaxBuildHeight() - 2);
            return teleport(
                    source,
                    level,
                    position.getX() + 0.5,
                    landingY,
                    position.getZ() + 0.5,
                    requestedType == null
                            ? Component.translatable(
                                    "commands.agartha.maw.teleport.success",
                                    position.getX(),
                                    landingY,
                                    position.getZ(),
                                    polarMawDimensionName(level)
                            )
                            : Component.translatable(
                                    "commands.agartha.maw.teleport.success_typed",
                                    mawTypeName(requestedType),
                                    position.getX(),
                                    landingY,
                                    position.getZ(),
                                    polarMawDimensionName(level)
                            )
            );
        }
        ServerLevel level = getAgarthaLevel(source);
        if (level == null) {
            return 0;
        }

        if (!isAgarthaBiome(level, biomeName)) {
            source.sendFailure(Component.translatable("commands.agartha.biome.unknown", biomeName));
            return 0;
        }

        ResourceKey<Biome> biomeKey = ResourceKey.create(
                Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, biomeName)
        );
        Pair<BlockPos, Holder<Biome>> found = findBiomePosition(level, biomeKey, source.getPlayer());
        if (found == null) {
            source.sendFailure(Component.translatable(
                    "commands.agartha.biome.not_found",
                    Component.translatable("biome.agartha." + biomeName)
            ));
            return 0;
        }

        BlockPos target = found.getFirst();
        ServerPlayer player = source.getPlayer();
        int session = 0;
        if (player != null) {
            CrossingAttachment data = player.getData(AgarthaAttachments.CROSSING);
            session = data.beginSession();
            PacketDistributor.sendToPlayer(player, CrossingStartedPayload.prepare(
                    session, WARMUP_REGION_CHUNKS, target.getX() >> 4, target.getZ() >> 4));
        }
        final int finalSession = session;
        WorldgenWarmup.warmRegion(level, target, WARMUP_RADIUS, "biome_region",
                player != null ? progressListener(player, finalSession, "Preparing Agartha biome region: ") : null)
            .whenComplete((ignored, error) -> level.getServer().execute(() -> {
                if (error != null) {
                    if (player != null) PacketDistributor.sendToPlayer(player, CrossingStartedPayload.cancel(finalSession));
                    source.sendFailure(Component.literal("Failed to prepare the requested Agartha chunk."));
                    return;
                }
                teleportToBiomeWhenReady(source, level, biomeKey, biomeName, target, finalSession);
            }));
        source.sendSuccess(() -> Component.literal("Preparing Agartha biome chunk; teleport will follow when it is ready."), false);
        return 1;
    }

    private static int teleportToBiomeWhenReady(
            CommandSourceStack source,
            ServerLevel level,
            ResourceKey<Biome> biomeKey,
            String biomeName,
            BlockPos target,
            int session
    ) {
        BlockPos landing = findSafeBiomeLanding(level, biomeKey, target);
        if (landing == null) {
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.getX(), target.getZ());
            landing = new BlockPos(
                    target.getX(),
                    AgarthaSpawnHeight.safeSpawnY(surfaceY, level.getMaxBuildHeight()),
                    target.getZ()
            );
        }

        ServerPlayer player = source.getPlayer();
        if (player != null) PacketDistributor.sendToPlayer(player, CrossingStartedPayload.arrive(
                session, CrossingStartedPayload.PHASE_STANDARD, 0, false, false, false, false, ""));
        return teleport(
                source,
                level,
                landing.getX() + 0.5,
                landing.getY(),
                landing.getZ() + 0.5,
                Component.translatable(
                        "commands.agartha.biome.teleport.success",
                        Component.translatable("biome.agartha." + biomeName),
                        landing.getX(),
                        landing.getY(),
                        landing.getZ()
                )
        );
    }

    private static Pair<BlockPos, Holder<Biome>> findBiomePosition(
            ServerLevel level,
            ResourceKey<Biome> biomeKey,
            ServerPlayer player
    ) {
        BlockPos origin = player != null && player.serverLevel() == level
                ? player.blockPosition()
                : new BlockPos(0, level.getMinBuildHeight() + level.getHeight() / 2, 0);
        return level.findClosestBiome3d(
                holder -> holder.is(biomeKey),
                origin,
                BIOME_SEARCH_RADIUS,
                BIOME_SAMPLE_RESOLUTION_HORIZONTAL,
                BIOME_SAMPLE_RESOLUTION_VERTICAL
        );
    }

    private static BlockPos findSafeBiomeLanding(
            ServerLevel level,
            ResourceKey<Biome> biomeKey,
            BlockPos center
    ) {
        for (int distance = 0; distance <= 96; distance++) {
            BlockPos above = center.offset(0, distance, 0);
            if (isSafeBiomeLanding(level, biomeKey, above)) {
                return above;
            }
            if (distance > 0) {
                BlockPos below = center.offset(0, -distance, 0);
                if (isSafeBiomeLanding(level, biomeKey, below)) {
                    return below;
                }
            }
        }
        return null;
    }

    private static boolean isSafeBiomeLanding(ServerLevel level, ResourceKey<Biome> biomeKey, BlockPos pos) {
        if (pos.getY() <= level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight() - 1
                || !level.getBiome(pos).is(biomeKey)
                || !level.isEmptyBlock(pos)
                || !level.isEmptyBlock(pos.above())) {
            return false;
        }
        BlockPos floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    private static ServerLevel getAgarthaLevel(CommandSourceStack source) {
        ServerLevel level = source.getServer().getLevel(AGARTHA_LEVEL);
        if (level == null) {
            source.sendFailure(Component.translatable("commands.agartha.dimension.unavailable"));
        }
        return level;
    }

    private static String polarMawDimensionName(ServerLevel level) {
        return level.dimension().equals(AGARTHA_LEVEL) ? "Agartha" : "Overworld";
    }

    private record PolarMawLocation(ServerLevel level, BlockPos position, MawType type) {
    }
}
