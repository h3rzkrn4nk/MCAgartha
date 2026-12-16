package dev.agartha.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jspecify.annotations.Nullable;

/**
 * Deals a fresh lever puzzle to each placed copy of a template (the Sun Temple's hall of hands).
 * The template holds a grid of floor levers in rows ({@code lever_rows}, template z), a marker
 * block two under each lever (raw iron: the key), and a mural of markers (raw copper) on the wall
 * at template z {@code mural_z}, one column per lever and one line per row from {@code mural_y} up
 * (the lowest line for the nearest row). Each lever's answer is one bit, drawn from the piece's
 * world position, the world seed and the lever's template column and row, so the lever, its key
 * and its mural tile agree in whatever chunk each is placed. A sun on the mural (and raw gold under
 * the lever) means up; the night (and plain stone) means down. About a third of the levers start
 * the wrong way.
 */
public final class LeverPuzzleProcessor extends StructureProcessor {
    public static final MapCodec<LeverPuzzleProcessor> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.listOf().fieldOf("lever_rows").forGetter(p -> p.rows),
            Codec.INT.fieldOf("mural_z").forGetter(p -> p.muralZ),
            Codec.INT.fieldOf("mural_y").forGetter(p -> p.muralY),
            BlockState.CODEC.fieldOf("mural_on").forGetter(p -> p.muralOn),
            BlockState.CODEC.fieldOf("mural_off").forGetter(p -> p.muralOff),
            BlockState.CODEC.fieldOf("key_off").forGetter(p -> p.keyOff)
    ).apply(i, LeverPuzzleProcessor::new));

    public static final BlockState KEY_MARKER = Blocks.RAW_IRON_BLOCK.defaultBlockState();
    public static final BlockState MURAL_MARKER = Blocks.RAW_COPPER_BLOCK.defaultBlockState();

    private final List<Integer> rows;
    private final int muralZ, muralY;
    private final BlockState muralOn, muralOff, keyOff;

    public LeverPuzzleProcessor(List<Integer> rows, int muralZ, int muralY, BlockState muralOn, BlockState muralOff,
            BlockState keyOff) {
        this.rows = List.copyOf(rows);
        this.muralZ = muralZ;
        this.muralY = muralY;
        this.muralOn = muralOn;
        this.muralOff = muralOff;
        this.keyOff = keyOff;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return AgarthaStructures.LEVER_PUZZLE.get();
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference,
            StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo current,
            StructurePlaceSettings settings) {
        BlockPos local = original.pos();
        BlockState state = current.state();
        long seed = level instanceof WorldGenLevel world ? world.getSeed() : 0L;
        if (state.is(Blocks.RAW_IRON_BLOCK)) {
            int row = rows.indexOf(local.getZ());
            if (row < 0) return current;
            return new StructureTemplate.StructureBlockInfo(current.pos(),
                    up(seed, target, local.getX(), row) ? Blocks.RAW_GOLD_BLOCK.defaultBlockState() : keyOff, null);
        }
        if (state.is(Blocks.RAW_COPPER_BLOCK) && local.getZ() == muralZ) {
            int row = local.getY() - muralY;
            if (row < 0 || row >= rows.size()) return current;
            return new StructureTemplate.StructureBlockInfo(current.pos(),
                    up(seed, target, local.getX(), row) ? muralOn : muralOff, null);
        }
        if (state.getBlock() instanceof LeverBlock && state.getValue(LeverBlock.FACE) == AttachFace.FLOOR) {
            int row = rows.indexOf(local.getZ());
            if (row < 0) return current;
            boolean answer = up(seed, target, local.getX(), row);
            boolean wrong = Math.floorMod(mix(seed, target, local.getX(), row, 0x5EED), 3) == 0;
            return new StructureTemplate.StructureBlockInfo(current.pos(),
                    state.setValue(LeverBlock.POWERED, answer != wrong), current.nbt());
        }
        return current;
    }

    /** The lever at template column {@code x} in row {@code row} belongs up. */
    public static boolean up(long seed, BlockPos piece, int x, int row) {
        return (mix(seed, piece, x, row, 0) & 1L) == 1L;
    }

    private static long mix(long seed, BlockPos piece, int x, int row, long salt) {
        long h = seed ^ piece.asLong() * 0x9E3779B97F4A7C15L ^ (x * 0xC2B2AE3D27D4EB4FL) ^ (row * 0x165667B19E3779F9L) ^ salt;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }
}
