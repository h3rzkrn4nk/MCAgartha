package dev.agartha.world.structure;

import dev.agartha.world.GroundColumn;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.world.Leylines;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.ConstantHeight;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;

/**
 * A small Vael site placed from a template pool (design §9, §15.7): the Vael Wayshrine site and
 * the Abandoned Vael Outpost. Before the jigsaw places anything, the start must pass the site
 * rules, all read from the generator's terrain (no chunk access):
 *
 * <ul>
 *   <li>level ground: the surface over the footprint varies by at most {@code max_slope};</li>
 *   <li>dry: no water over the footprint's centre or corners;</li>
 *   <li>leylines: {@code leylines: "avoid"} needs zero leyline strength over the footprint plus
 *       {@code leyline_margin} blocks (abandoned sites, §15.7); {@code "avoid_nodes"} only keeps
 *       out of node pools, where the Standing Stone Rings will stand; {@code "on_line"} needs a
 *       leyline under the centre, away from the nodes (Wayfarer camps, between two nodes); {@code "near_line"}
 *       is "avoid" (no leyline over the footprint and margin) within {@link #NEAR_LINE_REACH} blocks of a
 *       leyline or node (the intact Vael settlements, kept whole by the line).</li>
 * </ul>
 *
 * The template's bottom layer replaces the surface block ({@code sink} layers lower for a sunken
 * site), and the structure's terrain adaptation fills or clears around it.
 *
 * <p>A {@code grounded} site reads its ground under the template's actual outline and seats its
 * bottom layer at the median height found, so it is cut into the higher side and built up on the
 * lower one by about the same amount. {@code terrain_adaptation: beard_thin} shapes the noise terrain
 * to meet it, and {@link #afterPlace} fills any dip left under it, so no part hangs in the air.
 *
 * <p>A {@code min_water_depth} site stands on the seabed instead (the Sunken Sanctuary): every
 * sample needs at least that much water over the floor, its height is read from the seabed, and the
 * cleared cells below sea level become water rather than air.
 *
 * <p>No site stands within reach of a grounded {@link TiledSiteStructure} that stands (the Heart of
 * the Sun).
 *
 * <p>Nothing is left on top of a site: it generates in the last decoration step, after trees and
 * plants, and everything above its bottom layer is cleared before the template is set again
 * ({@link #afterPlace}), so cells a template leaves empty become air.
 */
public final class VaelSiteStructure extends Structure {
    public enum LeylineRule implements net.minecraft.util.StringRepresentable {
        IGNORE("ignore"), AVOID("avoid"), AVOID_NODES("avoid_nodes"), ON_LINE("on_line"), NEAR_LINE("near_line");

        public static final Codec<LeylineRule> CODEC = net.minecraft.util.StringRepresentable.fromEnum(LeylineRule::values);
        private final String name;

        LeylineRule(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** The leyline strength an {@code on_line} site needs under its centre. */
    static final double ON_LINE_STRENGTH = 0.25;

    /** No lowest ground: the default for {@code min_height}. */
    private static final int NO_MIN_HEIGHT = Integer.MIN_VALUE;

    public static final MapCodec<VaelSiteStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
            Codec.intRange(1, 80).fieldOf("footprint").forGetter(s -> s.footprint),
            Codec.intRange(0, 16).optionalFieldOf("max_slope", 3).forGetter(s -> s.maxSlope),
            LeylineRule.CODEC.optionalFieldOf("leylines", LeylineRule.IGNORE).forGetter(s -> s.leylines),
            Codec.intRange(0, 32).optionalFieldOf("leyline_margin", 4).forGetter(s -> s.leylineMargin),
            Codec.intRange(0, 8).optionalFieldOf("sink", 0).forGetter(s -> s.sink),
            Codec.BOOL.optionalFieldOf("grounded", false).forGetter(s -> s.grounded),
            Codec.intRange(0, 2048).optionalFieldOf("min_leyline_distance", 0).forGetter(s -> s.minLeylineDistance),
            Codec.intRange(0, 64).optionalFieldOf("min_water_depth", 0).forGetter(s -> s.minWaterDepth),
            Codec.INT.optionalFieldOf("min_height", NO_MIN_HEIGHT).forGetter(s -> s.minHeight),
            net.minecraft.core.RegistryCodecs.homogeneousList(net.minecraft.core.registries.Registries.BIOME)
                    .optionalFieldOf("sparse_biomes").forGetter(s -> s.sparseBiomes),
            Codec.floatRange(0, 1).optionalFieldOf("sparse_chance", 1F).forGetter(s -> s.sparseChance),
            KeepClear.LIST.optionalFieldOf("avoid", List.of()).forGetter(s -> s.avoid),
            Codec.intRange(0, 8).optionalFieldOf("near_polar_maw", 0).forGetter(s -> s.nearPolarMaw),
            Climate.CODEC.listOf().optionalFieldOf("climates", List.of()).forGetter(s -> s.climates)
    ).apply(i, VaelSiteStructure::new));

    /** The same site in the materials of a climate: in {@code biomes} it is built from {@code startPool}, whose
     *  templates have the size and layout of the usual ones. The first climate that holds the biome counts. */
    public record Climate(net.minecraft.core.HolderSet<net.minecraft.world.level.biome.Biome> biomes, Holder<StructureTemplatePool> startPool) {
        static final Codec<Climate> CODEC = RecordCodecBuilder.create(i -> i.group(
                net.minecraft.core.RegistryCodecs.homogeneousList(net.minecraft.core.registries.Registries.BIOME).fieldOf("biomes").forGetter(Climate::biomes),
                StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(Climate::startPool)
        ).apply(i, Climate::new));
    }

    private final Holder<StructureTemplatePool> startPool;
    /** The template's longest side: the start may extend this far in any rotation. */
    private final int footprint;
    private final int maxSlope;
    private final LeylineRule leylines;
    private final int leylineMargin;
    /** How many layers of the template lie below the surface layer (the Hollowed ruin is sunk 2). */
    private final int sink;
    private final boolean grounded;
    private final int minLeylineDistance;
    /** Above zero, the site stands on the seabed under at least this much water. */
    private final int minWaterDepth;
    /** The lowest ground a grounded site may sit on (its median ground height), such as a mountaintop. */
    private final int minHeight;
    /** Biomes where a grounded site is rarer: there it stands on only {@code sparseChance} of its tries. */
    private final Optional<net.minecraft.core.HolderSet<net.minecraft.world.level.biome.Biome>> sparseBiomes;
    private final float sparseChance;
    /** Other structure sets this site keeps clear of. */
    private final List<KeepClear> avoid;
    /** Above zero, the site stands only within this many chunks of a Polar Maw candidate (never on it). */
    private final int nearPolarMaw;
    private final List<Climate> climates;
    private final JigsawStructure jigsaw;
    /** One for each climate, in the same order. */
    private final List<JigsawStructure> climateJigsaws;

    /** Spacing of the ground samples under a grounded site's outline. */
    private static final int GROUND_STEP = 4;
    /** The deepest dip a grounded site's foundation fills. */
    private static final int FOUNDATION_DEPTH = 24;

    public VaelSiteStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int footprint,
            int maxSlope, LeylineRule leylines, int leylineMargin, int sink, boolean grounded, int minLeylineDistance,
            int minWaterDepth, int minHeight,
            Optional<net.minecraft.core.HolderSet<net.minecraft.world.level.biome.Biome>> sparseBiomes, float sparseChance,
            List<KeepClear> avoid, int nearPolarMaw, List<Climate> climates) {
        super(settings);
        this.nearPolarMaw = nearPolarMaw;
        this.avoid = avoid;
        this.sparseBiomes = sparseBiomes;
        this.sparseChance = sparseChance;
        this.minHeight = minHeight;
        this.startPool = startPool;
        this.footprint = footprint;
        this.maxSlope = maxSlope;
        this.leylines = leylines;
        this.leylineMargin = leylineMargin;
        this.sink = sink;
        this.grounded = grounded;
        this.minLeylineDistance = minLeylineDistance;
        this.minWaterDepth = minWaterDepth;
        this.climates = climates;
        this.jigsaw = jigsaw(settings, startPool, sink);
        this.climateJigsaws = climates.stream().map(climate -> jigsaw(settings, climate.startPool(), sink)).toList();
    }

    private static JigsawStructure jigsaw(StructureSettings settings, Holder<StructureTemplatePool> pool, int sink) {
        return new JigsawStructure(settings, pool, 1, ConstantHeight.of(VerticalAnchor.absolute(-sink)), false,
                Heightmap.Types.WORLD_SURFACE_WG);
    }

    /** The site in the materials of the climate it stands in. */
    private Optional<GenerationStub> climateStub(GenerationContext context, GenerationStub stub) {
        if (climates.isEmpty()) return Optional.of(stub);
        BlockPos at = stub.position();
        var biome = context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()),
                QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ()), context.randomState().sampler());
        if (!context.validBiome().test(biome)) return Optional.empty();
        // A fresh context repeats the first site's random draws: the variant stands in the same place, turned
        // the same way. With the used one it would turn elsewhere, on ground that may refuse it.
        GenerationContext again = new GenerationContext(context.registryAccess(), context.chunkGenerator(),
                context.biomeSource(), context.randomState(), context.structureTemplateManager(), context.seed(),
                context.chunkPos(), context.heightAccessor(), context.validBiome());
        for (int i = 0; i < climates.size(); i++) {
            if (climates.get(i).biomes().contains(biome)) return climateJigsaws.get(i).findGenerationPoint(again);
        }
        return Optional.of(stub);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        // The jigsaw starts at the chunk's corner; a rotated template reaches up to its longest
        // side from there in either direction.
        int x0 = chunk.getMinBlockX(), z0 = chunk.getMinBlockZ();
        if (nearPolarMaw > 0 && !besideMaw(context.seed(), chunk)) return Optional.empty();
        if (!acceptable(context.chunkGenerator(), context.heightAccessor(), context.randomState(), context.seed(),
                x0, z0)) {
            return Optional.empty();
        }
        if (TiledSiteStructure.claimed(context, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), footprint + 16)) {
            return Optional.empty();
        }
        if (!avoid.isEmpty() && KeepClear.crowded(context, avoid)) return Optional.empty();
        Optional<GenerationStub> stub = jigsaw.findGenerationPoint(context).flatMap(s -> climateStub(context, s));
        return grounded ? stub.flatMap(s -> ground(context, s)) : stub;
    }

    /** A Polar Maw candidate chunk lies within {@code nearPolarMaw} chunks, but not right beside the site. */
    private boolean besideMaw(long seed, ChunkPos chunk) {
        int chance = dev.agartha.world.PolarMawLocator.overworldChance();
        boolean near = false;
        for (int dx = -nearPolarMaw; dx <= nearPolarMaw; dx++) {
            for (int dz = -nearPolarMaw; dz <= nearPolarMaw; dz++) {
                if (!dev.agartha.world.PolarMawLocator.isMawChunk(seed, chunk.x + dx, chunk.z + dz, chance)) continue;
                if (Math.max(Math.abs(dx), Math.abs(dz)) <= 1) return false;
                near = true;
            }
        }
        return near;
    }

    /** Moves a grounded site's pieces down to the lowest ground under their outline, or refuses it. */
    private Optional<GenerationStub> ground(GenerationContext context, GenerationStub stub) {
        // The biome first: the samples below are far dearer, and most candidates are elsewhere.
        BlockPos at = stub.position();
        var biome = context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()),
                QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ()), context.randomState().sampler());
        if (!context.validBiome().test(biome)) return Optional.empty();
        if (sparseBiomes.isPresent() && sparseBiomes.get().contains(biome)
                && sparseRoll(context.seed(), context.chunkPos()) >= sparseChance) {
            return Optional.empty();
        }
        StructurePiecesBuilder pieces = stub.getPiecesBuilder();
        BoundingBox box = pieces.getBoundingBox();
        // A cheap first look at the middle: a site kept to the heights rarely gets past it.
        if (minHeight != NO_MIN_HEIGHT && context.chunkGenerator().getBaseHeight(box.getCenter().getX(), box.getCenter().getZ(),
                Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()) < minHeight - maxSlope) {
            return Optional.empty();
        }
        if (minLeylineDistance > 0) {
            // Use the rotated footprint, including any external fields and yards. Distances to
            // segments and nodes can shrink by no more than the centre-to-corner distance.
            int cx = box.getCenter().getX(), cz = box.getCenter().getZ();
            double radius = Math.hypot((box.getXSpan() + 1) / 2.0 + leylineMargin,
                    (box.getZSpan() + 1) / 2.0 + leylineMargin);
            if (!remoteEnough(context.seed(), cx, cz, minLeylineDistance + radius)) return Optional.empty();
        }
        // Small shrine sites need every column checked; sparse samples can miss a steep edge.
        int step = footprint <= 13 ? 1 : footprint > 48 ? 6 : GROUND_STEP;
        IntArrayList xs = new IntArrayList(), zs = new IntArrayList();
        for (int x = box.minX(); ; x = Math.min(x + step, box.maxX())) {
            xs.add(x);
            if (x == box.maxX()) break;
        }
        for (int z = box.minZ(); ; z = Math.min(z + step, box.maxZ())) {
            zs.add(z);
            if (z == box.maxZ()) break;
        }
        // The same grid as always, but its corners and middle first: a steep or wet site is
        // usually refused after a handful of columns. Acceptance needs every column, so the
        // order cannot change which sites stand or how deep they sit.
        int nx = xs.size(), nz = zs.size();
        int[] order = new int[nx * nz];
        boolean[] early = new boolean[nx * nz];
        int n = 0;
        for (int[] c : new int[][] {{0, 0}, {nx - 1, nz - 1}, {nx - 1, 0}, {0, nz - 1}, {nx / 2, nz / 2}}) {
            int i = c[0] * nz + c[1];
            if (!early[i]) { early[i] = true; order[n++] = i; }
        }
        for (int i = 0; i < order.length; i++) if (!early[i]) order[n++] = i;
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        IntArrayList heights = new IntArrayList(order.length);
        for (int i : order) {
            long column = GroundColumn.heights(context.chunkGenerator(), xs.getInt(i / nz), zs.getInt(i % nz),
                    context.heightAccessor(), context.randomState());
            int surface = GroundColumn.surface(column), floor = GroundColumn.floor(column);
            if (submerged() ? surface - floor < minWaterDepth : surface != floor) return Optional.empty();
            int ground = submerged() ? floor : surface;
            min = Math.min(min, ground);
            max = Math.max(max, ground);
            if (max - min > maxSlope) return Optional.empty();
            heights.add(ground);
        }
        // The surface height is the first free block: the bottom layer replaces the block under it.
        heights.sort(null);
        if (heights.getInt(heights.size() / 2) < minHeight) return Optional.empty();
        int drop = heights.getInt(heights.size() / 2) - 1 - sink - box.minY();
        pieces.offsetPiecesVertically(drop);
        return Optional.of(new GenerationStub(at.above(drop), Either.right(pieces)));
    }

    /** A roll in [0, 1) fixed by the seed and the chunk, so a spot's answer never changes. */
    static double sparseRoll(long seed, ChunkPos chunk) {
        long h = seed ^ chunk.x * 0x632be59bd9b4e019L ^ chunk.z * 0x85157af5d66d2e31L ^ 0x5bd1e995L;
        h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
        h = (h ^ (h >>> 27)) * 0x94d049bb133111ebL;
        return ((h ^ (h >>> 31)) >>> 11) * 0x1.0p-53;
    }

    /** The leyline rule first: it is arithmetic, while each terrain sample walks the noise. */
    private boolean acceptable(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, long seed,
            int x0, int z0) {
        // A grounded site reads its ground under its real outline instead, once that is known.
        return leylinesAllow(seed, x0, z0) && (grounded || groundFits(generator, heights, random, x0, z0));
    }

    private boolean leylinesAllow(long seed, int x0, int z0) {
        if (minLeylineDistance > 0) {
            // A grounded site checks its true outline once oriented. Otherwise, count the
            // furthest rotated corner in the distance from the start.
            double radius = grounded ? 0 : Math.sqrt(2) * (footprint + leylineMargin);
            if (!remoteEnough(seed, x0, z0, minLeylineDistance + radius)) return false;
            if (leylines == LeylineRule.AVOID && minLeylineDistance >= Leylines.NODE_RADIUS) return true;
        }
        if (leylines == LeylineRule.IGNORE) return true;
        Leylines lines = Leylines.forSeed(seed);
        if (leylines == LeylineRule.NEAR_LINE && !nearLeyline(seed, x0, z0, NEAR_LINE_REACH)) return false;
        if (leylines == LeylineRule.AVOID_NODES || leylines == LeylineRule.ON_LINE) {
            Leylines.Node node = lines.nearestNode(x0, z0);
            double dx = node.x() - x0, dz = node.z() - z0;
            double keepOut = Leylines.NODE_RADIUS + footprint + leylineMargin;
            if (dx * dx + dz * dz <= keepOut * keepOut) return false;
            return leylines == LeylineRule.AVOID_NODES || lines.strength(x0, z0) >= ON_LINE_STRENGTH;
        }
        // AVOID: no leyline strength anywhere over the footprint and its margin (4-block grid).
        int reach = footprint + leylineMargin;
        for (int dx = -reach; dx <= reach; dx += 4) {
            for (int dz = -reach; dz <= reach; dz += 4) {
                if (lines.strength(x0 + dx, z0 + dz) > 0.0) return false;
            }
        }
        return true;
    }

    /** How far from a leyline or node a {@code near_line} site may stand (the intact settlements). */
    public static final int NEAR_LINE_REACH = 192;

    /** Whether a leyline or node lies within {@code distance} blocks. */
    public static boolean nearLeyline(long seed, int x, int z, double distance) {
        Leylines lines = Leylines.forSeed(seed);
        if (lines.nodeNear(x, z, distance) != null) return true;
        double[] point = lines.nearestPoint(x, z);
        return point != null && Math.hypot(x - point[0], z - point[1]) <= distance;
    }

    static boolean remoteEnough(long seed, int x, int z, double distance) {
        Leylines lines = Leylines.forSeed(seed);
        if (lines.nodeNear(x, z, distance) != null) return false;
        double[] point = lines.nearestPoint(x, z);
        return point == null || Math.hypot(x - point[0], z - point[1]) >= distance;
    }

    private boolean groundFits(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random,
            int x0, int z0) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        int[][] samples = {{0, 0}, {-footprint, -footprint}, {footprint, -footprint}, {-footprint, footprint},
                {footprint, footprint}};
        for (int[] s : samples) {
            int x = x0 + s[0], z = z0 + s[1];
            long column = GroundColumn.heights(generator, x, z, heights, random);
            int surface = GroundColumn.surface(column);
            if (surface != GroundColumn.floor(column)) return false; // water (or another fluid) over the ground
            min = Math.min(min, surface);
            max = Math.max(max, surface);
            if (max - min > maxSlope) return false;
        }
        return true;
    }

    /** How many layers of the template lie below the ground around it. */
    public int sink() {
        return sink;
    }

    private boolean submerged() {
        return minWaterDepth > 0;
    }

    /** What a cleared cell becomes: water below sea level on a submerged site, air elsewhere. */
    static BlockState cleared(boolean submerged, int y, int seaLevel) {
        return submerged && y < seaLevel ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    /** How far above a site's top its columns are cleared, enough for a tree's crown. */
    static final int CLEAR_ABOVE = 24;

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, PiecesContainer pieces) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int seaLevel = generator.getSeaLevel();
        // What floats overhead was meant to be there: the clearing leaves it alone.
        List<BoundingBox> nearby = nearbyPieces(structures, chunk, pieces);
        for (StructurePiece piece : pieces.pieces()) {
            BoundingBox box = piece.getBoundingBox();
            if (grounded) skirt(level, box, chunkBox, submerged(), seaLevel, sink, nearby);
            if (!box.intersects(chunkBox)) continue;
            int top = Math.min((level.getMaxBuildHeight() - 1), box.maxY() + CLEAR_ABOVE);
            int grade = box.minY() + (grounded && !submerged() ? sink : 0);
            for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
                for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                    if (grade > box.minY()) {
                        // Sparse template corners keep their surrounding soil. Explicit template air still opens vaults.
                        BlockState material = level.getBlockState(pos.set(x, box.minY(), z));
                        if (!isGround(material)) material = generator instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise
                                ? noise.generatorSettings().value().defaultBlock() : Blocks.STONE.defaultBlockState();
                        for (int y = grade; y >= box.minY() && !isGround(level.getBlockState(pos.set(x, y, z))); y--) {
                            level.setBlock(pos, material, 2);
                        }
                    }
                    for (int y = grade + 1; y <= top; y++) {
                        BlockState target = cleared(submerged(), y, seaLevel);
                        if (level.getBlockState(pos.set(x, y, z)) == target || inAny(nearby, pos)) continue;
                        level.setBlock(pos, target, 2);
                    }
                }
            }
            piece.postProcess(level, structures, generator, random, chunkBox, chunk,
                    new BlockPos(box.getCenter().getX(), box.minY(), box.getCenter().getZ()));
            if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pool)
                startPool.unwrapKey().ifPresent(key -> HamletWallBlock.place(level, pool, chunkBox, key.location()));
            if (grounded) {
                foundation(level, box, chunkBox, submerged() ? Blocks.SAND.defaultBlockState() : Blocks.DIRT.defaultBlockState());
            }
        }
    }

    static final int SKIRT = 16;

    @Override
    public BoundingBox adjustBoundingBox(BoundingBox box) {
        return grounded ? withSkirt(box) : super.adjustBoundingBox(box);
    }

    /** Give the apron its own chunk references so each chunk can grade its own columns. */
    static BoundingBox withSkirt(BoundingBox box) {
        return withSkirt(box, SKIRT);
    }

    static BoundingBox withSkirt(BoundingBox box, int width) {
        return new BoundingBox(box.minX() - width, box.minY(), box.minZ() - width,
                box.maxX() + width, box.maxY(), box.maxZ() + width);
    }

    static double distanceToFootprint(BoundingBox box, int x, int z) {
        return Math.hypot(x - Math.clamp(x, box.minX(), box.maxX()), z - Math.clamp(z, box.minZ(), box.maxZ()));
    }

    static List<BoundingBox> nearbyPieces(StructureManager structures, ChunkPos chunk, PiecesContainer own) {
        return structures.startsForStructure(chunk, structure -> true).stream()
                .flatMap(start -> start.getPieces().stream())
                .filter(piece -> !own.pieces().contains(piece))
                .map(StructurePiece::getBoundingBox).toList();
    }

    /** Blend back to the original ground across the apron, keeping the surface material and river channels. */
    static void skirt(WorldGenLevel level, BoundingBox box, BoundingBox chunkBox, boolean submerged, int seaLevel,
            int sink, List<BoundingBox> nearby) {
        skirt(level, box, chunkBox, submerged, seaLevel, sink, nearby, SKIRT);
    }

    /** As above, across an apron {@code width} blocks wide (Atlantis: a long, shallow fall into its crater). */
    static void skirt(WorldGenLevel level, BoundingBox box, BoundingBox chunkBox, boolean submerged, int seaLevel,
            int sink, List<BoundingBox> nearby, int width) {
        final int SKIRT = width;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int base = box.minY() + sink;
        int x0 = Math.max(box.minX() - SKIRT, chunkBox.minX()), x1 = Math.min(box.maxX() + SKIRT, chunkBox.maxX());
        int z0 = Math.max(box.minZ() - SKIRT, chunkBox.minZ()), z1 = Math.min(box.maxZ() + SKIRT, chunkBox.maxZ());
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double d = distanceToFootprint(box, x, z);
                if (d == 0 || d >= SKIRT) continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                int ceiling = (level.getMaxBuildHeight() - 1);
                boolean overlapsGround = false;
                for (BoundingBox other : nearby) {
                    if (!other.intersects(x, z, x, z) || other.maxY() < base - FOUNDATION_DEPTH) continue;
                    if (other.minY() <= base + SKIRT) {
                        overlapsGround = true;
                        break;
                    }
                    ceiling = Math.min(ceiling, other.minY() - 1);
                }
                if (overlapsGround) continue;
                top = Math.min(top, ceiling);
                int ground = top;
                int bottom = Math.max(level.getMinBuildHeight(), base - FOUNDATION_DEPTH);
                while (ground > bottom && !isGround(level.getBlockState(pos.set(x, ground, z)))) ground--;
                BlockState surface = level.getBlockState(pos.set(x, ground, z));
                if (!isGround(surface) || !submerged && !level.getFluidState(pos.above()).isEmpty()) continue;

                double t = (d - 1) / (SKIRT - 1);
                double blend = t * t * (3 - 2 * t);
                int target = (int) Math.round(base + (ground - base) * blend);
                if (target == ground) {
                    if (submerged && SKIRT > VaelSiteStructure.SKIRT) plantSeabed(level, x, ground, z, seaLevel);
                    continue;
                }
                List<BlockState> plants = submerged ? List.of() : plantsOn(level, x, ground, z);
                if (ground > target) {
                    for (int y = top; y > target; y--) {
                        BlockState fill = cleared(submerged, y, seaLevel);
                        if (level.getBlockState(pos.set(x, y, z)) != fill) level.setBlock(pos, fill, 2);
                    }
                } else {
                    BlockState fill = level.getBlockState(pos.set(x, ground - 1, z));
                    if (!isGround(fill)) fill = Blocks.DIRT.defaultBlockState();
                    for (int y = ground; y < target; y++) level.setBlock(pos.set(x, y, z), fill, 2);
                }
                level.setBlock(pos.set(x, target, z), surface, 2);
                if (!plants.isEmpty()) replant(level, x, ground, target, z, plants);
                syncWorldgenFloor(level, x, z, target);
                if (submerged && SKIRT > VaelSiteStructure.SKIRT) plantSeabed(level, x, target, z, seaLevel);
            }
        }
    }

    private static final BlockState[] CORAL_PLANTS = {
            Blocks.TUBE_CORAL.defaultBlockState(), Blocks.BRAIN_CORAL.defaultBlockState(),
            Blocks.BUBBLE_CORAL.defaultBlockState(), Blocks.FIRE_CORAL.defaultBlockState(),
            Blocks.HORN_CORAL.defaultBlockState(), Blocks.TUBE_CORAL_FAN.defaultBlockState(),
            Blocks.BRAIN_CORAL_FAN.defaultBlockState(), Blocks.HORN_CORAL_FAN.defaultBlockState()};

    /** The long apron round a deep site keeps no natural features, which would find the ground's old
     *  height: it is planted here instead, on the graded seabed, from the column's own hash. */
    private static void plantSeabed(WorldGenLevel level, int x, int ground, int z, int seaLevel) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, ground + 1, z);
        if (!level.getBlockState(pos).is(Blocks.WATER) || ground + 2 >= seaLevel) return;
        long h = net.minecraft.util.Mth.getSeed(x, ground, z);
        int roll = (int) Math.floorMod(h >> 16, 1000L);
        if (roll < 90) {
            level.setBlock(pos, Blocks.SEAGRASS.defaultBlockState(), 2);
        } else if (roll < 115) {
            int height = 2 + (int) Math.floorMod(h >> 32, 9L);
            for (int k = 0; k < height && ground + 2 + k < seaLevel; k++) {
                level.setBlock(pos.set(x, ground + 1 + k, z), k == height - 1 || ground + 3 + k >= seaLevel
                        ? Blocks.KELP.defaultBlockState() : Blocks.KELP_PLANT.defaultBlockState(), 2);
            }
        } else if (roll < 125) {
            level.setBlock(pos, Blocks.SEA_PICKLE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SeaPickleBlock.PICKLES, 1 + (int) Math.floorMod(h >> 40, 4L)), 2);
        } else if (roll < 145) {
            level.setBlock(pos, CORAL_PLANTS[(int) Math.floorMod(h >> 24, (long) CORAL_PLANTS.length)], 2);
        } else if (roll < 150) {
            level.setBlock(pos.set(x, ground, z), Blocks.BRAIN_CORAL_BLOCK.defaultBlockState(), 2);
        }
    }

    /** Features later in generation find the seabed through the world-generation heightmap, which a
     *  chunk only keeps in step with its final heightmaps: after the skirt moves the ground, set it to
     *  the new ground, or reefs and kelp are placed at the old height, floating over the lowered seabed. */
    private static void syncWorldgenFloor(WorldGenLevel level, int x, int z, int ground) {
        var chunk = level.getChunk(x >> 4, z >> 4);
        if (!chunk.hasPrimedHeightmap(Heightmap.Types.OCEAN_FLOOR_WG)) return;
        Heightmap map = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        int lx = x & 15, lz = z & 15;
        int first = map.getFirstAvailable(lx, lz);
        if (first - 1 > ground) {
            map.update(lx, first - 1, lz, Blocks.AIR.defaultBlockState());     // scans down to the new ground
        } else if (first <= ground) {
            map.update(lx, ground, lz, level.getBlockState(new BlockPos(x, ground, z)));
        }
    }

    /** Trees near a cut can lose their trunk or crown when a neighbouring chunk places the structure. */
    public static boolean touchesClearing(StructureManager structures, ChunkPos chunk, BlockPos origin) {
        for (var start : structures.startsForStructure(chunk, structure ->
                structure instanceof VaelSiteStructure site && !site.submerged() || structure instanceof VaelMillRuinStructure)) {
            for (var piece : start.getPieces()) {
                BoundingBox box = piece.getBoundingBox();
                if (Math.abs(origin.getY() - box.minY()) <= 48
                        && distanceToFootprint(box, origin.getX(), origin.getZ()) <= SKIRT) return true;
            }
        }
        return false;
    }

    /** Solid terrain: not air, plants, leaves, logs or fluid. */
    static boolean isGround(BlockState state) {
        return !state.isAir() && !state.canBeReplaced() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
                && !state.is(dev.agartha.world.VegetationGround.CUSTOM_TREE_BLOCKS)
                && state.getFluidState().isEmpty() && fillsItsCell(state);
    }

    /** A flower is not replaceable, but it is no ground either: counted as such, its column would be graded
     *  one block too low, with the plant in the hole. */
    private static boolean fillsItsCell(BlockState state) {
        if (state.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) || state.is(Blocks.POWDER_SNOW)) return true;
        if (state.getBlock() instanceof net.minecraft.world.level.block.BushBlock) return false;
        var shape = state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return !shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) >= 0.8
                && shape.min(net.minecraft.core.Direction.Axis.X) <= 0 && shape.max(net.minecraft.core.Direction.Axis.X) >= 1
                && shape.min(net.minecraft.core.Direction.Axis.Z) <= 0 && shape.max(net.minecraft.core.Direction.Axis.Z) >= 1;
    }

    /** The small plants on a column's ground, bottom up; none under a tree or anything else. */
    private static List<BlockState> plantsOn(WorldGenLevel level, int x, int ground, int z) {
        List<BlockState> plants = new java.util.ArrayList<>(2);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = ground + 1; y <= ground + 3; y++) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (state.isAir()) return plants;
            if (!(state.getBlock() instanceof net.minecraft.world.level.block.BushBlock) || state.hasBlockEntity()
                    || !state.getFluidState().isEmpty()) return List.of();
            plants.add(state);
        }
        return List.of();
    }

    /** Sets a column's plants on its new ground. */
    private static void replant(WorldGenLevel level, int x, int from, int to, int z, List<BlockState> plants) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = to + 1; y <= from + plants.size(); y++) level.setBlock(pos.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        for (int i = 0; i < plants.size(); i++) {
            if (level.getBlockState(pos.set(x, to + 1 + i, z)).isAir()) level.setBlock(pos, plants.get(i), 2);
        }
        dev.agartha.world.VegetationGround.clearUnsupported(level, x, z, to + 1, to + plants.size());
    }

    /** Fills the air, water and plants under a grounded site down to solid ground. */
    static void foundation(WorldGenLevel level, BoundingBox box, BoundingBox chunkBox) {
        foundation(level, box, chunkBox, Blocks.DIRT.defaultBlockState());
    }

    static void foundation(WorldGenLevel level, BoundingBox box, BoundingBox chunkBox, BlockState fill) {
        foundation(level, box, chunkBox, fill, FOUNDATION_DEPTH);
    }

    static void foundation(WorldGenLevel level, BoundingBox box, BoundingBox chunkBox, BlockState fill, int depth) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                for (int y = box.minY() - 1; y >= box.minY() - depth; y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (isGround(state)) break;
                    level.setBlock(pos, fill, 2);
                }
            }
        }
    }

    static boolean inAny(List<BoundingBox> boxes, BlockPos pos) {
        for (BoundingBox box : boxes) if (box.isInside(pos)) return true;
        return false;
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.VAEL_SITE.get();
    }
}
