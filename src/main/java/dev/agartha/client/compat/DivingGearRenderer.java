package dev.agartha.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.item.DivingGear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Loaded only on clients with Curios. Diving gear in its Curios slot looks as it does when worn: under water only, and not under armor. */
public final class DivingGearRenderer implements ICurioRenderer {
    private final EquipmentSlot slot;
    private HumanoidModel<LivingEntity> model;

    private DivingGearRenderer(EquipmentSlot slot) {
        this.slot = slot;
    }

    public static void register() {
        DivingGear.pieces().forEach((type, piece) -> CuriosRendererRegistry.register(piece.get(), () -> new DivingGearRenderer(type.getSlot())));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext context,
            PoseStack poses, RenderLayerParent<T, M> parent, MultiBufferSource buffers, int light, float limbSwing,
            float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(parent.getModel() instanceof HumanoidModel body) || !(stack.getItem() instanceof ArmorItem armor)
                || !context.entity().isUnderWater() || !context.entity().getItemBySlot(slot).isEmpty()) return;
        boolean legs = slot == EquipmentSlot.LEGS;
        if (model == null) {
            model = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(legs ? ModelLayers.PLAYER_INNER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR));
        }
        body.copyPropertiesTo(model);
        model.setAllVisible(false);
        model.head.visible = model.hat.visible = slot == EquipmentSlot.HEAD;
        model.body.visible = slot == EquipmentSlot.CHEST || legs;
        model.leftArm.visible = model.rightArm.visible = slot == EquipmentSlot.CHEST;
        model.leftLeg.visible = model.rightLeg.visible = slot == EquipmentSlot.FEET || legs;
        for (var layer : armor.getMaterial().value().layers()) {
            model.renderToBuffer(poses, buffers.getBuffer(RenderType.armorCutoutNoCull(armor.getArmorTexture(stack, context.entity(), slot, layer, legs))), light, OverlayTexture.NO_OVERLAY);
        }
    }
}
