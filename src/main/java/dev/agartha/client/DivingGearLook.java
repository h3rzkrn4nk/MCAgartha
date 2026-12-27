package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.item.DivingGear;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** A player's diving suit shows only while they are under water. An armor stand always shows it. */
final class DivingGearLook implements IClientItemExtensions {
    private static final Model NOTHING = new Model(RenderType::entityCutoutNoCull) {
        @Override
        public void renderToBuffer(PoseStack poses, VertexConsumer consumer, int light, int overlay, int color) {
        }
    };

    static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new DivingGearLook(), DivingGear.pieces().values().stream().map(DeferredItem::get).toArray(Item[]::new));
    }

    @Override
    public Model getGenericArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
        return wearer instanceof Player && !wearer.isUnderWater() ? NOTHING : original;
    }
}
