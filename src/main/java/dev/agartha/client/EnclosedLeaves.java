package dev.agartha.client;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Agartha's leaves draw nothing where leaves or solid blocks cover all six sides. The crowns of its great trees are so thick
 * that nearly half of their leaves lie inside; what shows through the gaps of the outer ones is their own far side.
 */
final class EnclosedLeaves extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> ENCLOSED = new ModelProperty<>();
    private static final ModelData NOTHING = ModelData.builder().with(ENCLOSED, true).build();

    private EnclosedLeaves(BakedModel leaves) {
        super(leaves);
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        for (var block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof LeavesBlock) || !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Agartha.MOD_ID)) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                // Several states can share a location: wrap it once.
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                        (location, model) -> model instanceof EnclosedLeaves ? model : new EnclosedLeaves(model));
            }
        }
    }

    private static boolean enclosed(BlockAndTintGetter level, BlockPos pos) {
        var side = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            BlockState next = level.getBlockState(side.setWithOffset(pos, direction));
            if (!(next.getBlock() instanceof LeavesBlock) && !next.isSolidRender(level, side)) return false;
        }
        return true;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return enclosed(level, pos) ? NOTHING : super.getModelData(level, pos, state, data);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        return data.has(ENCLOSED) ? List.of() : super.getQuads(state, side, random, data, layer);
    }
}
