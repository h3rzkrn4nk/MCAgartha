package dev.agartha.world.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.ConstantHeight;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;

/**
 * A template hung in the sky (the Seeker Observatory). Its bottom sits {@code hover} blocks above
 * the highest ground under it, lower if the build height asks for that, and it is not placed where
 * fewer than {@code min_gap} blocks of air would be left. The biome is read from the ground below,
 * not from the height it floats at.
 */
public final class FloatingSiteStructure extends Structure {
    public static final MapCodec<FloatingSiteStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
            Codec.intRange(0, 128).optionalFieldOf("hover", 24).forGetter(s -> s.hover),
            Codec.intRange(0, 128).optionalFieldOf("min_gap", 8).forGetter(s -> s.minGap),
            Codec.BOOL.optionalFieldOf("archive_lift", false).forGetter(s -> s.archiveLift),
            Codec.STRING.optionalFieldOf("lift_label", "High Archive").forGetter(s -> s.liftLabel),
            Codec.intRange(0, 15).optionalFieldOf("underglow", 0).forGetter(s -> s.underglow)
    ).apply(i, FloatingSiteStructure::new));

    /** Columns between the underglow's light blocks. */
    public static final int UNDERGLOW_STEP = 4;

    /** Ground samples along each side of the footprint. */
    private static final int SAMPLES = 5;

    private final Holder<StructureTemplatePool> startPool;
    private final int hover;
    private final int minGap;
    private final boolean archiveLift;
    private final String liftLabel;
    /** Light level of the invisible light blocks set on the ground under the site, softening its shadow (0: none). */
    private final int underglow;
    /** Places the template low, only to learn where it lies once rotated; it is raised afterwards. */
    private final JigsawStructure jigsaw;

    public FloatingSiteStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int hover,
            int minGap, boolean archiveLift, String liftLabel, int underglow) {
        super(settings);
        this.startPool = startPool;
        this.hover = hover;
        this.minGap = minGap;
        this.archiveLift = archiveLift;
        this.liftLabel = liftLabel;
        this.underglow = underglow;
        this.jigsaw = new JigsawStructure(settings, startPool, 1, ConstantHeight.of(VerticalAnchor.absolute(1)), false);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Optional<GenerationStub> low = jigsaw.findGenerationPoint(context);
        if (low.isEmpty()) return Optional.empty();
        StructurePiecesBuilder builder = low.get().getPiecesBuilder();
        BoundingBox box = builder.getBoundingBox();
        int x = box.getCenter().getX(), z = box.getCenter().getZ();
        BlockPos ground = new BlockPos(x, height(context, x, z), z);
        // Checked before the footprint is sampled, which is the costlier part.
        if (!context.validBiome().test(context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                QuartPos.fromBlock(ground.getY()), QuartPos.fromBlock(z), context.randomState().sampler()))) {
            return Optional.empty();
        }
        int highest = ground.getY();
        for (int i = 0; i < SAMPLES; i++) {
            for (int j = 0; j < SAMPLES; j++) {
                highest = Math.max(highest, height(context, box.minX() + (box.getXSpan() - 1) * i / (SAMPLES - 1),
                        box.minZ() + (box.getZSpan() - 1) * j / (SAMPLES - 1)));
            }
        }
        int ceiling = context.heightAccessor().getMaxBuildHeight() - box.getYSpan() + 1;
        int bottom = Math.min(highest + hover, ceiling);
        if (bottom < highest + minGap) return Optional.empty();
        builder.offsetPiecesVertically(bottom - box.minY());
        if (archiveLift) {
            var lift = ArchiveLiftPiece.findSite(context, builder.getBoundingBox(), liftLabel);
            if (lift == null) return Optional.empty();
            builder.addPiece(lift);
        }
        return Optional.of(new GenerationStub(ground, Either.right(builder)));
    }

    /** The underglow: on a grid under the site's footprint, an invisible light block on the first
     *  surface below it (ground, treetops or snow; not water), so the ground under it isn't left dark. */
    @Override
    public void afterPlace(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.StructureManager structures,
            net.minecraft.world.level.chunk.ChunkGenerator generator, net.minecraft.util.RandomSource random, BoundingBox chunkBox,
            ChunkPos chunk, net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer pieces) {
        if (underglow <= 0 || pieces.pieces().isEmpty()) return;
        BoundingBox site = pieces.pieces().getFirst().getBoundingBox();
        var light = net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, underglow);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(site.minX(), chunkBox.minX()); x <= Math.min(site.maxX(), chunkBox.maxX()); x++) {
            if (Math.floorMod(x, UNDERGLOW_STEP) != 0) continue;
            for (int z = Math.max(site.minZ(), chunkBox.minZ()); z <= Math.min(site.maxZ(), chunkBox.maxZ()); z++) {
                if (Math.floorMod(z, UNDERGLOW_STEP) != 0) continue;
                int y = site.minY() - 1;
                pos.set(x, y, z);
                while (y > level.getMinBuildHeight() && level.getBlockState(pos).isAir()) pos.setY(--y);
                if (y <= level.getMinBuildHeight() || !level.getFluidState(pos).isEmpty()) continue;
                pos.setY(y + 1);
                if (pos.getY() < site.minY() && level.getBlockState(pos).isAir()) level.setBlock(pos, light, 2);
            }
        }
    }

    private static int height(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
                context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.FLOATING_SITE.get();
    }
}
