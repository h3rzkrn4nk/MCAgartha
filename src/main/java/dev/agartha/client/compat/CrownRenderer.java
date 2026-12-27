package dev.agartha.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Loaded only on clients with Curios. The same open crown mesh is used in hand and on the head. */
public final class CrownRenderer implements ICurioRenderer {
    public static void register() {
        CuriosRendererRegistry.register(AgarthaItems.HOLLOW_CROWN.get(), CrownRenderer::new);
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slot,
            PoseStack poses, RenderLayerParent<T, M> parent, MultiBufferSource buffers, int light, float limbSwing,
            float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        LivingEntity entity = slot.entity();
        if (!(parent.getModel() instanceof HeadedModel head) || entity.isInvisible()) return;
        poses.pushPose();
        head.getHead().translateAndRotate(poses);
        CustomHeadLayer.translateToHead(poses, false);
        Minecraft.getInstance().getItemRenderer().renderStatic(entity, stack, ItemDisplayContext.HEAD, false, poses,
                buffers, entity.level(), light, OverlayTexture.NO_OVERLAY, entity.getId());
        poses.popPose();
    }
}
