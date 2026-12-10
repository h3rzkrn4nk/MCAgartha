package dev.agartha.client.entity;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.Color;
import dev.agartha.Agartha;
import dev.agartha.npc.VaelNpc;
import dev.agartha.registry.AgarthaEntities;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import javax.annotation.Nullable;

/**
 * Renderers for the phase 5 creatures and mounts. All are GeckoLib models under
 * {@code geo/entity/} (see {@code dev/generators/generate_phase5_placeholders.py});
 * the Vril Steed is the spirit deer model with its own texture, scaled up to carry a rider.
 */
public final class AgarthaEntityRenderers {
    private AgarthaEntityRenderers() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(AgarthaEntityRenderers::registerRenderers);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SkiffBubbleRenderer::submit);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        GuardianIronGolemRenderer.register(event);
        event.registerEntityRenderer(AgarthaEntities.SPIRIT_DEER.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<>(id("creature/spirit_deer")), id("textures/entity/creature/spirit_deer_glow.png"),
                1.0F, 0.5F));
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<>(id("creature/hollowed")), id("textures/entity/creature/hollowed_glow.png"),
                0.9375F, 0.5F));
        event.registerEntityRenderer(AgarthaEntities.VRIL_STEED.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<dev.agartha.entity.VrilSteed>(id("creature/vril_steed"))
                        .withAltModel(id("creature/spirit_deer"))
                        .withAltAnimations(id("creature/spirit_deer")),
                id("textures/entity/creature/vril_steed_glow.png"), 1.6F, 0.8F));
        event.registerEntityRenderer(AgarthaEntities.SPIRIT_SKIFF.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<>(id("vehicle/spirit_skiff")), id("textures/entity/vehicle/spirit_skiff_glow.png"),
                1.0F, 0.8F));
        event.registerEntityRenderer(AgarthaEntities.VAEL_NPC.get(), context -> new Renderer<>(context, new NpcModel(),
                null, 0.9375F, 0.5F));
    }

    private static final class NpcModel extends DefaultedEntityGeoModel<VaelNpc> {
        NpcModel() {
            super(id("npc/humanoid"));
        }

        @Override
        public ResourceLocation getTextureResource(VaelNpc npc) {
            ResourceLocation texture = npc.texture();
            return texture == null ? VaelNpc.DEFAULT_TEXTURE : texture;
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    /** A GeckoLib model with an optional full-bright {@code _glow} layer and a scale. */
    static final class Renderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
        Renderer(EntityRendererProvider.Context context, DefaultedEntityGeoModel<T> model, @Nullable ResourceLocation glow,
                float scale, float shadow) {
            super(context, model);
            if (glow != null) addRenderLayer(new GeoRenderLayer<T>(this) {
                @Override
                public void render(com.mojang.blaze3d.vertex.PoseStack pose, T entity,
                        software.bernie.geckolib.cache.object.BakedGeoModel baked, RenderType type,
                        MultiBufferSource buffers, com.mojang.blaze3d.vertex.VertexConsumer buffer,
                        float partialTick, int light, int overlay) {
                    RenderType emissive = RenderType.eyes(glow);
                    getRenderer().reRender(baked, pose, buffers, entity, emissive, buffers.getBuffer(emissive),
                            partialTick, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay,
                            getRenderColor(entity, partialTick, light).argbInt());
                }
            });
            if (scale != 1.0F) withScale(scale);
            this.shadowRadius = shadow * scale;
        }

        /** Keep the non-living Skiff model aligned with its interpolated boat heading. */
        @Override
        protected void applyRotations(T entity, com.mojang.blaze3d.vertex.PoseStack pose,
                float ageInTicks, float bodyYaw, float partialTick, float nativeScale) {
            // GeckoLib 4 supplies body yaw only for LivingEntity. Boats carry their
            // heading on Entity, so use that heading for the Skiff's visible hull.
            if (entity instanceof dev.agartha.entity.SpiritSkiff) {
                bodyYaw = net.minecraft.util.Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
            }
            super.applyRotations(entity, pose, ageInTicks, bodyYaw, partialTick, nativeScale);
        }

        /** A spirit deer passing through blocks while it leads is drawn see-through. */
        @Override
        public RenderType getRenderType(T entity, ResourceLocation texture, MultiBufferSource bufferSource, float partialTick) {
            if (entity instanceof dev.agartha.entity.SpiritDeer deer && deer.isPhasing()) {
                return RenderType.entityTranslucent(texture);
            }
            return super.getRenderType(entity, texture, bufferSource, partialTick);
        }

        @Override
        public Color getRenderColor(T entity, float partialTick, int packedLight) {
            if (entity instanceof dev.agartha.entity.SpiritDeer deer && deer.isPhasing()) {
                return Color.ofRGBA(255, 255, 255, 112);
            }
            if (entity instanceof dev.agartha.entity.VrilSteed steed && steed.form() != 0) {
                return steed.form() == 1 ? Color.ofRGBA(255, 200, 144, 255) : Color.ofRGBA(144, 240, 216, 255);
            }
            return super.getRenderColor(entity, partialTick, packedLight);
        }

    }
}
