package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.world.structure.MillWheel;
import dev.agartha.world.structure.MillWheelBlock;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Turns the intact mill's waterwheel, with its shaft once one is attached. */
public final class MillWheelRenderer implements BlockEntityRenderer<MillWheelBlock.Axle> {
    private static final int TICKS_PER_TURN = 200;
    private final BlockRenderDispatcher blocks;

    public MillWheelRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(MillWheelBlock.Axle axle, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int packedLight, int packedOverlay) {
        List<MillWheel.Part> parts = axle.hasShaft()
                ? Stream.concat(MillWheel.parts().stream(), MillWheel.shaftParts().stream()).toList()
                : MillWheel.parts();
        long time = axle.getLevel() == null ? 0 : axle.getLevel().getGameTime();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(
                Direction.EAST.toYRot() - axle.getBlockState().getValue(MillWheelBlock.FACING).toYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(-(Math.floorMod(time, TICKS_PER_TURN) + partialTick) * 360F / TICKS_PER_TURN));
        pose.translate(-0.5, -0.5, -0.5);
        for (MillWheel.Part part : parts) {
            pose.pushPose();
            pose.translate(part.offset().getX(), part.offset().getY(), part.offset().getZ());
            blocks.renderSingleBlock(part.state(), pose, buffers, packedLight, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, RenderType.cutout());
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
