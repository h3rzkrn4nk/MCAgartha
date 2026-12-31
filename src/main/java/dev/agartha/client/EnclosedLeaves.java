package dev.agartha.client;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

/**
 * Agartha's leaves draw nothing where leaves or solid blocks cover all six sides. The crowns of its great trees are so thick
 * that nearly half of their leaves lie inside; what shows through the gaps of the outer ones is their own far side.
 */
final class EnclosedLeaves extends DelegateBlockStateModel {
    private static final Object NOTHING = new Object();

    private EnclosedLeaves(BlockStateModel leaves) {
        super(leaves);
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        event.getBakingResult().blockStateModels().replaceAll((state, model) -> state.getBlock() instanceof LeavesBlock
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(Agartha.MOD_ID) ? new EnclosedLeaves(model) : model);
    }

    private static boolean enclosed(BlockAndTintGetter level, BlockPos pos) {
        var side = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            BlockState next = level.getBlockState(side.setWithOffset(pos, direction));
            if (!(next.getBlock() instanceof LeavesBlock) && !next.isSolidRender()) return false;
        }
        return true;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        if (!enclosed(level, pos)) delegate.collectParts(level, pos, state, random, parts);
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return enclosed(level, pos) ? NOTHING : delegate.createGeometryKey(level, pos, state, random);
    }
}
