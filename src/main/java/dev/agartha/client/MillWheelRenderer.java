package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.world.structure.MillWheel;
import dev.agartha.world.structure.MillWheelBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class MillWheelRenderer implements BlockEntityRenderer<MillWheelBlock.Axle, MillWheelRenderer.State> {
    private static final int TICKS_PER_TURN = 200;
    private BlockStateModelSet models;
    private List<Wood> wheel = List.of();
    private List<Wood> wheelWithShaft = List.of();

    public MillWheelRenderer(BlockEntityRendererProvider.Context context) {}

    private record Wood(BlockPos offset, List<BlockStateModelPart> model) {}

    public static final class State extends BlockEntityRenderState {
        private List<Wood> parts = List.of();
        private float yaw;
        private float angle;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MillWheelBlock.Axle axle, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(axle, state, partialTick, camera, crumbling);
        BlockStateModelSet current = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (current != models) {
            var random = RandomSource.create(42L);
            wheelWithShaft = Stream.concat(MillWheel.parts().stream(), MillWheel.shaftParts().stream()).map(part -> {
                var baked = new ArrayList<BlockStateModelPart>();
                current.get(part.state()).collectParts(BlockAndTintGetter.EMPTY, part.offset(), part.state(), random, baked);
                return new Wood(part.offset(), List.copyOf(baked));
            }).toList();
            wheel = wheelWithShaft.subList(0, MillWheel.parts().size());
            models = current;
        }
        state.parts = axle.hasShaft() ? wheelWithShaft : wheel;
        state.yaw = Direction.EAST.toYRot() - axle.getBlockState().getValue(MillWheelBlock.FACING).toYRot();
        long time = axle.getLevel() == null ? 0 : axle.getLevel().getGameTime();
        state.angle = -(Math.floorMod(time, TICKS_PER_TURN) + partialTick) * 360F / TICKS_PER_TURN;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(state.yaw));
        pose.mulPose(Axis.XP.rotationDegrees(state.angle));
        pose.translate(-0.5, -0.5, -0.5);
        for (Wood part : state.parts) {
            pose.pushPose();
            pose.translate(part.offset().getX(), part.offset().getY(), part.offset().getZ());
            collector.submitBlockModel(pose, Sheets.cutoutBlockSheet(), part.model(), BlockModelRenderState.EMPTY_TINTS,
                    state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(MillWheelBlock.Axle axle) {
        boolean eastWest = axle.getBlockState().getValue(MillWheelBlock.FACING).getAxis() == Direction.Axis.X;
        int shaftReach = axle.hasShaft() ? 10 : 0;
        return new AABB(axle.getBlockPos()).inflate(eastWest ? shaftReach : 5, 5, eastWest ? 5 : shaftReach);
    }
}
