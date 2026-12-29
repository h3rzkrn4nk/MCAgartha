package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.world.structure.PendulumBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Draws the High Archive's pendulum, its chain, weight and lightning rod, each link in the light of its own height. */
public final class PendulumRenderer implements BlockEntityRenderer<PendulumBlock.Pivot> {
    private static final BlockState LINK = Blocks.CHAIN.defaultBlockState(), WEIGHT = Blocks.WAXED_CUT_COPPER.defaultBlockState(),
            ROD = Blocks.LIGHTNING_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN);
    private final BlockRenderDispatcher blocks;

    public PendulumRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(PendulumBlock.Pivot pivot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = pivot.getLevel();
        pose.pushPose();
        pose.translate(0.5, 1, 0.5); // it hangs from the block above
        if (pivot.getBlockState().getValue(PendulumBlock.AXIS) == Direction.Axis.Z) pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.mulPose(Axis.ZP.rotation(pivot.angle(partialTick)));
        pose.translate(0, 0.5, 0); // the parts are drawn round their centres
        for (int i = 0; i < PendulumBlock.LINKS + 2; i++) {
            pose.translate(0, -1, 0);
            MillPartRenderer.draw(blocks, i < PendulumBlock.LINKS ? LINK : i == PendulumBlock.LINKS ? WEIGHT : ROD, pose, buffers,
                    level == null ? light : LevelRenderer.getLightColor(level, pivot.getBlockPos().below(i)));
        }
        pose.popPose();
    }

    /**
     * The game lists what it draws off screen only once the section it stands in has been seen, and from the hall
     * below the top link never is.
     */
    public static void keepDrawn(PendulumBlock.Pivot pivot) {
        Minecraft.getInstance().levelRenderer.updateGlobalBlockEntities(List.of(), List.of(pivot));
    }

    public static void forget(PendulumBlock.Pivot pivot) {
        Minecraft.getInstance().levelRenderer.updateGlobalBlockEntities(List.of(pivot), List.of());
    }

    /** From the hall below, the block itself is far outside the view. */
    @Override
    public boolean shouldRenderOffScreen(PendulumBlock.Pivot pivot) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(PendulumBlock.Pivot pivot) {
        return new AABB(pivot.getBlockPos()).inflate(3, 0, 3).expandTowards(0, -PendulumBlock.LINKS - 2, 0);
    }
}
