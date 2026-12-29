package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.world.structure.PendulumBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws the High Archive's pendulum, its chain, weight and lightning rod, each link in the light of its own height. */
public final class PendulumRenderer implements BlockEntityRenderer<PendulumBlock.Pivot, PendulumRenderer.State> {
    private BlockStateModelSet models;
    private List<BlockStateModelPart> link = List.of(), weight = List.of(), rod = List.of();

    public PendulumRenderer(BlockEntityRendererProvider.Context context) {}

    public static final class State extends BlockEntityRenderState {
        private boolean alongZ;
        private float angle;
        /** For each link from the top, the weight and the rod. */
        private final int[] light = new int[PendulumBlock.LINKS + 2];
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PendulumBlock.Pivot pivot, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(pivot, state, partialTick, camera, crumbling);
        BlockStateModelSet current = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (current != models) {
            link = parts(current, Blocks.IRON_CHAIN.defaultBlockState());
            weight = parts(current, Blocks.WAXED_CUT_COPPER.defaultBlockState());
            rod = parts(current, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
            models = current;
        }
        var level = pivot.getLevel();
        state.alongZ = pivot.getBlockState().getValue(PendulumBlock.AXIS) == Direction.Axis.Z;
        state.angle = pivot.angle(partialTick);
        for (int i = 0; i < state.light.length; i++) {
            state.light[i] = level == null ? state.lightCoords : LevelRenderer.getLightCoords(level, pivot.getBlockPos().below(i));
        }
    }

    private static List<BlockStateModelPart> parts(BlockStateModelSet models, BlockState state) {
        var baked = new ArrayList<BlockStateModelPart>();
        models.get(state).collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, RandomSource.create(42L), baked);
        return List.copyOf(baked);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 1, 0.5); // it hangs from the block above
        if (state.alongZ) pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.mulPose(Axis.ZP.rotation(state.angle));
        pose.translate(-0.5, 0, -0.5);
        for (int i = 0; i < state.light.length; i++) {
            pose.translate(0, -1, 0);
            collector.submitBlockModel(pose, Sheets.cutoutBlockSheet(), i < PendulumBlock.LINKS ? link : i == PendulumBlock.LINKS ? weight : rod,
                    BlockModelRenderState.EMPTY_TINTS, state.light[i], OverlayTexture.NO_OVERLAY, 0);
        }
        pose.popPose();
    }

    /** From the hall below, the block itself is far outside the view. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(PendulumBlock.Pivot pivot) {
        return new AABB(pivot.getBlockPos()).inflate(3, 0, 3).expandTowards(0, -PendulumBlock.LINKS - 2, 0);
    }
}
