package dev.agartha.world.structure;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jspecify.annotations.Nullable;

/**
 * Lays the ground of the land under a site: every grass block of the template becomes the block the terrain
 * has on top in that column (snow, ice, podzol, terracotta), so the floor runs on into its surroundings.
 * A template is processed before any of its blocks are set. {@link VaelSiteStructure} sets each one twice, with
 * everything above the floor cleared in between: the second time the top is the ground laid the first time.
 */
public final class NaturalGroundProcessor extends StructureProcessor {
    public static final NaturalGroundProcessor INSTANCE = new NaturalGroundProcessor();
    public static final MapCodec<NaturalGroundProcessor> CODEC = MapCodec.unit(INSTANCE);
    /** How far under a column's top, through trees and plants, its ground is looked for. */
    private static final int REACH = 48;

    private NaturalGroundProcessor() {
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return AgarthaStructures.NATURAL_GROUND.get();
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference,
            StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo current,
            StructurePlaceSettings settings) {
        if (!current.state().is(Blocks.GRASS_BLOCK)) return current;
        BlockPos at = current.pos();
        // Another chunk sets the columns beyond this one's reach.
        if (settings.getBoundingBox() != null && !settings.getBoundingBox().isInside(at)) return current;
        if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) return current;
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()) - 1;
        var pos = new BlockPos.MutableBlockPos(at.getX(), top, at.getZ());
        for (int i = 0; i < REACH && pos.getY() > level.getMinY(); i++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) return current;
            if (state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)) continue;
            if (!VaelSiteStructure.isGround(state) || !state.isSolidRender()) continue;
            return new StructureTemplate.StructureBlockInfo(at, state, null);
        }
        return current;
    }
}
