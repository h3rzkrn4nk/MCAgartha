package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.mill.MillGrindstoneBlock;
import dev.agartha.mill.MillPower;
import dev.agartha.registry.AgarthaMills;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws a mill's turning shafts, and the stone of its grindstone with what lies in the trough. */
public final class MillPartRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    /** The stone is this much smaller in the trough than as a block of its own. */
    private static final float STONE_SIZE = 0.8F;
    /**
     * A grindstone's axle ends at the inner sides of its bearings. Running through them, its ends and sides would lie in
     * the same planes as theirs and flicker.
     */
    private static final float AXLE_LENGTH = 12 / 16F;
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public MillPartRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
        items = context.getItemRenderer();
    }

    @Override
    public void render(T part, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState block = part.getBlockState();
        boolean turning = block.getValue(MillPower.TURNING);
        // A still shaft is part of the chunk; only its turning is drawn here.
        MillGrindstoneBlock.Entity grindstone = part instanceof MillGrindstoneBlock.Entity stone ? stone : null;
        if (!turning && grindstone == null) return;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        Direction.Axis axis = block.getValue(BlockStateProperties.AXIS);
        if (grindstone != null) {
            pose.pushPose();
            pose.mulPose(MillTurning.lying(axis));
            lay(grindstone, MillGrindstoneBlock.Entity.INPUT, pose, buffers, light, 1);
            lay(grindstone, MillGrindstoneBlock.Entity.OUTPUT, pose, buffers, light, -1);
            pose.popPose();
        }
        pose.mulPose(MillTurning.shaft(axis, turning ? MillTurning.angle(partialTick) : 0));
        pose.pushPose();
        if (grindstone != null) pose.scale(AXLE_LENGTH, 1, 1);
        draw(blocks, AgarthaMills.MILL_SHAFT.get().defaultBlockState(), pose, buffers, light);
        pose.popPose();
        if (grindstone != null) {
            pose.scale(STONE_SIZE, STONE_SIZE, STONE_SIZE);
            draw(blocks, AgarthaMills.MILLSTONE.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X), pose, buffers, light);
        }
        pose.popPose();
    }

    /** Draws a block's model centred on the pose, whatever the block's own render shape. */
    static void draw(BlockRenderDispatcher blocks, BlockState state, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(-0.5, -0.5, -0.5);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), state, blocks.getBlockModel(state),
                1F, 1F, 1F, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }

    /** Shows a stack above its rim ({@code out} 1 or -1), facing out and slightly up, clear of the spinning stone. */
    private void lay(MillGrindstoneBlock.Entity grindstone, int slot, PoseStack pose, MultiBufferSource buffers, int light, int out) {
        ItemStack stack = grindstone.getItem(slot);
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(0, -0.05, out * (stack.getItem() instanceof BlockItem ? 0.56F : 0.49F));
        if (out < 0) pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.XP.rotationDegrees(-12));
        pose.scale(0.65F, 0.65F, 0.65F);
        items.renderStatic(stack, ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffers, grindstone.getLevel(), slot);
        pose.popPose();
    }
}
