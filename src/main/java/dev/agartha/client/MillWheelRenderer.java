package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.mill.MillPower;
import dev.agartha.world.structure.MillWheel;
import dev.agartha.world.structure.MillWheelBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** Draws a mill's waterwheel round its axle, turning while the water drives it. */
public final class MillWheelRenderer implements BlockEntityRenderer<MillWheelBlock.Axle> {
    private final BlockRenderDispatcher blocks;

    public MillWheelRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(MillWheelBlock.Axle axle, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(
                Direction.EAST.toYRot() - axle.getBlockState().getValue(MillWheelBlock.FACING).toYRot()));
        if (axle.getBlockState().getValue(MillPower.TURNING) && axle.getLevel() != null) {
            pose.mulPose(Axis.XP.rotationDegrees(MillPower.angle(axle.getLevel().getGameTime(), partialTick)));
        }
        for (MillWheel.Part part : MillWheel.parts()) {
            pose.pushPose();
            pose.translate(part.offset().getX(), part.offset().getY(), part.offset().getZ());
            MillPartRenderer.draw(blocks, part.state(), pose, buffers, light);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(MillWheelBlock.Axle axle) {
        boolean eastWest = axle.getBlockState().getValue(MillWheelBlock.FACING).getAxis() == Direction.Axis.X;
        return new AABB(axle.getBlockPos()).inflate(eastWest ? 0 : 5, 5, eastWest ? 5 : 0);
    }
}
