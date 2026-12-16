package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.MawSkyViewBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class PolarMawFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
            Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
    );
    public static final ResourceKey<Biome> FROSTSPIRE = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "frostspire_ranges")
    );
    public static final TagKey<Biome> OVERWORLD_MAW_BIOMES = TagKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "overworld_polar_maws")
    );
    public static final int SMALL_OPENING_RADIUS = 2;
    public static final int LARGE_OPENING_RADIUS = 9;
    private static final int TWISTED_TUNNEL_RADIUS = 3;
    private static final int TWISTED_TUNNEL_CARVE_RADIUS = 3;
    private static final int TWISTED_TUNNEL_HEIGHT = 5;
    private static final int LEGACY_TWISTED_STAIR_RADIUS = 3;
    private static final int MAW_SURFACE_SAMPLE_RADIUS = 6;
    private static final int MAW_SURFACE_SAMPLE_STEP = 3;
    private static final int MAX_MAW_SURFACE_OUTLIER = 6;
    private static final int GAPE_MIN_LENGTH = 16;
    private static final int GAPE_MAX_LENGTH = 23;
    /** No wall block of a lit Maw lies this many blocks (Manhattan) or more from a lamp. */
    private static final int LAMP_SPACING = 8;
    /** Farthest a Maw's air reaches from its centre: a Gape, shifted along its zigzag. */
    private static final int LAMP_REACH = 18;
    private static final int[] MAW_MARKER_RADII = {
            3, LEGACY_TWISTED_STAIR_RADIUS + 2, 6, 9, LARGE_OPENING_RADIUS + 1, 11, 12, 13
    };
    public static final int FLIP_LEVEL_BLOCK_OFFSET = 24;
    public static final int RETURN_PLATFORM_BLOCK_OFFSET = FLIP_LEVEL_BLOCK_OFFSET + 20;
    public static final int RETURN_PLATFORM_TOP_OFFSET = RETURN_PLATFORM_BLOCK_OFFSET + 1;
    public static final int MAW_FOG_HEIGHT_OFFSET = RETURN_PLATFORM_TOP_OFFSET + 3;
    private static final Map<ServerLevel, Set<Long>> REFRESHED_MAWS = new WeakHashMap<>();

    public enum MawType {
        CURRENT("polar_maw_current", 0),
        TWISTED("polar_maw_twisted", 1),
        LARGE("polar_maw_large", 2),
        INVERSE_LARGE("polar_maw_inverse_large", 3),
        GAPE("polar_maw_gape", 5);

        private final String commandName;
        private final int markerId;

        MawType(String commandName, int markerId) {
            this.commandName = commandName;
            this.markerId = markerId;
        }

        public String commandName() {
            return commandName;
        }

        private int markerId() {
            return markerId;
        }

        private static MawType fromMarkerId(int markerId) {
            for (MawType type : values()) {
                if (type.markerId == markerId) {
                    return type;
                }
            }
            return null;
        }

        public static MawType fromCommandName(String commandName) {
            for (MawType type : values()) {
                if (type.commandName.equals(commandName)) {
                    return type;
                }
            }
            return null;
        }
    }

    public PolarMawFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        boolean mirrored = level.getLevel().dimension().equals(AGARTHA_LEVEL);
        if (!mirrored && !level.getLevel().dimension().equals(Level.OVERWORLD)) {
            return false;
        }

        MawType shape = MawType.values()[context.random().nextInt(MawType.values().length)];
        int x = (origin.getX() & ~15) + 8;
        int z = (origin.getZ() & ~15) + 8;

        int surfaceY = groundSurfaceY(level, x, z);
        BlockPos surface = new BlockPos(x, surfaceY - 1, z);
        var biome = level.getBiome(surface);
        if (surfaceY < 48 || surfaceY > level.getMaxBuildHeight() - 8
                || !(mirrored ? biome.is(FROSTSPIRE) : biome.is(OVERWORLD_MAW_BIOMES))
                || isHighSurfaceOutlier(level, x, z, surfaceY)
                || !level.getFluidState(surface).isEmpty()) {
            return false;
        }

        if (!mirrored) {
            BlockPos spawn = ((net.minecraft.world.level.storage.PrimaryLevelData) level.getServer().getWorldData()).getSpawnPos();
            if (spawn.distToCenterSqr(x + 0.5, spawn.getY(), z + 0.5) < 512.0 * 512.0
                    || overlapsVillage(level, x, surfaceY, z)) {
                return false;
            }
        }

        // A Gape whose rim is not enclosed becomes a plain shaft instead of no Maw, so the
        // Polar Compass's prediction (PolarMawLocator) does not point at an empty chunk.
        if (shape == MawType.GAPE && !hasGapeTopCollision(level, x, z, surfaceY)) {
            shape = MawType.values()[0];
        }

        buildMaw(level, x, z, surfaceY, shape, mirrored);
        return true;
    }

    /** Whether a Maw at chunk centre (x, z) would pass {@link #place}'s site checks, judged from
     *  the noise terrain alone (no chunk generation). Village overlap is not predicted;
     *  {@link #hasGeneratedMaw} confirms candidates once their chunks exist. */
    public static boolean predictSite(ServerLevel level, int x, int z) {
        boolean mirrored = level.dimension().equals(AGARTHA_LEVEL);
        if (!mirrored && !level.dimension().equals(Level.OVERWORLD)) return false;
        if (!mirrored) {
            BlockPos spawn = ((net.minecraft.world.level.storage.PrimaryLevelData) level.getServer().getWorldData()).getSpawnPos();
            if (spawn.distToCenterSqr(x + 0.5, spawn.getY(), z + 0.5) < 512.0 * 512.0) return false;
        }
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        int surfaceY = generator.getFirstFreeHeight(x, z, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level, randomState);
        if (surfaceY < 48 || surfaceY > level.getMaxBuildHeight() - 8) return false;
        BlockPos surface = new BlockPos(x, surfaceY - 1, z);
        var biome = level.getBiomeManager().withDifferentSource(level::getUncachedNoiseBiome).getBiome(surface);
        if (!(mirrored ? biome.is(FROSTSPIRE) : biome.is(OVERWORLD_MAW_BIOMES))) return false;
        // Surface water fails place()'s fluid check unless freeze_top_layer, which runs earlier
        // in the same step, has turned it to ice.
        if (generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState) != surfaceY
                && !biome.value().coldEnoughToSnow(surface)) {
            return false;
        }
        int sampleCount = MAW_SURFACE_SAMPLE_RADIUS * 2 / MAW_SURFACE_SAMPLE_STEP + 1;
        int[] heights = new int[sampleCount * sampleCount];
        int index = 0;
        for (int dx = -MAW_SURFACE_SAMPLE_RADIUS; dx <= MAW_SURFACE_SAMPLE_RADIUS; dx += MAW_SURFACE_SAMPLE_STEP)
            for (int dz = -MAW_SURFACE_SAMPLE_RADIUS; dz <= MAW_SURFACE_SAMPLE_RADIUS; dz += MAW_SURFACE_SAMPLE_STEP)
                heights[index++] = generator.getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level, randomState);
        Arrays.sort(heights);
        return surfaceY <= heights[heights.length / 2] + MAX_MAW_SURFACE_OUTLIER;
    }

    /** Whether a generated Maw stands at chunk centre (x, z). Callers must make sure the chunks
     *  within {@link #MAW_CHECK_REACH} blocks are loaded, or this would generate them. */
    public static boolean hasGeneratedMaw(ServerLevel level, int x, int z) {
        return findMawMarker(level, x, z) != null;
    }

    /** Farthest block offset from a Maw's centre that {@link #hasGeneratedMaw} reads. */
    public static final int MAW_CHECK_REACH = 13;

    private static int groundSurfaceY(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static boolean isHighSurfaceOutlier(WorldGenLevel level, int x, int z, int surfaceY) {
        int sampleCount = MAW_SURFACE_SAMPLE_RADIUS * 2 / MAW_SURFACE_SAMPLE_STEP + 1;
        int[] heights = new int[sampleCount * sampleCount];
        int index = 0;
        for (int dx = -MAW_SURFACE_SAMPLE_RADIUS; dx <= MAW_SURFACE_SAMPLE_RADIUS;
                dx += MAW_SURFACE_SAMPLE_STEP) {
            for (int dz = -MAW_SURFACE_SAMPLE_RADIUS; dz <= MAW_SURFACE_SAMPLE_RADIUS;
                    dz += MAW_SURFACE_SAMPLE_STEP) {
                heights[index++] = groundSurfaceY(level, x + dx, z + dz);
            }
        }
        Arrays.sort(heights);
        int medianSurfaceY = heights[heights.length / 2];
        return surfaceY > medianSurfaceY + MAX_MAW_SURFACE_OUTLIER;
    }

    private static boolean hasGapeTopCollision(WorldGenLevel level, int x, int z, int surfaceY) {
        int length = gapeLength(x, z);
        boolean alongX = gapeRunsAlongX(x, z);
        int axisX = alongX ? 1 : 0;
        int axisZ = alongX ? 0 : 1;
        int normalX = -axisZ;
        int normalZ = axisX;
        int firstOffset = -(length / 2);
        int lastOffset = length - 1 - length / 2;

        for (int offset = firstOffset; offset <= lastOffset; offset++) {
            int lineX = x + axisX * offset;
            int lineZ = z + axisZ * offset;
            for (int across = -2; across <= 2; across += 4) {
                if (!hasSolidGapeRimBlock(
                        level,
                        lineX + normalX * across,
                        lineZ + normalZ * across,
                        surfaceY - 1
                )) {
                    return false;
                }
            }
        }

        for (int offset : new int[]{firstOffset - 1, lastOffset + 1}) {
            for (int across = -1; across <= 1; across++) {
                if (!hasSolidGapeRimBlock(
                        level,
                        x + axisX * offset + normalX * across,
                        z + axisZ * offset + normalZ * across,
                        surfaceY - 1
                )) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean hasSolidGapeRimBlock(WorldGenLevel level, int x, int z, int y) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = level.getBlockState(pos);
        if (!level.getFluidState(pos).isEmpty()) {
            return false;
        }
        if (state.isFaceSturdy(level, pos, Direction.UP)) {
            return true;
        }
        BlockPos support = pos.below();
        return state.is(Blocks.SNOW)
                && level.getFluidState(support).isEmpty()
                && level.getBlockState(support).isFaceSturdy(level, support, Direction.UP);
    }

    private static BlockState mawWallState(BlockPos pos, int minY, int surfaceY, double temperature) {
        BlockState ice = Blocks.PACKED_ICE.defaultBlockState();
        if (temperature > 0.15F) {
            return ice;
        }

        double halfDepth = Math.max(1.0, (surfaceY - minY) / 2.0);
        double depth = Math.clamp((surfaceY - (double) pos.getY()) / halfDepth, 0.0, 1.0);
        double snowChance = 1.0 - depth;
        return Math.floorMod(pos.hashCode(), 100) < snowChance * 100.0
                ? Blocks.SNOW_BLOCK.defaultBlockState()
                : ice;
    }

    // The maw is centered in the generating chunk, so a biome lookup at the center column is
    // safe during the FEATURES step. The per-wall-block getBiome is not (walls reach adjacent
    // chunks), so the wall material derives from this single center-chunk temperature.
    private static double mawWallTemperature(WorldGenLevel level, int x, int z, int surfaceY) {
        return level.getBiome(new BlockPos(x, surfaceY - 1, z)).value().getBaseTemperature();
    }

    public static BlockPos buildLinkedAgarthaMaw(ServerLevel level, int x, int z) {
        x = (x & ~15) + 8;
        z = (z & ~15) + 8;
        int surfaceY = groundSurfaceY(level, x, z);
        buildMaw(level, x, z, surfaceY, MawType.LARGE, true);
        return new BlockPos(x, returnPlatformY(level) + 1, z);
    }

    public static Optional<BlockPos> ensureReturnPlatform(ServerLevel level, int x, int z) {
        x = (x & ~15) + 8;
        z = (z & ~15) + 8;
        if (findMawMarker(level, x, z) == null) {
            buildMaw(
                    level,
                    x,
                    z,
                    groundSurfaceY(level, x, z),
                    MawType.LARGE,
                    level.dimension().equals(AGARTHA_LEVEL)
            );
        } else {
            refreshMawGeometry(level, x, z);
            placeReturnPlatform(level, x, z);
        }
        return Optional.of(new BlockPos(x, returnPlatformY(level) + 1, z));
    }

    private static void refreshMawGeometry(ServerLevel level, int x, int z) {
        long key = BlockPos.asLong(x, level.getMinBuildHeight(), z);
        synchronized (REFRESHED_MAWS) {
            Set<Long> refreshed = REFRESHED_MAWS.computeIfAbsent(level, ignored -> new HashSet<>());
            if (!refreshed.add(key)) {
                return;
            }
        }

        MawMarker marker = findMawMarker(level, x, z);
        if (marker == null) {
            return;
        }

        int minY = level.getMinBuildHeight();
        int surfaceY = marker.surfaceY();
        boolean mirrored = level.dimension().equals(AGARTHA_LEVEL);
        int radius = Math.max(openingRadius(marker.type(), minY, minY, surfaceY, mirrored),
                openingRadius(marker.type(), minY, minY, surfaceY, !mirrored));
        BlockPos seamCentre = new BlockPos(x, minY, z);
        BlockState centre = level.getBlockState(seamCentre);
        int viewRadius = mawViewCentreRadius(centre);
        boolean crustglassRim = Direction.Plane.HORIZONTAL.stream().anyMatch(direction ->
                level.getBlockState(seamCentre.relative(direction, radius + 1)).is(AgarthaBlocks.CRUSTGLASS));
        if ((centre.isAir() || viewRadius != 0) && (viewRadius != radius || crustglassRim)) {
            placeMawView(level, x, z, minY, radius, mirrored);
        }
        double temperature = mawWallTemperature(level, x, z, surfaceY);
        if (marker.type() == MawType.TWISTED || marker.type() == MawType.GAPE) openPlatformRing(level, x, z);
        if (marker.type() == MawType.TWISTED
                && marker.markerRadius() == LEGACY_TWISTED_STAIR_RADIUS + 2) {
            buildTwistedCave(level, x, z, minY, surfaceY, mirrored, true, temperature);
        }
        // Agartha Maws built before lamps existed get them on the first crossing after loading.
        if (mirrored) lightMawWalls(level, x, z, surfaceY);
    }

    /** Twisted and Gape Maws used to leave rock around the return platform, sealing their passage
     *  off from the seam. A ring that already has a gap is left as the player has it. */
    private static void openPlatformRing(ServerLevel level, int x, int z) {
        int y = returnPlatformY(level);
        List<BlockPos> ring = new ArrayList<>();
        for (int dx = -SMALL_OPENING_RADIUS; dx <= SMALL_OPENING_RADIUS; dx++) {
            for (int dz = -SMALL_OPENING_RADIUS; dz <= SMALL_OPENING_RADIUS; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == SMALL_OPENING_RADIUS) ring.add(new BlockPos(x + dx, y, z + dz));
            }
        }
        if (ring.stream().anyMatch(level::isEmptyBlock)) return;
        for (BlockPos pos : ring) {
            if (!level.getBlockState(pos).hasBlockEntity()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Radius encoded by a Maw view tile, or zero for any other block. */
    public static int mawViewRadius(BlockState state) {
        if (!(state.getBlock() instanceof MawSkyViewBlock)) return 0;
        return state.is(AgarthaBlocks.MAW_SKY_AGARTHA_WIDE) || state.is(AgarthaBlocks.MAW_SKY_OVERWORLD_WIDE)
                ? LARGE_OPENING_RADIUS : SMALL_OPENING_RADIUS;
    }

    public static int mawViewCentreRadius(BlockState state) {
        int radius = mawViewRadius(state);
        return radius != 0 && state.getValue(MawSkyViewBlock.TILE_X) == radius
                && state.getValue(MawSkyViewBlock.TILE_Z) == radius ? radius : 0;
    }

    private static MawMarker findMawMarker(ServerLevel level, int x, int z) {
        for (int markerRadius : MAW_MARKER_RADII) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int markerX = x + direction.getStepX() * markerRadius;
                int markerZ = z + direction.getStepZ() * markerRadius;
                int pillarTop = markerPillarTop(level, markerX, markerZ);
                if (pillarTop != Integer.MIN_VALUE) {
                    BlockState state = level.getBlockState(new BlockPos(markerX, pillarTop, markerZ));
                    MawType type = MawType.fromMarkerId(state.getValue(AgarthaBlocks.MAW_TYPE));
                    if (type != null) {
                        return new MawMarker(type, pillarTop - 4, markerRadius);
                    }
                }
            }
        }
        return null;
    }

    /** How far below the column's surface a marker pillar's top may be buried (uphill ground
     *  above a pillar). Pillars stand at surfaceY - 1 .. surfaceY + 4 or lower, never near
     *  the world bottom. */
    private static final int MARKER_SCAN_DEPTH = 40;

    /** Y of the top Maw standing stone in the column, scanning down from the surface, or
     *  Integer.MIN_VALUE. */
    private static int markerPillarTop(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int bottom = Math.max(level.getMinBuildHeight() + RETURN_PLATFORM_BLOCK_OFFSET + 4, top - MARKER_SCAN_DEPTH);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, 0, z);
        for (int y = top; y >= bottom; y--) {
            if (level.getBlockState(pos.setY(y)).is(AgarthaBlocks.MAW_STANDING_STONE)) return y;
        }
        return Integer.MIN_VALUE;
    }

    public static boolean extendLegacyOverworldMaw(ServerLevel level, int x, int z) {
        if (!level.dimension().equals(Level.OVERWORLD) || level.getMinBuildHeight() >= 0) {
            return false;
        }
        x = (x & ~15) + 8;
        z = (z & ~15) + 8;
        int legacyRimRadius = completeRimRadius(level, x, 0, z, new int[]{3, 6});
        if (legacyRimRadius == 0) {
            return false;
        }

        MawType type = findMawType(level, x, z, legacyRimRadius);
        for (int dx = -legacyRimRadius; dx <= legacyRimRadius; dx++) {
            for (int dz = -legacyRimRadius; dz <= legacyRimRadius; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == legacyRimRadius) {
                    BlockPos legacyRim = new BlockPos(x + dx, 0, z + dz);
                    if (level.getBlockState(legacyRim).is(AgarthaBlocks.CRUSTGLASS)) {
                        level.setBlock(legacyRim, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        int surfaceY = groundSurfaceY(level, x, z);
        buildMaw(level, x, z, surfaceY, type, false);
        return true;
    }

    public static MawType findMawType(ServerLevel level, int x, int z, int rimRadius) {
        int surfaceY = level.getMinBuildHeight();
        for (int markerRadius : MAW_MARKER_RADII) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int markerX = x + direction.getStepX() * markerRadius;
                int markerZ = z + direction.getStepZ() * markerRadius;
                int pillarTop = markerPillarTop(level, markerX, markerZ);
                if (pillarTop != Integer.MIN_VALUE) {
                    BlockState state = level.getBlockState(new BlockPos(markerX, pillarTop, markerZ));
                    MawType type = MawType.fromMarkerId(state.getValue(AgarthaBlocks.MAW_TYPE));
                    if (type != null) {
                        return type;
                    }
                    surfaceY = Math.max(surfaceY, pillarTop - 4);
                }
            }
        }

        boolean twisted = false;
        for (int y = level.getMinBuildHeight() + 4; y < surfaceY && !twisted; y += 6) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos fin = new BlockPos(
                        x + direction.getStepX() * SMALL_OPENING_RADIUS,
                        y,
                        z + direction.getStepZ() * SMALL_OPENING_RADIUS
                );
                if (level.getBlockState(fin).is(Blocks.PACKED_ICE)) {
                    twisted = true;
                    break;
                }
            }
        }
        if (twisted) {
            return MawType.TWISTED;
        }

        boolean topOpeningIsWide = level.isEmptyBlock(new BlockPos(x + 3, surfaceY, z));
        if (rimRadius == 6 || topOpeningIsWide) {
            boolean overworld = level.dimension().equals(Level.OVERWORLD);
            return overworld
                    ? (rimRadius == 6 ? MawType.INVERSE_LARGE : MawType.LARGE)
                    : (rimRadius == 6 ? MawType.LARGE : MawType.INVERSE_LARGE);
        }
        return MawType.CURRENT;
    }

    public static boolean hasLegacyMawRim(ServerLevel level, int x, int z) {
        return completeRimRadius(level, x, level.getMinBuildHeight(), z, new int[]{3, 6, LARGE_OPENING_RADIUS + 1}) != 0;
    }

    private static int completeRimRadius(ServerLevel level, int x, int y, int z, int[] candidates) {
        for (int radius : candidates) {
            boolean complete = true;
            for (int dx = -radius; dx <= radius && complete; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(x + dx, y, z + dz);
                    if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(AgarthaBlocks.CRUSTGLASS)) {
                        complete = false;
                        break;
                    }
                }
            }
            if (complete) {
                return radius;
            }
        }
        return 0;
    }

    private static void buildMaw(
            WorldGenLevel level,
            int x,
            int z,
            int surfaceY,
            MawType shape,
            boolean mirrored
    ) {
        int minY = level.getMinBuildHeight();
        // Read the terrain before any block changes: walls follow it instead of the centre.
        Ground ground = Ground.sample(level, x, z, surfaceY);
        double temperature = mawWallTemperature(level, x, z, surfaceY);
        int bottomRadius = openingRadius(shape, minY, minY, surfaceY, mirrored);
        int reflectedBottomRadius = openingRadius(shape, minY, minY, surfaceY, !mirrored);
        int rimRadius = Math.max(bottomRadius, reflectedBottomRadius) + 1;
        if (shape == MawType.GAPE) {
            buildGapeRift(level, x, z, minY, surfaceY, mirrored, temperature, ground);
        } else if (shape == MawType.TWISTED) {
            buildTwistedCave(level, x, z, minY, surfaceY, mirrored, false, temperature);
        } else {
            for (int y = minY; y <= surfaceY + 1; y++) {
                int openingRadius = openingRadius(shape, y, minY, surfaceY, mirrored);
                if (y == minY) {
                    openingRadius = Math.max(
                            openingRadius,
                            openingRadius(shape, y, minY, surfaceY, !mirrored)
                    );
                }
                int wallRadius = openingRadius + 1;
                for (int dx = -wallRadius; dx <= wallRadius; dx++) {
                    for (int dz = -wallRadius; dz <= wallRadius; dz++) {
                        int distance = Math.max(Math.abs(dx), Math.abs(dz));
                        BlockPos pos = new BlockPos(x + dx, y, z + dz);
                        if (distance <= openingRadius) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        } else if (distance == wallRadius && y > minY && y <= ground.wallTop(pos.getX(), pos.getZ())) {
                            level.setBlock(pos, mawWallState(pos, minY, surfaceY, temperature), 2);
                        }
                    }
                }
            }
        }

        int markerRadius = openingRadius(shape, surfaceY, minY, surfaceY, mirrored) + 1;
        if (shape == MawType.GAPE) {
            markerRadius = gapeLength(x, z) / 2 + 2;
        }
        BlockState markerState = AgarthaBlocks.MAW_STANDING_STONE.get()
                .defaultBlockState()
                .setValue(AgarthaBlocks.MAW_TYPE, shape.markerId());
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (shape == MawType.GAPE && (gapeRunsAlongX(x, z)
                            != (direction == Direction.EAST || direction == Direction.WEST))) {
                continue;
            }
            int pillarX = x + direction.getStepX() * markerRadius;
            int pillarZ = z + direction.getStepZ() * markerRadius;
            // The pillar top stays at surfaceY + 4 (findMawMarker reads the Maw's height from
            // it); on lower ground it gets a foundation instead of floating.
            int pillarBottom = Math.min(surfaceY - 1, ground.at(pillarX, pillarZ) - 1);
            for (int y = pillarBottom; y <= surfaceY + 4; y++) {
                level.setBlock(new BlockPos(pillarX, y, pillarZ), markerState, 2);
            }
        }

        placeMawView(level, x, z, minY, rimRadius - 1, mirrored);
        clearMawSkyOpening(level, x, z, surfaceY, shape, mirrored, ground, temperature);
        placeReturnPlatform(level, x, z);
        if (mirrored) lightMawWalls(level, x, z, surfaceY);
    }

    /** Sets sea lanterns into an Agartha Maw's walls. The shafts are deep, the hub Maw narrows
     *  towards the top, Twisted and Gape passages never see the sky, and Agartha's nights dim
     *  sky light to almost nothing. Lamps follow the air reached from the seam and the platform, so one pass fits
     *  every shape. A Maw that already holds a lamp is left alone. */
    private static void lightMawWalls(WorldGenLevel level, int x, int z, int surfaceY) {
        int minY = level.getMinBuildHeight();
        int shaftTopY = returnPlatformY(level) + 3;
        BlockPos start = new BlockPos(x, minY + 1, z);
        Set<BlockPos> air = new HashSet<>();
        Set<BlockPos> walls = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        // Twisted and Gape Maws are closed around the platform, so start above it as well.
        for (BlockPos seed : new BlockPos[] {start, new BlockPos(x, returnPlatformY(level) + 1, z)}) {
            if (air.add(seed)) queue.add(seed);
        }
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                int reach = Math.max(Math.abs(next.getX() - x), Math.abs(next.getZ() - z));
                if (next.getY() <= minY || next.getY() > surfaceY - 2 || reach > LAMP_REACH) continue;
                BlockState state = level.getBlockState(next);
                if (state.isAir()) {
                    if (air.add(next)) queue.add(next);
                } else if (state.is(Blocks.SEA_LANTERN)) {
                    return;
                } else if (state.is(Blocks.PACKED_ICE) || state.is(Blocks.SNOW_BLOCK)
                        // Twisted and Gape shafts below the platform are cut into bare rock.
                        || next.getY() <= shaftTopY && reach <= SMALL_OPENING_RADIUS + 1 && state.isSolidRender(level, next)) {
                    walls.add(next);
                }
            }
        }

        List<BlockPos> lamps = new ArrayList<>();
        for (BlockPos wall : walls) {
            if (lamps.stream().allMatch(lamp -> lamp.distManhattan(wall) >= LAMP_SPACING)) {
                lamps.add(wall);
                level.setBlock(wall, Blocks.SEA_LANTERN.defaultBlockState(), 2);
            }
        }
    }

    /** Give the whole opening a view surface, with a solid base underneath the shaft walls. */
    private static void placeMawView(WorldGenLevel level, int x, int z, int minY, int radius, boolean mirrored) {
        int rim = radius + 1;
        for (int offset = -rim; offset <= rim; offset++) {
            level.setBlock(new BlockPos(x + offset, minY, z - rim), Blocks.PACKED_ICE.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x + offset, minY, z + rim), Blocks.PACKED_ICE.defaultBlockState(), 2);
            if (Math.abs(offset) < rim) {
                level.setBlock(new BlockPos(x - rim, minY, z + offset), Blocks.PACKED_ICE.defaultBlockState(), 2);
                level.setBlock(new BlockPos(x + rim, minY, z + offset), Blocks.PACKED_ICE.defaultBlockState(), 2);
            }
        }
        boolean wideSkyView = radius > SMALL_OPENING_RADIUS;
        BlockState skyView = mirrored
                ? (wideSkyView ? AgarthaBlocks.MAW_SKY_OVERWORLD_WIDE : AgarthaBlocks.MAW_SKY_OVERWORLD_NARROW)
                        .get().defaultBlockState()
                : (wideSkyView ? AgarthaBlocks.MAW_SKY_AGARTHA_WIDE : AgarthaBlocks.MAW_SKY_AGARTHA_NARROW)
                        .get().defaultBlockState();
        for (int tileX = 0; tileX <= radius * 2; tileX++) {
            for (int tileZ = 0; tileZ <= radius * 2; tileZ++) {
                BlockState tileState = skyView
                        .setValue(MawSkyViewBlock.TILE_X, tileX)
                        .setValue(MawSkyViewBlock.TILE_Z, tileZ);
                level.setBlock(
                        new BlockPos(
                                x + tileX - radius,
                                minY,
                                z + tileZ - radius
                        ),
                        tileState,
                        2
                );
            }
        }
    }

    /** Terrain heights around a Maw. Overworld walls follow the actual terrain before the
     *  cut, including surface snow and ice. Agartha uses its noise heights. */
    private static final class Ground {
        /** Covers the widest Maw part: a Gape (up to 23 long, shifted 4) and its walls. */
        static final int RADIUS = 20;
        private static final int SIZE = RADIUS * 2 + 1;
        private final int x0, z0, surfaceY, clearTop;
        private final int[] heights = new int[SIZE * SIZE];
        private final net.minecraft.world.level.chunk.ChunkGenerator generator;
        private final net.minecraft.world.level.levelgen.RandomState randomState;
        private final net.minecraft.world.level.LevelHeightAccessor heightAccessor;

        private Ground(WorldGenLevel level, int x0, int z0, int surfaceY) {
            this.x0 = x0;
            this.z0 = z0;
            this.surfaceY = surfaceY;
            this.clearTop = Math.min(level.getMaxBuildHeight() - 1, surfaceY + 32);
            ServerLevel server = level.getLevel();
            this.generator = server.getChunkSource().getGenerator();
            this.randomState = server.getChunkSource().randomState();
            this.heightAccessor = level;
            Arrays.fill(heights, Integer.MIN_VALUE);
        }

        static Ground sample(WorldGenLevel level, int x, int z, int surfaceY) {
            Ground ground = new Ground(level, x, z, surfaceY);
            if (level.getLevel().dimension().equals(Level.OVERWORLD)) {
                for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                    for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                        ground.heights[heightIndex(dx, dz)] = groundSurfaceY(level, x + dx, z + dz);
                    }
                }
            }
            return ground;
        }

        private static int heightIndex(int dx, int dz) {
            return (dx + RADIUS) * SIZE + dz + RADIUS;
        }

        /** First free Y above the sampled terrain at (x, z). */
        int at(int x, int z) {
            int dx = x - x0, dz = z - z0;
            if (Math.abs(dx) > RADIUS || Math.abs(dz) > RADIUS) return surfaceY;
            int index = heightIndex(dx, dz);
            if (heights[index] == Integer.MIN_VALUE) {
                heights[index] = generator.getFirstFreeHeight(x, z, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        heightAccessor, randomState);
            }
            return heights[index];
        }

        /** Highest wall block for the column: the ground's top block, at most clearTop. */
        int wallTop(int x, int z) {
            return Math.min(at(x, z) - 1, clearTop);
        }
    }

    private static void clearMawSkyOpening(
            WorldGenLevel level,
            int x,
            int z,
            int surfaceY,
            MawType shape,
            boolean mirrored,
            Ground ground,
            double temperature
    ) {
        int clearTop = Math.min(level.getMaxBuildHeight() - 1, surfaceY + 32);
        int minY = level.getMinBuildHeight();
        if (clearTop <= surfaceY + 1) {
            return;
        }

        if (shape == MawType.GAPE) {
            boolean alongX = gapeRunsAlongX(x, z);
            int axisX = alongX ? 1 : 0;
            int axisZ = alongX ? 0 : 1;
            int length = gapeLength(x, z);
            int firstOffset = -(length / 2);
            int lastOffset = length - 1 - length / 2;
            for (int y = surfaceY + 2; y <= clearTop; y++) {
                for (int offset = firstOffset - 1; offset <= lastOffset + 1; offset++) {
                    for (int across = -2; across <= 2; across++) {
                        BlockPos pos = new BlockPos(x + axisX * offset - axisZ * across, y, z + axisZ * offset + axisX * across);
                        boolean inside = Math.abs(across) <= 1 && offset >= firstOffset && offset <= lastOffset;
                        if (inside) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        } else if (y <= ground.wallTop(pos.getX(), pos.getZ())) {
                            level.setBlock(pos, mawWallState(pos, minY, surfaceY, temperature), 2);
                        }
                    }
                }
            }
            return;
        }

        int radius = openingRadius(shape, surfaceY, level.getMinBuildHeight(), surfaceY, mirrored);
        for (int y = surfaceY + 2; y <= clearTop; y++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    BlockPos pos = new BlockPos(x + dx, y, z + dz);
                    if (Math.max(Math.abs(dx), Math.abs(dz)) <= radius) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    } else if (y <= ground.wallTop(pos.getX(), pos.getZ())) {
                        level.setBlock(pos, mawWallState(pos, minY, surfaceY, temperature), 2);
                    }
                }
            }
        }
    }

    private static void placeReturnPlatform(WorldGenLevel level, int x, int z) {
        removeLegacyReturnPlatform(level, x, z);
        int platformY = returnPlatformY(level);
        BlockState pad = AgarthaBlocks.SEAM_RING_RIM.get().defaultBlockState()
                .setValue(AgarthaBlocks.SEAM_RING_RIM_IS_PAD, true);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(
                        new BlockPos(x + dx, platformY, z + dz),
                        pad,
                        2
                );
            }
        }
    }

    private static void removeLegacyReturnPlatform(WorldGenLevel level, int x, int z) {
        removeLegacyReturnPlatformAt(level, x, z, level.getMinBuildHeight() + 3);
        removeLegacyReturnPlatformAt(level, x, z, level.getMinBuildHeight() + 12);
        removeLegacyReturnPlatformAt(level, x, z, level.getMinBuildHeight() + 20);
        removeLegacyReturnPlatformAt(level, x, z, level.getMinBuildHeight() + 23);
    }

    private static void removeLegacyReturnPlatformAt(WorldGenLevel level, int x, int z, int legacyY) {
        if (legacyY == returnPlatformY(level)) {
            return;
        }

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.getBlockState(new BlockPos(x + dx, legacyY, z + dz))
                        .is(AgarthaBlocks.SEAM_RING_RIM)) {
                    return;
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(new BlockPos(x + dx, legacyY, z + dz), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static int returnPlatformY(WorldGenLevel level) {
        return level.getMinBuildHeight() + RETURN_PLATFORM_BLOCK_OFFSET;
    }

    private static int openingRadius(MawType shape, int y, int minY, int surfaceY, boolean mirrored) {
        if (shape == MawType.CURRENT || shape == MawType.TWISTED || shape == MawType.GAPE) {
            return SMALL_OPENING_RADIUS;
        }

        double progress = Math.clamp((double) (y - minY) / (surfaceY - minY), 0.0, 1.0);
        if (mirrored) {
            progress = 1.0 - progress;
        }
        return shape == MawType.LARGE
                ? (int) Math.round(SMALL_OPENING_RADIUS
                        + (LARGE_OPENING_RADIUS - SMALL_OPENING_RADIUS) * progress)
                : (int) Math.round(LARGE_OPENING_RADIUS
                        - (LARGE_OPENING_RADIUS - SMALL_OPENING_RADIUS) * progress);
    }

    private static void buildGapeRift(
            WorldGenLevel level,
            int x,
            int z,
            int minY,
            int surfaceY,
            boolean mirrored,
            double temperature,
            Ground ground
    ) {
        int platformY = returnPlatformY(level);
        int riftTopY = surfaceY + 1;
        int riftBottomY = platformY + 1;
        int riftDepth = riftTopY - riftBottomY;
        int maxLength = gapeLength(x, z);
        boolean alongX = gapeRunsAlongX(x, z);
        int axisX = alongX ? 1 : 0;
        int axisZ = alongX ? 0 : 1;
        int normalX = -axisZ;
        int normalZ = axisX;
        double phase = Math.floorMod(31L * x + 17L * z, 6283L) / 1000.0;

        if (riftDepth > 0) {
            for (int y = riftTopY; y >= riftBottomY; y--) {
                double progress = (riftTopY - y) / (double) riftDepth;
                double envelope = Math.sin(Math.PI * progress);
                double sideShift = Math.sin(progress * Math.PI * 4.0 + phase)
                        * 4.0 * envelope * (mirrored ? -1.0 : 1.0);
                double axisShift = Math.sin(progress * Math.PI * 3.0 + phase) * 2.0 * envelope;
                int centerX = (int) Math.round(normalX * sideShift + axisX * axisShift);
                int centerZ = (int) Math.round(normalZ * sideShift + axisZ * axisShift);
                int length = (int) Math.round(maxLength + (3 - maxLength) * progress);

                for (int along = 0; along < length; along++) {
                    int offset = along - length / 2;
                    int lineX = x + centerX + axisX * offset;
                    int lineZ = z + centerZ + axisZ * offset;
                    for (int across = -2; across <= 2; across++) {
                        BlockPos pos = new BlockPos(lineX + normalX * across, y, lineZ + normalZ * across);
                        if (Math.abs(across) <= 1) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        } else if (y <= ground.wallTop(pos.getX(), pos.getZ())) {
                            level.setBlock(pos, mawWallState(pos, minY, surfaceY, temperature), 2);
                        }
                    }
                }
            }
        }

        for (int y = minY; y <= platformY; y++) {
            for (int dx = -SMALL_OPENING_RADIUS; dx <= SMALL_OPENING_RADIUS; dx++) {
                for (int dz = -SMALL_OPENING_RADIUS; dz <= SMALL_OPENING_RADIUS; dz++) {
                    level.setBlock(
                            new BlockPos(x + dx, y, z + dz),
                            Blocks.AIR.defaultBlockState(),
                            2
                    );
                }
            }
        }
        for (int y = platformY + 1; y <= platformY + 3; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlock(
                            new BlockPos(x + dx, y, z + dz),
                            Blocks.AIR.defaultBlockState(),
                            2
                    );
                }
            }
        }
    }

    private static int gapeLength(int x, int z) {
        return GAPE_MIN_LENGTH + (int) Math.floorMod(31L * x + 17L * z, GAPE_MAX_LENGTH - GAPE_MIN_LENGTH + 1);
    }

    private static boolean gapeRunsAlongX(int x, int z) {
        return Math.floorMod(13L * x + 7L * z, 2L) == 0;
    }

    private static void buildTwistedCave(
            WorldGenLevel level,
            int x,
            int z,
            int minY,
            int surfaceY,
            boolean mirrored,
            boolean sealLegacyShaft,
            double temperature
    ) {
        int platformY = returnPlatformY(level);
        int passageTopY = surfaceY - 3;
        int passageBottomY = platformY + 4;
        int passageHeight = passageTopY - passageBottomY;

        if (sealLegacyShaft) {
            int legacyShaftRadius = TWISTED_TUNNEL_RADIUS + 1;
            for (int y = minY + 1; y <= surfaceY + 1; y++) {
                for (int dx = -legacyShaftRadius; dx <= legacyShaftRadius; dx++) {
                    for (int dz = -legacyShaftRadius; dz <= legacyShaftRadius; dz++) {
                        BlockPos pos = new BlockPos(x + dx, y, z + dz);
                        level.setBlock(
                                pos,
                                mawWallState(pos, minY, surfaceY, temperature),
                                2
                        );
                    }
                }
            }
        }

        for (int y = minY; y <= platformY; y++) {
            for (int dx = -SMALL_OPENING_RADIUS; dx <= SMALL_OPENING_RADIUS; dx++) {
                for (int dz = -SMALL_OPENING_RADIUS; dz <= SMALL_OPENING_RADIUS; dz++) {
                    level.setBlock(
                            new BlockPos(x + dx, y, z + dz),
                            Blocks.AIR.defaultBlockState(),
                            2
                    );
                }
            }
        }

        int chamberTopY = passageBottomY + 2;
        for (int y = platformY + 1; y <= chamberTopY; y++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    int radius = Math.max(Math.abs(dx), Math.abs(dz));
                    BlockPos pos = new BlockPos(x + dx, y, z + dz);
                    if (radius <= 2) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    } else if (radius == 3) {
                        level.setBlock(pos, mawWallState(pos, minY, surfaceY, temperature), 2);
                    }
                }
            }
        }

        for (int y = surfaceY - 3; y <= surfaceY + 1; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(
                            new BlockPos(x + dx, y, z + dz),
                            Blocks.AIR.defaultBlockState(),
                            2
                    );
                }
            }
        }

        double handedness = mirrored ? -1.0 : 1.0;
        if (passageHeight > 0) {
            for (int y = passageTopY; y >= passageBottomY; y--) {
                double progress = (passageTopY - y) / (double) passageHeight;
                double envelope = Math.sin(Math.PI * progress);
                double angle = handedness * (
                        progress * passageHeight * (Math.PI * 2.0 / 22.0)
                                + Math.sin(progress * Math.PI * 6.0) * 0.28
                );
                double radius = (TWISTED_TUNNEL_RADIUS - 0.35) * envelope
                        + Math.sin(progress * Math.PI * 10.0) * 0.35 * envelope;
                double centerX = Math.sin(progress * Math.PI * 4.0) * 0.55 * envelope;
                double centerZ = handedness * Math.sin(progress * Math.PI * 6.0 + 0.8) * 0.55 * envelope;
                int centerBlockX = (int) Math.round(centerX + Math.cos(angle) * radius);
                int centerBlockZ = (int) Math.round(centerZ + Math.sin(angle) * radius);

                for (int tunnelDy = 0; tunnelDy < TWISTED_TUNNEL_HEIGHT; tunnelDy++) {
                    for (int dx = -TWISTED_TUNNEL_CARVE_RADIUS;
                            dx <= TWISTED_TUNNEL_CARVE_RADIUS;
                            dx++) {
                        for (int dz = -TWISTED_TUNNEL_CARVE_RADIUS;
                                dz <= TWISTED_TUNNEL_CARVE_RADIUS;
                                dz++) {
                            int wallDistance = Math.max(Math.abs(dx), Math.abs(dz));
                            BlockPos pos = new BlockPos(
                                    x + centerBlockX + dx,
                                    y + tunnelDy,
                                    z + centerBlockZ + dz
                            );
                            level.setBlock(
                                    pos,
                                    wallDistance == TWISTED_TUNNEL_CARVE_RADIUS
                                            ? mawWallState(pos, minY, surfaceY, temperature)
                                            : Blocks.AIR.defaultBlockState(),
                                    2
                            );
                        }
                    }
                }
            }
        }
    }

    private static boolean overlapsVillage(WorldGenLevel level, int x, int y, int z) {
        for (int dx = -8; dx <= 8; dx += 4) {
            for (int dz = -8; dz <= 8; dz += 4) {
                if (level.getLevel().structureManager()
                        .getStructureWithPieceAt(new BlockPos(x + dx, y, z + dz), StructureTags.VILLAGE)
                        .isValid()) {
                    return true;
                }
            }
        }
        return false;
    }

    private record MawMarker(MawType type, int surfaceY, int markerRadius) {
    }
}
