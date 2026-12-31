package dev.agartha.world.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.RandomState;
import javax.annotation.Nullable;

/**
 * A structure too wide for one start (the Castle in the Sky, 388 × 389 blocks): Minecraft builds a
 * start's pieces only within 8 chunks of the chunk it starts in. The template is split into
 * 16 × 16-column tiles, one per chunk ({@code dev/generators/split_castle_tiles.py}), and each tile is
 * its own start, in the chunk it fills, so each block of the template is walked once. The structure
 * set offers every chunk (random_spread, spacing 1, separation 0); this class decides which of them
 * start a tile.
 *
 * <p>Sites lie on their own grid ({@code spacing}, {@code separation}, {@code salt}, as random_spread
 * places them), centred on the grid's chosen chunk. Every tile of a site reaches the same verdict and
 * the same height: the biome under the centre, then the highest ground under the footprint; the
 * site floats {@code hover} blocks above it, lower if the build limit asks for that, and is dropped
 * where fewer than {@code min_gap} blocks of air would remain. Verdicts are cached per site.
 *
 * <p>A {@code grounded} site (the Heart of the Sun) stands on the ground instead. A grid of samples
 * under the footprint must be dry and vary by at most {@code max_slope}; the bottom layer sits
 * {@code sink} layers below the median ground. Each tile then clears its columns above the bottom,
 * fills any dip beneath itself and, at the footprint's edge, grades the ground outside
 * ({@link VaelSiteStructure#skirt}). A grounded site with {@code min_water_depth} (Atlantis) stands on the
 * seabed under open water: its height is read from the floor and what it clears below sea level
 * becomes water, so only the template's own air stays dry. Vael sites keep clear of a standing grounded site, and features
 * that could reach into one are not placed ({@link #guards}).
 */
public final class TiledSiteStructure extends Structure {
    public static final MapCodec<TiledSiteStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            ResourceLocation.CODEC.fieldOf("tiles").forGetter(s -> s.tiles),
            ExtraCodecs.POSITIVE_INT.fieldOf("size_x").forGetter(s -> s.sizeX),
            ExtraCodecs.POSITIVE_INT.fieldOf("size_y").forGetter(s -> s.sizeY),
            ExtraCodecs.POSITIVE_INT.fieldOf("size_z").forGetter(s -> s.sizeZ),
            Codec.intRange(32, 4096).fieldOf("spacing").forGetter(s -> s.spacing),
            Codec.intRange(0, 4096).fieldOf("separation").forGetter(s -> s.separation),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(s -> s.salt),
            Codec.intRange(0, 1024).optionalFieldOf("hover", 48).forGetter(s -> s.hover),
            Codec.intRange(0, 256).optionalFieldOf("min_gap", 16).forGetter(s -> s.minGap),
            Codec.BOOL.optionalFieldOf("grounded", false).forGetter(s -> s.grounded),
            Codec.intRange(0, 64).optionalFieldOf("sink", 0).forGetter(s -> s.sink),
            Codec.intRange(0, 256).optionalFieldOf("max_slope", 256).forGetter(s -> s.maxSlope),
            Codec.intRange(0, 128).optionalFieldOf("min_water_depth", 0).forGetter(s -> s.minWaterDepth),
            Codec.INT.optionalFieldOf("bottom_y", Integer.MIN_VALUE).forGetter(s -> s.bottomY)
    ).apply(i, TiledSiteStructure::new));

    /** Columns per tile side: one chunk, so a tile is placed once, in the chunk it fills. */
    public static final int TILE = 16;
    /** Ground samples along each side of the footprint. */
    private static final int SAMPLES = 7;
    /** A site's verdict: its bottom Y and the ground under its centre; {@link #NONE} where it may not stand. */
    private record Verdict(int bottom, int ground) {}
    private static final Verdict NONE = new Verdict(Integer.MIN_VALUE, 0);

    private final ResourceLocation tiles;
    private final int sizeX, sizeY, sizeZ;
    private final int spacing, separation, salt, hover, minGap;
    private final boolean grounded;
    private final int sink, maxSlope;
    /** Above zero, a grounded site stands on the seabed (Atlantis): the median sample needs at least this
     *  much water over the floor and every sample a third of it; cleared cells below sea level become water. */
    private final int minWaterDepth;
    /** Unless {@link #FREE_BOTTOM}, a seabed site's bottom layer stands at this world Y wherever the
     *  seabed lies (Atlantis: a city sunk in a crater down to the world's floor). Its layer {@code sink}
     *  is then the height the ground round it is graded to. */
    private final int bottomY;
    private static final int FREE_BOTTOM = Integer.MIN_VALUE;
    private final Map<Site, Verdict> verdicts = new ConcurrentHashMap<>();

    public TiledSiteStructure(StructureSettings settings, ResourceLocation tiles, int sizeX, int sizeY, int sizeZ,
            int spacing, int separation, int salt, int hover, int minGap, boolean grounded, int sink, int maxSlope,
            int minWaterDepth, int bottomY) {
        super(settings);
        if (separation >= spacing) throw new IllegalArgumentException("separation must be below spacing");
        this.tiles = tiles;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.spacing = spacing;
        this.separation = separation;
        this.salt = salt;
        this.hover = hover;
        this.minGap = minGap;
        this.grounded = grounded;
        this.sink = sink;
        this.maxSlope = maxSlope;
        this.minWaterDepth = minWaterDepth;
        this.bottomY = bottomY;
        if (minWaterDepth > 0 && !grounded) throw new IllegalArgumentException("a seabed site must be grounded");
    }

    private boolean submerged() {
        return minWaterDepth > 0;
    }

    private record Site(long seed, int regionX, int regionZ) {}

    /** Chunks across the footprint, rounded up. */
    private int chunksX() { return (sizeX + 15) >> 4; }
    private int chunksZ() { return (sizeZ + 15) >> 4; }

    /** The chunk a region's site is centred on. */
    public ChunkPos centre(long seed, int regionX, int regionZ) {
        // Every plant and tree asks for the same few regions; rolling them each time was a good part of what world generation
        // left to the garbage collector. The entries never change, so threads may race for a slot.
        int slot = (regionX & 15) << 4 | regionZ & 15;
        Centre known = centres[slot];
        if (known == null || known.seed != seed || known.regionX != regionX || known.regionZ != regionZ) {
            centres[slot] = known = new Centre(seed, regionX, regionZ, rollCentre(seed, regionX, regionZ));
        }
        return known.chunk;
    }

    private record Centre(long seed, int regionX, int regionZ, ChunkPos chunk) {}

    private final Centre[] centres = new Centre[256];

    private ChunkPos rollCentre(long seed, int regionX, int regionZ) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureWithSalt(seed, regionX, regionZ, salt);
        int x = random.nextInt(spacing - separation), z = random.nextInt(spacing - separation);
        ChunkPos pos = new ChunkPos(regionX * spacing + x, regionZ * spacing + z);
        return pos;
    }

    /** The site's corner chunk. */
    private ChunkPos corner(ChunkPos centre) {
        return new ChunkPos(centre.x - chunksX() / 2, centre.z - chunksZ() / 2);
    }

    /** What a verdict reads: the generator's terrain, from a structure start or a feature alike. */
    private record Terrain(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        int surface(int x, int z) {
            return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
        }

        int floor(int x, int z) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        }
    }

    private Verdict verdict(Terrain terrain, long seed, int rx, int rz) {
        Verdict verdict = verdicts.computeIfAbsent(new Site(seed, rx, rz), s -> {
            ChunkPos centre = centre(seed, rx, rz);
            return judge(terrain, centre, corner(centre));
        });
        if (verdicts.size() > 4096) verdicts.clear();
        return verdict;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        Terrain terrain = new Terrain(context.chunkGenerator(), context.randomState(), context.heightAccessor());
        int reachX = chunksX() + 2, reachZ = chunksZ() + 2;
        for (int rx = Math.floorDiv(chunk.x - reachX, spacing); rx <= Math.floorDiv(chunk.x + reachX, spacing); rx++) {
            for (int rz = Math.floorDiv(chunk.z - reachZ, spacing); rz <= Math.floorDiv(chunk.z + reachZ, spacing); rz++) {
                ChunkPos centre = centre(context.seed(), rx, rz);
                ChunkPos corner = corner(centre);
                int tx = chunk.x - corner.x, tz = chunk.z - corner.z;
                if (chunk.x < corner.x || chunk.z < corner.z || tx * TILE >= sizeX || tz * TILE >= sizeZ) continue;
                Verdict verdict = verdict(terrain, context.seed(), rx, rz);
                if (verdict == NONE) continue; // a neighbouring region's site may still cover this chunk
                int bottom = verdict.bottom();
                BlockPos origin = new BlockPos(corner.getMinBlockX() + tx * TILE, bottom, corner.getMinBlockZ() + tz * TILE);
                TileTemplatePiece piece = new TileTemplatePiece(
                        ResourceLocation.fromNamespaceAndPath(tiles.getNamespace(), tiles.getPath() + "/tile_" + tx + "_" + tz),
                        origin, Math.min(TILE, sizeX - tx * TILE), sizeY, Math.min(TILE, sizeZ - tz * TILE));
                StructurePiecesBuilder builder = new StructurePiecesBuilder();
                builder.addPiece(piece);
                int cx = centre.getMiddleBlockX(), cz = centre.getMiddleBlockZ();
                // Every tile reports the site's centre, so the biome test agrees for all of them.
                return Optional.of(new GenerationStub(new BlockPos(cx, verdict.ground(), cz), Either.right(builder)));
            }
        }
        return Optional.empty();
    }

    /** The site's verdict, or {@link #NONE} where it may not stand. */
    private Verdict judge(Terrain terrain, ChunkPos centre, ChunkPos corner) {
        int cx = centre.getMiddleBlockX(), cz = centre.getMiddleBlockZ();
        int ground = terrain.surface(cx, cz);
        if (!biomes().contains(terrain.generator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(cx),
                QuartPos.fromBlock(ground), QuartPos.fromBlock(cz), terrain.random().sampler()))) return NONE;
        int x0 = corner.getMinBlockX(), z0 = corner.getMinBlockZ();
        if (grounded) return grounded(terrain, ground, x0, z0);
        int highest = ground;
        for (int i = 0; i < SAMPLES; i++) {
            for (int j = 0; j < SAMPLES; j++) {
                highest = Math.max(highest, terrain.surface(x0 + (sizeX - 1) * i / (SAMPLES - 1),
                        z0 + (sizeZ - 1) * j / (SAMPLES - 1)));
            }
        }
        int bottom = Math.min(highest + hover, (terrain.heights().getMaxBuildHeight() - 1) - sizeY + 1);
        return bottom < highest + minGap ? NONE : new Verdict(bottom, ground);
    }

    /** Ground samples along each side of a grounded footprint. */
    private static final int GROUNDED_SAMPLES = 9;

    /** A grounded site's verdict: dry ground everywhere, within the slope, its bottom below the median. */
    private Verdict grounded(Terrain terrain, int centreGround, int x0, int z0) {
        int[] heights = new int[GROUNDED_SAMPLES * GROUNDED_SAMPLES];
        int[] depths = new int[heights.length];
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, n = 0;
        for (int i = 0; i < GROUNDED_SAMPLES; i++) {
            for (int j = 0; j < GROUNDED_SAMPLES; j++) {
                int x = x0 + (sizeX - 1) * i / (GROUNDED_SAMPLES - 1), z = z0 + (sizeZ - 1) * j / (GROUNDED_SAMPLES - 1);
                int surface = terrain.surface(x, z), floor = terrain.floor(x, z);
                if (submerged()) {
                    // Open water over the whole footprint: no islet or shelf breaks the surface.
                    if ((surface - floor) * 3 < minWaterDepth) return NONE;
                    depths[n] = surface - floor;
                    surface = floor;
                } else if (surface != floor) {
                    return NONE; // water or lava over the ground
                }
                min = Math.min(min, surface);
                max = Math.max(max, surface);
                if (max - min > maxSlope) return NONE;
                heights[n++] = surface;
            }
        }
        java.util.Arrays.sort(heights);
        if (submerged()) {
            java.util.Arrays.sort(depths);
            if (depths[n / 2] < minWaterDepth) return NONE;
        }
        // The surface height is the first free block: the bottom layer replaces the block under it.
        int bottom = heights[n / 2] - 1 - sink;
        if (bottomY != FREE_BOTTOM) bottom = bottomY;
        if (bottom + sizeY > (terrain.heights().getMaxBuildHeight() - 1)) return NONE;
        return new Verdict(bottom, centreGround);
    }

    /** Steps whose features stay at the height they are placed: ores and cave decoration. */
    private static final java.util.Set<Integer> UNDERGROUND = java.util.Set.of(
            net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal(),
            net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal());

    /** How far a feature placed outside a grounded site may reach into it: a feature writes only
     *  within the chunks next to its own, and the site's edges lie on chunk borders. */
    private static final int FEATURE_REACH = 16;

    /** The grounded tiled structures of the registry last asked about. */
    private static volatile java.lang.ref.WeakReference<Object> groundedKey = new java.lang.ref.WeakReference<>(null);
    private static volatile List<TiledSiteStructure> groundedList = List.of();

    private static List<TiledSiteStructure> groundedStructures(net.minecraft.core.RegistryAccess access) {
        var registry = access.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        if (groundedKey.get() != registry) {
            List<TiledSiteStructure> found = new java.util.ArrayList<>();
            for (var structure : registry) {
                if (structure instanceof TiledSiteStructure tiled && tiled.grounded) found.add(tiled);
            }
            groundedList = List.copyOf(found);
            groundedKey = new java.lang.ref.WeakReference<>(registry);
        }
        return groundedList;
    }

    /** The box of a grounded site that stands within {@code margin} blocks of this column, or null.
     *  Only candidates whose footprint is that near are judged, and each verdict is cached. */
    private @Nullable BoundingBox standingNear(Terrain terrain, long seed, int x, int z, int margin) {
        int cx = x >> 4, cz = z >> 4;
        int reachX = chunksX() + 2 + (margin >> 4), reachZ = chunksZ() + 2 + (margin >> 4);
        for (int rx = Math.floorDiv(cx - reachX, spacing); rx <= Math.floorDiv(cx + reachX, spacing); rx++) {
            for (int rz = Math.floorDiv(cz - reachZ, spacing); rz <= Math.floorDiv(cz + reachZ, spacing); rz++) {
                ChunkPos corner = corner(centre(seed, rx, rz));
                int minX = corner.getMinBlockX(), minZ = corner.getMinBlockZ();
                if (x < minX - margin || z < minZ - margin || x >= minX + sizeX + margin || z >= minZ + sizeZ + margin) continue;
                Verdict verdict = verdict(terrain, seed, rx, rz);
                if (verdict != NONE) {
                    return new BoundingBox(minX, verdict.bottom(), minZ, minX + sizeX - 1, verdict.bottom() + sizeY - 1,
                            minZ + sizeZ - 1);
                }
            }
        }
        return null;
    }

    /** Whether a grounded site stands within {@code margin} blocks of this column: Vael sites keep out. */
    static boolean claimed(Structure.GenerationContext context, int x, int z, int margin) {
        Terrain terrain = new Terrain(context.chunkGenerator(), context.randomState(), context.heightAccessor());
        for (TiledSiteStructure tiled : groundedStructures(context.registryAccess())) {
            if (tiled.standingNear(terrain, context.seed(), x, z, margin) != null) return true;
        }
        return false;
    }

    /** Whether a feature at this origin could reach into a grounded site: lakes, vents and springs
     *  placed from a neighbouring chunk would otherwise cut into a site already built. */
    public static boolean guards(WorldGenLevel level, ChunkGenerator generator, BlockPos origin) {
        // Only during generation: a sapling grown by a player is no threat to the site.
        if (!(level instanceof net.minecraft.server.level.WorldGenRegion)) return false;
        List<TiledSiteStructure> sites = groundedStructures(level.registryAccess());
        if (sites.isEmpty()) return false;
        Terrain terrain = new Terrain(generator, level.getLevel().getChunkSource().randomState(), level);
        for (TiledSiteStructure tiled : sites) {
            BoundingBox box = tiled.standingNear(terrain, level.getSeed(), origin.getX(), origin.getZ(), FEATURE_REACH);
            // Ores and cave decoration keep their depth; anything else may read its own height.
            if (box != null && (!UNDERGROUND.contains(dev.agartha.world.VegetationGround.step())
                    || origin.getY() >= box.minY() - tiled.maxSlope - FEATURE_REACH)) return true;
            // On a deep site's long apron the seabed has been graded down, and features find their
            // height through maps that may still hold the old ground: they would hang in the water over
            // it, depending on which chunk generated first. The apron grows its own plants instead
            // (VaelSiteStructure.skirt), so nothing else is placed there.
            if (box == null && tiled.skirtWidth() > FEATURE_REACH
                    && !UNDERGROUND.contains(dev.agartha.world.VegetationGround.step())
                    && tiled.standingNear(terrain, level.getSeed(), origin.getX(), origin.getZ(),
                            tiled.skirtWidth()) != null) {
                return true;
            }
        }
        return false;
    }

    /** A site set at a fixed depth (Atlantis, sunk in its crater) blends the seabed down to its edge over a
     *  long apron, so the ground falls away gently instead of in a cliff. */
    static final int DEEP_SKIRT = 80;

    private int skirtWidth() {
        return bottomY != FREE_BOTTOM ? DEEP_SKIRT : VaelSiteStructure.SKIRT;
    }

    @Override
    public BoundingBox adjustBoundingBox(BoundingBox box) {
        return grounded ? VaelSiteStructure.withSkirt(box, skirtWidth()) : super.adjustBoundingBox(box);
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, PiecesContainer pieces) {
        if (!grounded) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<BoundingBox> nearby = VaelSiteStructure.nearbyPieces(structures, chunk, pieces);
        for (StructurePiece piece : pieces.pieces()) {
            if (!(piece instanceof TileTemplatePiece tile)) continue;
            BoundingBox box = piece.getBoundingBox();
            if (box.intersects(chunkBox)) {
                clearAndPlaceTile(level, structures, generator, random, chunkBox, chunk, pos, piece, box, nearby);
            }
            int[] index = tile.tileIndex();
            if (index == null) continue;
            int minX = box.minX() - index[0] * TILE, minZ = box.minZ() - index[1] * TILE;
            BoundingBox site = new BoundingBox(minX, box.minY(), minZ, minX + sizeX - 1, box.maxY(), minZ + sizeZ - 1);
            // Only boundary tiles own apron columns. Restrict each tile to its projected part of the apron.
            BoundingBox apron = new BoundingBox(
                    box.minX() == site.minX() ? box.minX() - skirtWidth() : box.minX(), chunkBox.minY(),
                    box.minZ() == site.minZ() ? box.minZ() - skirtWidth() : box.minZ(),
                    box.maxX() == site.maxX() ? box.maxX() + skirtWidth() : box.maxX(), chunkBox.maxY(),
                    box.maxZ() == site.maxZ() ? box.maxZ() + skirtWidth() : box.maxZ());
            if (!apron.intersects(chunkBox)) continue;
            BoundingBox columns = new BoundingBox(Math.max(apron.minX(), chunkBox.minX()), chunkBox.minY(),
                    Math.max(apron.minZ(), chunkBox.minZ()), Math.min(apron.maxX(), chunkBox.maxX()), chunkBox.maxY(),
                    Math.min(apron.maxZ(), chunkBox.maxZ()));
            VaelSiteStructure.skirt(level, site, columns, submerged(), generator.getSeaLevel(), sink, nearby, skirtWidth());
        }
    }

    private void clearAndPlaceTile(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos.MutableBlockPos pos,
            StructurePiece piece, BoundingBox box, List<BoundingBox> nearby) {
        // Clear what the terrain left above the bottom layer, then set the tile again.
        int top = Math.min((level.getMaxBuildHeight() - 1), box.maxY() + VaelSiteStructure.CLEAR_ABOVE);
        int seaLevel = generator.getSeaLevel();
        for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                for (int y = box.minY() + 1; y <= top; y++) {
                    var target = VaelSiteStructure.cleared(submerged(), y, seaLevel);
                    if (level.getBlockState(pos.set(x, y, z)) != target && !VaelSiteStructure.inAny(nearby, pos)) {
                        level.setBlock(pos, target, 2);
                    }
                }
            }
        }
        piece.postProcess(level, structures, generator, random, chunkBox, chunk, box.getCenter());
        VaelSiteStructure.foundation(level, box, chunkBox,
                (submerged() ? Blocks.TUFF : Blocks.BLACKSTONE).defaultBlockState(), submerged() ? 96 : maxSlope + 8);
    }

    /** Every site centre in the regions overlapping the given chunk square (for validation). */
    public List<ChunkPos> centres(long seed, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
        List<ChunkPos> out = new java.util.ArrayList<>();
        for (int rx = Math.floorDiv(minChunkX, spacing); rx <= Math.floorDiv(maxChunkX, spacing); rx++) {
            for (int rz = Math.floorDiv(minChunkZ, spacing); rz <= Math.floorDiv(maxChunkZ, spacing); rz++) {
                ChunkPos c = centre(seed, rx, rz);
                if (c.x >= minChunkX && c.x <= maxChunkX && c.z >= minChunkZ && c.z <= maxChunkZ) out.add(c);
            }
        }
        return out;
    }

    /** The chunk where a site's first tile starts (for validation). */
    public ChunkPos firstTile(ChunkPos centre) {
        return corner(centre);
    }

    public boolean grounded() { return grounded; }
    public int sizeX() { return sizeX; }
    public int sizeY() { return sizeY; }
    public int sizeZ() { return sizeZ; }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.TILED_SITE.get();
    }
}
