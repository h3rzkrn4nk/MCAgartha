package dev.agartha.client.entity;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.ItemArmorGeoLayer;
import com.geckolib.renderer.layer.builtin.ItemInHandGeoLayer;
import com.geckolib.renderer.layer.builtin.TextureLayerGeoLayer;
import dev.agartha.Agartha;
import dev.agartha.entity.Hollowed;
import dev.agartha.npc.VaelNpc;
import dev.agartha.registry.AgarthaEntities;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Renderers for the phase 5 creatures and mounts. All are GeckoLib models under
 * {@code geckolib/models/entity/} (see {@code dev/generators/generate_phase5_placeholders.py});
 * the Vril Steed is the spirit deer model with its own texture, scaled up to carry a rider.
 */
public final class AgarthaEntityRenderers {
    private AgarthaEntityRenderers() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(AgarthaEntityRenderers::registerRenderers);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SkiffBubbleRenderer::submit);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SkyShadowRenderer::submit);
        // From behind, step far enough back to see what you are riding.
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent.class, event -> {
                    var player = net.minecraft.client.Minecraft.getInstance().player;
                    if (player != null && player.getVehicle() instanceof dev.agartha.entity.SkyWhale) {
                        event.setDistance(75F);
                    }
                });
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        GuardianIronGolemRenderer.register(event);
        event.registerEntityRenderer(AgarthaEntities.SPIRIT_DEER.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<>(id("creature/spirit_deer")), id("textures/entity/creature/spirit_deer_glow.png"),
                1.0F, 0.5F));
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED.get(), AgarthaEntityRenderers::hollowed);
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED_ARCHER.get(), context -> holding(context,
                new Renderer<>(context,
                        new DefaultedEntityGeoModel<dev.agartha.entity.HollowedArcher>(id("creature/hollowed_archer"))
                                .withAltAnimations(id("creature/hollowed")),
                        id("textures/entity/creature/hollowed_archer_glow.png"), 0.9375F, 0.5F)));
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED_CASTER.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<dev.agartha.entity.HollowedCaster>(id("creature/hollowed_caster"))
                        .withAltModel(id("creature/hollowed"))
                        .withAltAnimations(id("creature/hollowed")),
                id("textures/entity/creature/hollowed_caster_glow.png"), 0.9375F, 0.5F));
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED_CREEPER.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<>(id("creature/hollowed_creeper")),
                id("textures/entity/creature/hollowed_creeper_glow.png"), 1.0F, 0.5F));
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED_DROWNED.get(), context -> armored(context,
                new Renderer<>(context,
                        new DefaultedEntityGeoModel<dev.agartha.entity.HollowedDrowned>(id("creature/hollowed_drowned"))
                                .withAltModel(id("creature/hollowed"))
                                .withAltAnimations(id("creature/hollowed")),
                        id("textures/entity/creature/hollowed_glow.png"), 0.9375F, 0.5F)));
        event.registerEntityRenderer(AgarthaEntities.SKY_WHALE.get(), AgarthaEntityRenderers::whale);
        // Nothing to see but its shadow (SkyShadowRenderer).
        event.registerEntityRenderer(AgarthaEntities.SHADOW_FISH.get(),
                net.minecraft.client.renderer.entity.NoopRenderer::new);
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

    /** The plain Hollowed: one of several skins, with whatever weapon and armor it carries. */
    private static <R extends LivingEntityRenderState & GeoRenderState> Renderer<Hollowed, R> hollowed(
            EntityRendererProvider.Context context) {
        return armored(context, new Renderer<>(context, new HollowedModel(),
                id("textures/entity/creature/hollowed_glow.png"), 0.9375F, 0.5F));
    }

    /** Draws what a Hollowed holds and wears. */
    private static <T extends Hollowed, R extends LivingEntityRenderState & GeoRenderState> Renderer<T, R> armored(
            EntityRendererProvider.Context context, Renderer<T, R> renderer) {
        holding(context, renderer);
        renderer.withRenderLayer(new ItemArmorGeoLayer<T, Void, R>(renderer, context) {
            @Override
            protected List<RenderData> getRelevantBones(RenderPassInfo<R> renderPassInfo) {
                return List.of(RenderData.head("head"), RenderData.body("body"),
                        RenderData.rightArm("right_arm"), RenderData.leftArm("left_arm"),
                        RenderData.rightLeg("right_leg"), RenderData.leftLeg("left_leg"),
                        RenderData.rightFoot("right_leg"), RenderData.leftFoot("left_leg"));
            }
        });
        return renderer;
    }

    private static <T extends Hollowed, R extends LivingEntityRenderState & GeoRenderState> Renderer<T, R> holding(
            EntityRendererProvider.Context context, Renderer<T, R> renderer) {
        renderer.withRenderLayer(new ItemInHandGeoLayer<T, Void, R>(context, renderer, "RightHandItem", "LeftHandItem"));
        return renderer;
    }

    private static final DataTicket<Integer> HOLLOWED_SKIN = DataTicket.create("agartha_hollowed_skin", Integer.class);

    private static final class HollowedModel extends DefaultedEntityGeoModel<Hollowed> {
        HollowedModel() {
            super(id("creature/hollowed"));
        }

        @Override
        public void addAdditionalStateData(Hollowed hollowed, Object relatedObject, GeoRenderState renderState) {
            super.addAdditionalStateData(hollowed, relatedObject, renderState);
            renderState.addGeckolibData(HOLLOWED_SKIN, hollowed.variant());
        }

        /** Variant 0 is the original skin; the glow layer is shared, every skin's eyes being alike. */
        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            int variant = renderState.getOrDefaultGeckolibData(HOLLOWED_SKIN, 0);
            return variant == 0 ? super.getTextureResource(renderState)
                    : id("textures/entity/creature/hollowed_" + variant + ".png");
        }
    }

    private static <R extends LivingEntityRenderState & GeoRenderState> Renderer<dev.agartha.entity.SkyWhale, R> whale(
            EntityRendererProvider.Context context) {
        return new Renderer<dev.agartha.entity.SkyWhale, R>(context, new WhaleModel(),
                id("textures/entity/creature/sky_whale_glow.png"), 6.0F, 2.0F) {
            // The body and fins reach far past the hitbox.
            @Override
            protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(dev.agartha.entity.SkyWhale whale) {
                return whale.getBoundingBox().inflate(75, 30, 75);
            }
        };
    }

    private static final DataTicket<Boolean> HARNESSED = DataTicket.create("agartha_harnessed", Boolean.class);

    private static final class WhaleModel extends DefaultedEntityGeoModel<dev.agartha.entity.SkyWhale> {
        WhaleModel() {
            super(id("creature/sky_whale"));
        }

        @Override
        public void addAdditionalStateData(dev.agartha.entity.SkyWhale whale, Object relatedObject,
                GeoRenderState renderState) {
            super.addAdditionalStateData(whale, relatedObject, renderState);
            renderState.addGeckolibData(HARNESSED, whale.harnessed());
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return renderState.getOrDefaultGeckolibData(HARNESSED, false)
                    ? id("textures/entity/creature/sky_whale_harnessed.png") : super.getTextureResource(renderState);
        }
    }

    /** A Vael NPC wears the skin its profile names (synced on the entity). */
    private static final DataTicket<Identifier> NPC_TEXTURE = DataTicket.create("agartha_npc_texture", Identifier.class);

    private static final class NpcModel extends DefaultedEntityGeoModel<VaelNpc> {
        NpcModel() {
            super(id("npc/humanoid"));
        }

        @Override
        public void addAdditionalStateData(VaelNpc npc, Object relatedObject, GeoRenderState renderState) {
            super.addAdditionalStateData(npc, relatedObject, renderState);
            renderState.addGeckolibData(NPC_TEXTURE, npc.texture());
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return renderState.getOrDefaultGeckolibData(NPC_TEXTURE, VaelNpc.DEFAULT_TEXTURE);
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    /** A GeckoLib model with an optional full-bright {@code _glow} layer and a scale. */
    static class Renderer<T extends Entity & GeoAnimatable, R extends EntityRenderState & GeoRenderState>
            extends GeoEntityRenderer<T, R> {
        Renderer(EntityRendererProvider.Context context, DefaultedEntityGeoModel<T> model, @Nullable Identifier glow,
                float scale, float shadow) {
            super(context, model);
            if (glow != null) withRenderLayer(new TextureLayerGeoLayer<>(this, glow, RenderTypes::eyes));
            if (scale != 1.0F) withScale(scale);
            this.shadowRadius = shadow * scale;
        }

        /** A spirit deer passing through blocks while it leads is drawn see-through. */
        private static final DataTicket<Boolean> PHASING = DataTicket.create("agartha_phasing", Boolean.class);

        @Override
        public void captureDefaultRenderState(T entity, Void relatedObject, R renderState, float partialTick) {
            super.captureDefaultRenderState(entity, relatedObject, renderState, partialTick);
            renderState.addGeckolibData(PHASING, entity instanceof dev.agartha.entity.SpiritDeer deer && deer.isPhasing());
        }

        @Override
        public net.minecraft.client.renderer.rendertype.RenderType getRenderType(R renderState, Identifier texture) {
            if (renderState.getOrDefaultGeckolibData(PHASING, false)) {
                return net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(texture);
            }
            return super.getRenderType(renderState, texture);
        }

        @Override
        public int getRenderColor(T entity, Void relatedObject, float partialTick) {
            int color = super.getRenderColor(entity, relatedObject, partialTick);
            if (entity instanceof dev.agartha.entity.SpiritDeer deer && deer.isPhasing()) {
                return (color & 0x00FFFFFF) | 0x70000000;
            }
            // The Binding's Steed forms: the cat amber, the serpent sea-green.
            if (entity instanceof dev.agartha.entity.VrilSteed steed && steed.form() != 0) {
                int tint = steed.form() == 1 ? 0xFFFFC890 : 0xFF90F0D8;
                return net.minecraft.util.ARGB.multiply(color, tint);
            }
            return color;
        }

        /**
         * GeckoLib turns a non-living entity (the Skiff) by its yaw of the last tick, so it turns
         * in 20 steps a second; interpolate between ticks like the vanilla boat renderer.
         */
        @Override
        protected float calculateYRot(T entity, float headYaw, float partialTick) {
            if (!(entity instanceof net.minecraft.world.entity.LivingEntity) && entity.getVehicle() == null) {
                return entity.getYRot(partialTick);
            }
            return super.calculateYRot(entity, headYaw, partialTick);
        }
    }
}
