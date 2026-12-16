package dev.agartha.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.util.SortedArraySet;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.SinglePieceStructure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * Minecraft's desert pyramid in Agartha: the vanilla building, kept clear of the Heart of the Sun and
 * of the sets it lists. With {@code magma} it is the Magma Monument, built in blackstone, magma and gilded
 * stone (see {@link MagmaPyramid}), and the buried sand of its treasure room becomes gravel.
 */
public final class PyramidStructure extends SinglePieceStructure {
    public static final MapCodec<PyramidStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.BOOL.optionalFieldOf("magma", false).forGetter(s -> s.magma),
            KeepClear.LIST.optionalFieldOf("avoid", List.of()).forGetter(s -> s.avoid)
    ).apply(i, PyramidStructure::new));

    private final boolean magma;
    private final List<KeepClear> avoid;

    public PyramidStructure(StructureSettings settings, boolean magma, List<KeepClear> avoid) {
        super((random, x, z) -> {
            DesertPyramidPiece piece = new DesertPyramidPiece(random, x, z);
            ((MagmaPyramid) piece).agartha$setMagma(magma);
            return piece;
        }, DesertPyramidPiece.WIDTH, DesertPyramidPiece.DEPTH, settings);
        this.magma = magma;
        this.avoid = avoid;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        if (TiledSiteStructure.claimed(context, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), DesertPyramidPiece.WIDTH + 16)) {
            return Optional.empty();
        }
        if (!avoid.isEmpty() && KeepClear.crowded(context, avoid)) return Optional.empty();
        // The biome first (as the caller would test it afterwards): the flatness samples below
        // are far dearer, and most candidates lie outside the desert or volcanic lands.
        Optional<GenerationStub> stub = super.findGenerationPoint(context);
        if (stub.isEmpty()) return stub;
        BlockPos at = stub.get().position();
        if (!context.validBiome().test(context.chunkGenerator().getBiomeSource().getNoiseBiome(
                net.minecraft.core.QuartPos.fromBlock(at.getX()), net.minecraft.core.QuartPos.fromBlock(at.getY()),
                net.minecraft.core.QuartPos.fromBlock(at.getZ()), context.randomState().sampler()))) {
            return Optional.empty();
        }
        return flat(context) ? stub : Optional.empty();
    }

    /** The most the ground may rise or fall under the pyramid: vanilla seats it on the lowest ground under it,
     *  which on Agartha's hills buried it in the slope. */
    static final int MAX_SLOPE = 5;

    /** Whether the ground under the pyramid (sampled every 5 blocks) is level enough. */
    private static boolean flat(GenerationContext context) {
        int x0 = context.chunkPos().getMinBlockX(), z0 = context.chunkPos().getMinBlockZ();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int dx = 0; dx < DesertPyramidPiece.WIDTH; dx += 5) {
            for (int dz = 0; dz < DesertPyramidPiece.DEPTH; dz += 5) {
                int y = context.chunkGenerator().getBaseHeight(x0 + dx, z0 + dz,
                        net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                low = Math.min(low, y);
                high = Math.max(high, y);
                if (high - low > MAX_SLOPE) return false;
            }
        }
        return true;
    }

    /** As vanilla: five to seven of the buried blocks (and one in the collapsed roof) can be brushed. */
    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, PiecesContainer pieces) {
        Set<BlockPos> buried = SortedArraySet.create(Vec3i::compareTo);
        for (StructurePiece piece : pieces.pieces()) {
            if (piece instanceof DesertPyramidPiece pyramid) {
                buried.addAll(pyramid.getPotentialSuspiciousSandWorldPositions());
                suspicious(chunkBox, level, pyramid.getRandomCollapsedRoofPos());
            }
        }
        ObjectArrayList<BlockPos> shuffled = new ObjectArrayList<>(buried.stream().toList());
        RandomSource positional = RandomSource.createThreadLocalInstance(level.getSeed()).forkPositional()
                .at(pieces.calculateBoundingBox().getCenter());
        Util.shuffle(shuffled, positional);
        int left = Math.min(buried.size(), positional.nextInt(5, 8));
        Block plain = magma ? Blocks.GRAVEL : Blocks.SAND;
        for (BlockPos pos : shuffled) {
            if (left > 0) {
                left--;
                suspicious(chunkBox, level, pos);
            } else if (chunkBox.isInside(pos)) {
                level.setBlock(pos, plain.defaultBlockState(), 2);
            }
        }
    }

    private void suspicious(BoundingBox chunkBox, WorldGenLevel level, BlockPos pos) {
        if (!chunkBox.isInside(pos)) return;
        level.setBlock(pos, (magma ? Blocks.SUSPICIOUS_GRAVEL : Blocks.SUSPICIOUS_SAND).defaultBlockState(), 2);
        level.getBlockEntity(pos, BlockEntityType.BRUSHABLE_BLOCK)
                .ifPresent(entity -> entity.setLootTable(BuiltInLootTables.DESERT_PYRAMID_ARCHAEOLOGY, pos.asLong()));
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.PYRAMID.get();
    }
}
