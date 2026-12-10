package dev.agartha.world.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.world.Leylines;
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
 *       leyline under the centre, away from the nodes (Wayfarer camps, between two nodes).</li>
 * </ul>
 *
 * The template's bottom layer replaces the surface block ({@code sink} layers lower for a sunken
 * site), and the structure's terrain adaptation fills or clears around it.
 *
 * <p>A large site ({@code grounded: true}, the Jungle Temple) is wider than one height sample can
 * speak for. Its ground is read under the template's actual outline, its bottom layer sits at the
 * lowest ground found (cut into the slope where the ground is higher), and {@link #afterPlace} fills
 * any dip left between the samples, so no part of it hangs in the air.
 *
 * <p>Nothing is left on top of a site: it generates in the last decoration step, after trees and
 * plants, and everything above its bottom layer is cleared before the template is set again
 * ({@link #afterPlace}), so cells a template leaves empty become air.
 */
public final class VaelSiteStructure extends Structure {
    public enum LeylineRule implements net.minecraft.util.StringRepresentable {
        IGNORE("ignore"), AVOID("avoid"), AVOID_NODES("avoid_nodes"), ON_LINE("on_line");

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

    public static final MapCodec<VaelSiteStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
            Codec.intRange(1, 48).fieldOf("footprint").forGetter(s -> s.footprint),
            Codec.intRange(0, 16).optionalFieldOf("max_slope", 3).forGetter(s -> s.maxSlope),
            LeylineRule.CODEC.optionalFieldOf("leylines", LeylineRule.IGNORE).forGetter(s -> s.leylines),
            Codec.intRange(0, 32).optionalFieldOf("leyline_margin", 4).forGetter(s -> s.leylineMargin),
            Codec.intRange(0, 8).optionalFieldOf("sink", 0).forGetter(s -> s.sink),
            Codec.BOOL.optionalFieldOf("grounded", false).forGetter(s -> s.grounded)
    ).apply(i, VaelSiteStructure::new));

    private final Holder<StructureTemplatePool> startPool;
    /** The template's longest side: the start may extend this far in any rotation. */
    private final int footprint;
    private final int maxSlope;
    private final LeylineRule leylines;
    private final int leylineMargin;
    /** How many layers of the template lie below the surface layer (the Hollowed ruin is sunk 2). */
    private final int sink;
    private final boolean grounded;
    private final JigsawStructure jigsaw;

    /** Spacing of the ground samples under a grounded site's outline. */
    private static final int GROUND_STEP = 4;
    /** The deepest dip a grounded site's foundation fills. */
    private static final int FOUNDATION_DEPTH = 24;

    public VaelSiteStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int footprint,
            int maxSlope, LeylineRule leylines, int leylineMargin, int sink, boolean grounded) {
        super(settings);
        this.startPool = startPool;
        this.footprint = footprint;
        this.maxSlope = maxSlope;
        this.leylines = leylines;
        this.leylineMargin = leylineMargin;
        this.sink = sink;
        this.grounded = grounded;
        this.jigsaw = new JigsawStructure(settings, startPool, 1, ConstantHeight.of(VerticalAnchor.absolute(-sink)), false,
                Heightmap.Types.WORLD_SURFACE_WG);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        // The jigsaw starts at the chunk's corner; a rotated template reaches up to its longest
        // side from there in either direction.
        int x0 = chunk.getMinBlockX(), z0 = chunk.getMinBlockZ();
        if (!acceptable(context.chunkGenerator(), context.heightAccessor(), context.randomState(), context.seed(),
                x0, z0)) {
            return Optional.empty();
        }
        Optional<GenerationStub> stub = jigsaw.findGenerationPoint(context);
        return grounded ? stub.flatMap(s -> ground(context, s)) : stub;
    }

    /** Moves a grounded site's pieces down to the lowest ground under their outline, or refuses it. */
    private Optional<GenerationStub> ground(GenerationContext context, GenerationStub stub) {
        // The biome first: the samples below are far dearer, and most candidates are elsewhere.
        BlockPos at = stub.position();
        if (!context.validBiome().test(context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()),
                QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ()), context.randomState().sampler()))) {
            return Optional.empty();
        }
        StructurePiecesBuilder pieces = stub.getPiecesBuilder();
        BoundingBox box = pieces.getBoundingBox();
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        // Small shrine sites need every column checked; sparse samples can miss a steep edge.
        int step = footprint <= 13 ? 1 : GROUND_STEP;
        for (int x = box.minX(); ; x = Math.min(x + step, box.maxX())) {
            for (int z = box.minZ(); ; z = Math.min(z + step, box.maxZ())) {
                int surface = context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
                int floor = context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                        context.heightAccessor(), context.randomState());
                if (surface != floor) return Optional.empty();
                min = Math.min(min, surface);
                max = Math.max(max, surface);
                if (max - min > maxSlope) return Optional.empty();
                if (z == box.maxZ()) break;
            }
            if (x == box.maxX()) break;
        }
        // The surface height is the first free block: the bottom layer replaces the block under it.
        int drop = min - 1 - sink - box.minY();
        pieces.offsetPiecesVertically(drop);
        return Optional.of(new GenerationStub(at.above(drop), Either.right(pieces)));
    }

    /** The leyline rule first: it is arithmetic, while each terrain sample walks the noise. */
    private boolean acceptable(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, long seed,
            int x0, int z0) {
        // A grounded site reads its ground under its real outline instead, once that is known.
        return leylinesAllow(seed, x0, z0) && (grounded || groundFits(generator, heights, random, x0, z0));
    }

    private boolean leylinesAllow(long seed, int x0, int z0) {
        if (leylines == LeylineRule.IGNORE) return true;
        Leylines lines = Leylines.forSeed(seed);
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

    private boolean groundFits(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random,
            int x0, int z0) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        int[][] samples = {{0, 0}, {-footprint, -footprint}, {footprint, -footprint}, {-footprint, footprint},
                {footprint, footprint}};
        for (int[] s : samples) {
            int x = x0 + s[0], z = z0 + s[1];
            int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
            int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
            if (surface != floor) return false; // water (or another fluid) over the ground
            min = Math.min(min, surface);
            max = Math.max(max, surface);
            if (max - min > maxSlope) return false;
        }
        return true;
    }

    /** How far above a site's top its columns are cleared, enough for a tree's crown. */
    static final int CLEAR_ABOVE = 24;

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, PiecesContainer pieces) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        // What floats overhead was meant to be there: the clearing leaves it alone.
        List<BoundingBox> floating = structures.startsForStructure(chunk, s -> s instanceof FloatingSiteStructure || s instanceof TiledSiteStructure)
                .stream().flatMap(start -> start.getPieces().stream()).map(StructurePiece::getBoundingBox).toList();
        for (StructurePiece piece : pieces.pieces()) {
            BoundingBox box = piece.getBoundingBox();
            if (!box.intersects(chunkBox)) continue;
            int top = Math.min(level.getMaxBuildHeight(), box.maxY() + CLEAR_ABOVE);
            for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
                for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                    for (int y = box.minY() + 1; y <= top; y++) {
                        if (level.getBlockState(pos.set(x, y, z)).isAir() || inAny(floating, pos)) continue;
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            piece.postProcess(level, structures, generator, random, chunkBox, chunk,
                    new BlockPos(box.getCenter().getX(), box.minY(), box.getCenter().getZ()));
            if (grounded) {
                foundation(level, box, chunkBox);
                skirt(level, box, chunkBox);
            }
        }
    }

    /** How far out from a grounded site the ground is reshaped. */
    static final int SKIRT = 8;

    /** Levels the ground around a grounded site: a column {@code d} blocks out may stand at most
     *  {@code d} above or below the site's base, so the ground next to the walls is within a block
     *  of the floor and rises or falls one block per block from there. Higher ground is cut away
     *  (and what grew on it), lower ground filled with dirt; both keep their surface material. Each column is shaped
     *  by the chunk holding the nearest point of the site, so every column is done once and the
     *  writes stay within a block of that chunk.
     */
    private static void skirt(WorldGenLevel level, BoundingBox box, BoundingBox chunkBox) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int base = box.minY();
        for (int x = box.minX() - SKIRT; x <= box.maxX() + SKIRT; x++) {
            for (int z = box.minZ() - SKIRT; z <= box.maxZ() + SKIRT; z++) {
                int nx = Math.clamp(x, box.minX(), box.maxX()), nz = Math.clamp(z, box.minZ(), box.maxZ());
                int d = Math.max(Math.abs(x - nx), Math.abs(z - nz));
                if (d == 0 || nx < chunkBox.minX() || nx > chunkBox.maxX() || nz < chunkBox.minZ() || nz > chunkBox.maxZ()) continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                int ground = top;
                while (ground > base - FOUNDATION_DEPTH && !isGround(level.getBlockState(pos.set(x, ground, z)))) ground--;
                if (!level.getFluidState(pos.set(x, ground + 1, z)).isEmpty()) continue; // leave water alone
                BlockState surface = level.getBlockState(pos.set(x, ground, z));
                int high = base + d, low = base - d;
                if (ground > high) {
                    for (int y = top; y > high; y--) {
                        if (!level.getBlockState(pos.set(x, y, z)).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                    level.setBlock(pos.set(x, high, z), surface, 2);
                } else if (ground < low) {
                    for (int y = ground; y < low; y++) level.setBlock(pos.set(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
                    level.setBlock(pos.set(x, low, z), surface, 2);
                }
            }
        }
    }

    /** Solid terrain: not air, plants, leaves, logs or fluid. */
    private static boolean isGround(BlockState state) {
        return !state.isAir() && !state.canBeReplaced() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
                && state.getFluidState().isEmpty();
    }

    /** Fills the air, water and plants under a grounded site down to solid ground. */
    private static void foundation(WorldGenLevel level, BoundingBox box, BoundingBox chunkBox) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                for (int y = box.minY() - 1; y >= box.minY() - FOUNDATION_DEPTH; y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (!state.canBeReplaced() && !state.is(BlockTags.LEAVES)) break;
                    level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 2);
                }
            }
        }
    }

    private static boolean inAny(List<BoundingBox> boxes, BlockPos pos) {
        for (BoundingBox box : boxes) if (box.isInside(pos)) return true;
        return false;
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.VAEL_SITE.get();
    }
}
