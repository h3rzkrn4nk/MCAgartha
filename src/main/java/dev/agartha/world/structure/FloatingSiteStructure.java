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
            Codec.intRange(0, 128).optionalFieldOf("min_gap", 8).forGetter(s -> s.minGap)
    ).apply(i, FloatingSiteStructure::new));

    /** Ground samples along each side of the footprint. */
    private static final int SAMPLES = 5;

    private final Holder<StructureTemplatePool> startPool;
    private final int hover;
    private final int minGap;
    /** Places the template low, only to learn where it lies once rotated; it is raised afterwards. */
    private final JigsawStructure jigsaw;

    public FloatingSiteStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int hover,
            int minGap) {
        super(settings);
        this.startPool = startPool;
        this.hover = hover;
        this.minGap = minGap;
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
        return Optional.of(new GenerationStub(ground, Either.right(builder)));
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
