package dev.agartha.client.vril;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.vril.VrilBalance;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * Draws the offering lying in an Offering Bowl: the actual item, flat in the bowl like an item
 * on a campfire, turned a little per bowl so neighbouring bowls don't look identical. A bowl
 * holding several of its offering (up to five, before a shrine's first Kindling) shows each one,
 * fanned around the bowl's floor.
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
        float yaw = Math.floorMod(seed * 37, 360);
        int count = Math.clamp(bowl.offering().getCount(), 0, VrilBalance.MAX_OFFERING);
        for (int i = 0; i < count; i++) {
            pose.pushPose();
            // Lying flat on the bowl's floor (1 px up), inside its 4 px rim; each further item lies
            // a hair higher, so overlapping ones don't flicker.
            pose.translate(0.5F, (1.6F + i * 0.15F) / 16F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(yaw + i * 360F / count));
            if (count > 1) pose.translate(0F, 0F, 0.09F);
            pose.mulPose(Axis.XP.rotationDegrees(90F));
            float scale = count > 1 ? 0.3F : 0.4F;
            pose.scale(scale, scale, scale);
            items.renderStatic(bowl.offering(), ItemDisplayContext.FIXED, packedLight,
                    OverlayTexture.NO_OVERLAY, pose, buffers, bowl.getLevel(), seed);
            pose.popPose();
        }
    }
}
