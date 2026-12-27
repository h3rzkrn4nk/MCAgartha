package dev.agartha.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.item.DivingGear;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Loaded only on clients with Curios. Diving gear in its Curios slot looks as it does when worn: under water only, and not under armor. */
public final class DivingGearRenderer implements ICurioRenderer {
    private final EquipmentSlot slot;
    private @Nullable HumanoidModel<HumanoidRenderState> model;

    private DivingGearRenderer(EquipmentSlot slot) {
        this.slot = slot;
    }

    public static void register() {
        DivingGear.pieces().forEach((type, piece) -> ICurioRenderer.register(piece.get(), () -> new DivingGearRenderer(type.getSlot())));
    }

    @Override public <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void render(
            ItemStack stack, SlotContext context, PoseStack poses, SubmitNodeCollector nodes, int light,
            S state, RenderLayerParent<S, M> parent, EntityRendererProvider.Context provider, float yaw, float pitch) {
        if (!context.entity().isUnderWater()) return;
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty() || !(state instanceof HumanoidRenderState human) || !armor(human).isEmpty()) return;
        if (model == null) {
            model = ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, provider.getModelSet(), part -> new HumanoidModel<HumanoidRenderState>(part)).get(slot);
        }
        provider.getEquipmentRenderer().renderLayers(
                slot == EquipmentSlot.LEGS ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID,
                equippable.assetId().get(), model, human, stack, poses, nodes, light, state.outlineColor);
    }

    private ItemStack armor(HumanoidRenderState state) {
        return switch (slot) {
            case HEAD -> state.headEquipment;
            case CHEST -> state.chestEquipment;
            case LEGS -> state.legsEquipment;
            default -> state.feetEquipment;
        };
    }
}
