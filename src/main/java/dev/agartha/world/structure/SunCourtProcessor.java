package dev.agartha.world.structure;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.world.puzzle.SunOpticBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Rebuilds the mirror court around the template's lenses, sundial, rack and great door. */
public final class SunCourtProcessor extends StructureProcessor {
    public static final MapCodec<SunCourtProcessor> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BlockState.CODEC.fieldOf("pillar").forGetter(processor -> processor.pillar)
    ).apply(instance, SunCourtProcessor::new));

    private static final int CENTER_X = 39;
    private static final int FLOOR = 6;
    private static final int BEAM = 8;
    private static final int FRONT = 48;
    private static final int MIDDLE = 52;
    private static final int REAR = 56;
    private final BlockState pillar;

    public SunCourtProcessor(BlockState pillar) {
        this.pillar = pillar;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return AgarthaStructures.SUN_COURT.get();
    }

    @Override
    public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos position,
            BlockPos reference, List<StructureTemplate.StructureBlockInfo> original,
            List<StructureTemplate.StructureBlockInfo> processed, StructurePlaceSettings settings) {
        long seed = level instanceof WorldGenLevel world ? world.getSeed() : level.getLevel().getSeed();
        SunCourtLayout.Court court = SunCourtLayout.court(seed, position);
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        // Clear air where each side's light runs north from its last mirror to the door.
        for (int side : new int[]{-1, 1}) {
            for (int z = FRONT - 3; z < FRONT; z++) blocks.put(SunCourtLayout.socket(side, 2, z), Blocks.AIR.defaultBlockState());
        }
        for (BlockPos socket : SunCourtLayout.sockets()) {
            blocks.put(socket.atY(FLOOR), AgarthaBlocks.VAEL_CARVED_STONE.get().defaultBlockState());
            blocks.put(socket.atY(BEAM - 1), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        }
        for (BlockPos shade : court.shades()) {
            for (int y = FLOOR; y <= BEAM; y++) blocks.put(shade.atY(y), pillar);
            blocks.put(shade.above(), Blocks.GOLD_BLOCK.defaultBlockState());
        }
        court.mirrors().forEach((pos, facing) -> blocks.put(pos,
                AgarthaBlocks.SUN_TEMPLE_MIRROR.get().defaultBlockState().setValue(SunOpticBlock.FACING, facing)));

        var result = new ArrayList<StructureTemplate.StructureBlockInfo>(processed.size());
        for (int i = 0; i < original.size(); i++) {
            BlockPos local = original.get(i).pos();
            if (!inCourt(local) && !blocks.containsKey(local)) result.add(processed.get(i));
        }
        blocks.forEach((local, state) -> {
            BlockPos world = StructureTemplate.calculateRelativePosition(settings, local).offset(position);
            if (settings.getBoundingBox() == null || settings.getBoundingBox().isInside(world)) {
                result.add(new StructureTemplate.StructureBlockInfo(world, state, null));
            }
        });
        return result;
    }

    private static boolean inCourt(BlockPos pos) {
        return pos.getX() >= CENTER_X - 24 && pos.getX() <= CENTER_X + 24
                && pos.getZ() >= FRONT && pos.getZ() <= REAR && pos.getY() >= FLOOR && pos.getY() <= BEAM + 1
                && (pos.getX() != CENTER_X || pos.getZ() != MIDDLE);
    }

    public static SunCourtLayout.Court court(long seed, BlockPos origin) {
        return SunCourtLayout.court(seed, origin);
    }
}
