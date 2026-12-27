package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The winged Vael chestplate's wings, and those of the sets made from it (dev.agartha.item.VaelSet) (26.1's equipment/vael_winged.json "wings" layer): the
 * elytra model in the Vael wings texture, its glowing twin when enchanted
 * ({@link VaelGearLook#enchantedTexture}). Unlike vanilla's elytra layer this never shows the
 * player's cape or elytra skin, as the 26.1 layer did not opt into the player texture.
 */
public final class VaelWingsLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/equipment/wings/vael_wings.png");

    private final ElytraModel<T> wings;

    public VaelWingsLayer(RenderLayerParent<T, M> parent, EntityModelSet models) {
        super(parent);
        this.wings = new ElytraModel<>(models.bakeLayer(ModelLayers.ELYTRA));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack stack = entity.getItemBySlot(EquipmentSlot.CHEST);
        ResourceLocation texture;
        if (stack.is(AgarthaItems.VAEL_WINGED_CHESTPLATE.get())) {
            ResourceLocation enchanted = VaelGearLook.enchantedTexture(stack.isEnchanted(), TEXTURE);
            texture = enchanted != null ? enchanted : TEXTURE;
        } else {
            texture = stack.getItem() instanceof dev.agartha.item.VaelSet.Piece piece ? piece.wings() : null;
        }
        if (texture == null) return;
        // As vanilla's ElytraLayer places and animates its wings.
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 0.125F);
        getParentModel().copyPropertiesTo(wings);
        wings.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        VertexConsumer consumer = ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(texture), stack.hasFoil());
        wings.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** Where vanilla adds its elytra layer: players, armour stands and humanoid mobs. */
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        EntityModelSet models = event.getEntityModels();
        for (PlayerSkin.Model skin : event.getSkins()) add(event.getSkin(skin), models);
        for (EntityType<?> type : event.getEntityTypes()) {
            EntityRenderer<?> renderer = event.getRenderer(type);
            if (renderer instanceof HumanoidMobRenderer<?, ?> || renderer instanceof ArmorStandRenderer) add(renderer, models);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(EntityRenderer<?> renderer, EntityModelSet models) {
        if (renderer instanceof LivingEntityRenderer living) living.addLayer(new VaelWingsLayer<>(living, models));
    }
}
