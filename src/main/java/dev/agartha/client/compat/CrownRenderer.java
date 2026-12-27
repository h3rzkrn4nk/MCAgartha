package dev.agartha.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Loaded only on clients with Curios. The same open crown mesh is used in hand and on the head. */
public final class CrownRenderer implements ICurioRenderer {
    public static void register() {
        ICurioRenderer.register(AgarthaItems.HOLLOW_CROWN.get(), CrownRenderer::new);
    }

    @Override public <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void render(
            ItemStack stack, SlotContext slot, PoseStack poses, SubmitNodeCollector nodes, int light,
            S state, RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, float yaw, float pitch) {
        if (!(parent.getModel() instanceof HeadedModel head) || state.isInvisible) return;
        var item = new ItemStackRenderState();
        context.getItemModelResolver().updateForLiving(item, stack, ItemDisplayContext.HEAD, slot.entity());
        poses.pushPose();
        parent.getModel().root().translateAndRotate(poses);
        head.translateToHead(poses);
        CustomHeadLayer.translateToHead(poses, CustomHeadLayer.Transforms.DEFAULT);
        item.submit(poses, nodes, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poses.popPose();
    }
}
