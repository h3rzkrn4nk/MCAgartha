package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.entity.HollowKing;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

final class HollowKingRenderer extends MobRenderer<HollowKing, HollowKingModel> {
    private static final ResourceLocation ARMOR = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID,"textures/entity/boss/hollow_king.png");
    private static final ResourceLocation FIRE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID,"textures/entity/boss/hollow_king_glow.png");

    /** What the model animates from (26.1's render state). */
    static final class State {
        HollowKing.Action action = HollowKing.Action.WATCH;
        float elapsed, ageInTicks;
        /** His motion as drawn, one action run into the next; null for the plain action. */
        float[] motion;
    }

    private static final int OWN_LIGHT = 10;

    HollowKingRenderer(EntityRendererProvider.Context context) {
        super(context, new HollowKingModel(), .64F);
        addLayer(new RenderLayer<HollowKing, HollowKingModel>(this) {
            @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, HollowKing king,
                    float limbSwing, float limbSwingAmount, float partial, float age, float yaw, float pitch) {
                if (!king.isInvisible()) getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.eyes(FIRE)),
                        0xF000F0, LivingEntityRenderer.getOverlayCoords(king, 0F), -1);
            }
        });
    }

    /** His soul-fire lights his own plate, so he stands out from the unlit hall behind him. */
    @Override protected int getBlockLightLevel(HollowKing king, BlockPos pos) {
        return Math.max(OWN_LIGHT, super.getBlockLightLevel(king, pos));
    }

    @Override public ResourceLocation getTextureLocation(HollowKing king) { return ARMOR; }

    /** The whole body turns with the head: the model has no separate neck turn. */
    @Override protected void setupRotations(HollowKing king, PoseStack stack, float bob, float bodyRot, float partial,
            float scale) {
        super.setupRotations(king, stack, bob, PoseEase.turnWhole(king, partial), partial, scale);
    }
}
