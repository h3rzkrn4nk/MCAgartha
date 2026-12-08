package dev.agartha.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.world.Leylines;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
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
            Codec.intRange(0, 8).optionalFieldOf("sink", 0).forGetter(s -> s.sink)
    ).apply(i, VaelSiteStructure::new));

    private final Holder<StructureTemplatePool> startPool;
    /** The template's longest side: the start may extend this far in any rotation. */
    private final int footprint;
    private final int maxSlope;
    private final LeylineRule leylines;
    private final int leylineMargin;
    /** How many layers of the template lie below the surface layer (the Hollowed ruin is sunk 2). */
    private final int sink;
    private final JigsawStructure jigsaw;

    public VaelSiteStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int footprint,
            int maxSlope, LeylineRule leylines, int leylineMargin, int sink) {
        super(settings);
        this.startPool = startPool;
        this.footprint = footprint;
        this.maxSlope = maxSlope;
        this.leylines = leylines;
        this.leylineMargin = leylineMargin;
        this.sink = sink;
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
        return jigsaw.findGenerationPoint(context);
    }

    /** The leyline rule first: it is arithmetic, while each terrain sample walks the noise. */
    private boolean acceptable(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, long seed,
            int x0, int z0) {
        return leylinesAllow(seed, x0, z0) && groundFits(generator, heights, random, x0, z0);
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
            int top = Math.min(level.getMaxY(), box.maxY() + CLEAR_ABOVE);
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
