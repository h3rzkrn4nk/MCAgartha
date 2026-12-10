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
            Codec.intRange(0, 256).optionalFieldOf("min_gap", 16).forGetter(s -> s.minGap)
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
    private final Map<Site, Verdict> verdicts = new ConcurrentHashMap<>();

    public TiledSiteStructure(StructureSettings settings, ResourceLocation tiles, int sizeX, int sizeY, int sizeZ,
            int spacing, int separation, int salt, int hover, int minGap) {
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
    }

    private record Site(long seed, int regionX, int regionZ) {}

    /** Chunks across the footprint, rounded up. */
    private int chunksX() { return (sizeX + 15) >> 4; }
    private int chunksZ() { return (sizeZ + 15) >> 4; }

    /** The chunk a region's site is centred on. */
    public ChunkPos centre(long seed, int regionX, int regionZ) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureWithSalt(seed, regionX, regionZ, salt);
        int x = random.nextInt(spacing - separation), z = random.nextInt(spacing - separation);
        return new ChunkPos(regionX * spacing + x, regionZ * spacing + z);
    }

    /** The site's corner chunk. */
    private ChunkPos corner(ChunkPos centre) {
        return new ChunkPos(centre.x - chunksX() / 2, centre.z - chunksZ() / 2);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int reachX = chunksX() + 2, reachZ = chunksZ() + 2;
        for (int rx = Math.floorDiv(chunk.x - reachX, spacing); rx <= Math.floorDiv(chunk.x + reachX, spacing); rx++) {
            for (int rz = Math.floorDiv(chunk.z - reachZ, spacing); rz <= Math.floorDiv(chunk.z + reachZ, spacing); rz++) {
                ChunkPos centre = centre(context.seed(), rx, rz);
                ChunkPos corner = corner(centre);
                int tx = chunk.x - corner.x, tz = chunk.z - corner.z;
                if (chunk.x < corner.x || chunk.z < corner.z || tx * TILE >= sizeX || tz * TILE >= sizeZ) continue;
                Verdict verdict = verdicts.computeIfAbsent(new Site(context.seed(), rx, rz), s -> judge(context, centre, corner));
                if (verdicts.size() > 4096) verdicts.clear();
                if (verdict == NONE) return Optional.empty();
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
    private Verdict judge(GenerationContext context, ChunkPos centre, ChunkPos corner) {
        int cx = centre.getMiddleBlockX(), cz = centre.getMiddleBlockZ();
        int ground = ground(context, cx, cz);
        if (!context.validBiome().test(context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(cx),
                QuartPos.fromBlock(ground), QuartPos.fromBlock(cz), context.randomState().sampler()))) return NONE;
        int highest = ground;
        int x0 = corner.getMinBlockX(), z0 = corner.getMinBlockZ();
        for (int i = 0; i < SAMPLES; i++) {
            for (int j = 0; j < SAMPLES; j++) {
                highest = Math.max(highest, ground(context, x0 + (sizeX - 1) * i / (SAMPLES - 1),
                        z0 + (sizeZ - 1) * j / (SAMPLES - 1)));
            }
        }
        int bottom = Math.min(highest + hover, context.heightAccessor().getMaxBuildHeight() - sizeY + 1);
        return bottom < highest + minGap ? NONE : new Verdict(bottom, ground);
    }

    private static int ground(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
                context.randomState());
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

    public int sizeX() { return sizeX; }
    public int sizeY() { return sizeY; }
    public int sizeZ() { return sizeZ; }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.TILED_SITE.get();
    }
}
