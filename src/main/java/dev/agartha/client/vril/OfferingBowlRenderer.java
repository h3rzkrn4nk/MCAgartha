package dev.agartha.client.vril;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.vril.OfferingBowlBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * Draws the offering lying in an Offering Bowl: the actual item, flat in the bowl like an item
 * on a campfire, turned a little per bowl so neighbouring bowls don't look identical.
 */
public final class OfferingBowlRenderer implements BlockEntityRenderer<OfferingBowlBlockEntity> {
    private final ItemRenderer items;

    public OfferingBowlRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(OfferingBowlBlockEntity bowl, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int packedLight, int packedOverlay) {
        if (bowl.offering().isEmpty()) return;
        int seed = (int) bowl.getBlockPos().asLong();
        pose.pushPose();
        // Lying flat on the bowl's floor (1 px up), inside its 4 px rim.
        pose.translate(0.5F, 1.6F / 16F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(Math.floorMod(seed * 37, 360)));
        pose.mulPose(Axis.XP.rotationDegrees(90F));
        pose.scale(0.4F, 0.4F, 0.4F);
        items.renderStatic(bowl.offering(), ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY,
                pose, buffers, bowl.getLevel(), seed);
        pose.popPose();
    }
}
