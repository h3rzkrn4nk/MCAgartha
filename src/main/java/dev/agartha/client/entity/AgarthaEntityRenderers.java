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
import dev.agartha.entity.CorruptedCreatures;
import dev.agartha.entity.CorruptedCreatures.Marking;
import dev.agartha.entity.Hollowed;
import dev.agartha.entity.VrilSteed;
import dev.agartha.vril.RitualResults;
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
        CorruptedIllagerLayer.register(modBus);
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
        ArenaRenderers.register(event);
        DinosaurRenderer.register(event);
        WildlifeRenderer.register(event);
        event.registerEntityRenderer(AgarthaEntities.TUMBLEWEED.get(), TumbleweedRenderer::new);
        event.registerEntityRenderer(AgarthaEntities.HOLLOW_KING.get(), HollowKingRenderer::new);
        event.registerEntityRenderer(dev.agartha.registry.AgarthaWilds.CRYSTAL_COLOSSUS.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<dev.agartha.entity.CrystalColossus>(id("creature/crystal_colossus")),
                id("textures/entity/creature/crystal_colossus_glow.png"), 1.0F, 1.1F));
        event.registerEntityRenderer(AgarthaEntities.VAEL_GOLEM.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<dev.agartha.entity.VaelGolem>(id("creature/vael_golem")),
                id("textures/entity/creature/vael_golem_glow.png"), 1.0F, 0.9F));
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
        event.registerEntityRenderer(AgarthaEntities.DROWNED_WARDEN.get(), context -> armored(context,
                new Renderer<>(context,
                        new DefaultedEntityGeoModel<dev.agartha.entity.DrownedWarden>(id("creature/drowned_warden"))
                                .withAltModel(id("creature/hollowed"))
                                .withAltAnimations(id("creature/hollowed")),
                        id("textures/entity/creature/drowned_warden_glow.png"), 0.9375F, 0.5F)));
        event.registerEntityRenderer(AgarthaEntities.SKY_WHALE.get(), AgarthaEntityRenderers::whale);
        // Nothing to see but its shadow (SkyShadowRenderer).
        event.registerEntityRenderer(AgarthaEntities.SHADOW_FISH.get(),
                net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(AgarthaEntities.VRIL_STEED.get(), SteedRenderer::new);
        event.registerEntityRenderer(AgarthaEntities.SPIRIT_SKIFF.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<>(id("vehicle/spirit_skiff")), id("textures/entity/vehicle/spirit_skiff_glow.png"),
                1.0F, 0.8F));
        event.registerEntityRenderer(dev.agartha.registry.AgarthaSeafaring.VAEL_TIDEFARER.get(), AgarthaEntityRenderers::tidefarer);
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

    private static final DataTicket<Integer> STEED_FORM = DataTicket.create("agartha_steed_form", Integer.class);

    private static final class SteedModel extends DefaultedEntityGeoModel<VrilSteed> {
        private static final Identifier STAG = id("creature/vril_steed");
        private static final Identifier CAT = id("creature/vril_steed_cat");
        private static final Identifier SERPENT = id("creature/vril_steed_serpent");

        SteedModel() {
            super(STAG);
        }

        private static Identifier asset(int form) {
            return switch (form) {
                case RitualResults.CAT -> CAT;
                case RitualResults.SERPENT -> SERPENT;
                default -> STAG;
            };
        }

        @Override
        public Identifier getModelResource(GeoRenderState state) {
            return buildFormattedModelPath(asset(state.getOrDefaultGeckolibData(STEED_FORM, 0)));
        }

        @Override
        public Identifier getTextureResource(GeoRenderState state) {
            return buildFormattedTexturePath(asset(state.getOrDefaultGeckolibData(STEED_FORM, 0)));
        }

        @Override
        public Identifier getAnimationResource(VrilSteed steed) {
            return buildFormattedAnimationPath(asset(steed.form()));
        }
    }

    private static final class SteedRenderer<R extends LivingEntityRenderState & GeoRenderState>
            extends Renderer<VrilSteed, R> {
        SteedRenderer(EntityRendererProvider.Context context) {
            super(context, new SteedModel(), null, 1.6F, 0.6F);
            withRenderLayer(new TextureLayerGeoLayer<VrilSteed, Void, R>(this,
                    id("textures/entity/creature/vril_steed_glow.png"), RenderTypes::eyes) {
                @Override
                protected Identifier getTextureResource(R state) {
                    var path = SteedModel.asset(state.getOrDefaultGeckolibData(STEED_FORM, 0));
                    return id("textures/entity/" + path.getPath() + "_glow.png");
                }
            });
        }

        @Override
        public void captureDefaultRenderState(VrilSteed steed, Void context, R state, float partialTick) {
            state.addGeckolibData(STEED_FORM, steed.form());
            super.captureDefaultRenderState(steed, context, state, partialTick);
        }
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

    private static <R extends LivingEntityRenderState & GeoRenderState> Renderer<dev.agartha.entity.VaelTidefarer, R> tidefarer(
            EntityRendererProvider.Context context) {
        return new Renderer<dev.agartha.entity.VaelTidefarer, R>(context, new DefaultedEntityGeoModel<>(id("vehicle/vael_tidefarer")),
                id("textures/entity/vehicle/vael_tidefarer_glow.png"), 1.0F, 1.6F) {
            // Bowsprit and mast reach far past the hitbox.
            @Override
            protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(dev.agartha.entity.VaelTidefarer ship) {
                return ship.getBoundingBox().inflate(3, 6, 3);
            }
        };
    }

    private static <R extends LivingEntityRenderState & GeoRenderState> Renderer<dev.agartha.entity.SkyWhale, R> whale(
            EntityRendererProvider.Context context) {
        var blocks = context.getBlockModelResolver();
        return new Renderer<dev.agartha.entity.SkyWhale, R>(context, new WhaleModel(),
                id("textures/entity/creature/sky_whale_glow.png"), 6.0F, 2.0F) {
            // The body and fins reach far past the hitbox.
            @Override
            protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(dev.agartha.entity.SkyWhale whale) {
                return whale.getBoundingBox().inflate(75, 30, 75);
            }

            @Override
            public void captureDefaultRenderState(dev.agartha.entity.SkyWhale whale, Void relatedObject, R renderState,
                    float partialTick) {
                super.captureDefaultRenderState(whale, relatedObject, renderState, partialTick);
                renderState.addGeckolibData(DECK, whale.harnessed() ? deck(whale, renderState.lightCoords, partialTick) : java.util.List.of());
            }

            /** What is built on the deck, turned with the whale (see WhaleDeck for its frame). */
            @Override
            public void submit(R state, com.mojang.blaze3d.vertex.PoseStack poseStack,
                    net.minecraft.client.renderer.SubmitNodeCollector collector,
                    net.minecraft.client.renderer.state.level.CameraRenderState camera) {
                super.submit(state, poseStack, collector, camera);
                java.util.List<DeckBlock> cells = state.getOrDefaultGeckolibData(DECK, java.util.List.of());
                if (cells.isEmpty()) return;
                java.util.Map<net.minecraft.world.level.block.state.BlockState,
                        net.minecraft.client.renderer.block.BlockModelRenderState> models = new java.util.HashMap<>();
                poseStack.pushPose();
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-state.bodyRot));
                var entities = net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher();
                for (var cell : cells) {
                    poseStack.pushPose();
                    poseStack.translate(cell.pos().getX(), dev.agartha.entity.WhaleDeck.DECK_Y + cell.pos().getY(), cell.pos().getZ());
                    if (cell.entity() != null) entities.submit(cell.entity(), poseStack, collector, camera);
                    if (!cell.model()) {
                        poseStack.popPose();
                        continue;
                    }
                    var model = models.computeIfAbsent(cell.state(), blockState -> {
                        var made = new net.minecraft.client.renderer.block.BlockModelRenderState();
                        blocks.update(made, blockState, net.minecraft.client.renderer.entity.DisplayRenderer.BLOCK_DISPLAY_CONTEXT);
                        return made;
                    });
                    model.submit(poseStack, collector, state.lightCoords, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
                    poseStack.popPose();
                }
                poseStack.popPose();
            }
        };
    }

    private static final DataTicket<Boolean> HARNESSED = DataTicket.create("agartha_harnessed", Boolean.class);
    @SuppressWarnings("unchecked")
    private static final DataTicket<java.util.List<DeckBlock>> DECK = DataTicket.create(
            "agartha_whale_deck", (Class<java.util.List<DeckBlock>>) (Class<?>) java.util.List.class);

    /** A block of a whale's deck to draw: its model, what its block entity draws (a lid, a sign's text), or both. */
    private record DeckBlock(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state, boolean model,
            net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState entity) {}

    private static java.util.List<DeckBlock> deck(dev.agartha.entity.SkyWhale whale, int light, float partialTick) {
        java.util.List<DeckBlock> out = new java.util.ArrayList<>(whale.deck().size());
        for (var cell : whale.deck().cells()) {
            var entity = whale.deckEntities().get(cell.pos());
            var drawn = entity == null || STILL.contains(entity.getType()) ? null : drawn(entity, light, partialTick);
            out.add(new DeckBlock(cell.pos(), cell.state(), drawn == null || !WHOLE.contains(entity.getType()), drawn));
        }
        return out;
    }

    /** Block entities that draw all of their block. */
    private static final java.util.Set<net.minecraft.world.level.block.entity.BlockEntityType<?>> WHOLE = java.util.Set.of(
            net.minecraft.world.level.block.entity.BlockEntityType.CHEST, net.minecraft.world.level.block.entity.BlockEntityType.TRAPPED_CHEST,
            net.minecraft.world.level.block.entity.BlockEntityType.ENDER_CHEST, net.minecraft.world.level.block.entity.BlockEntityType.BED,
            net.minecraft.world.level.block.entity.BlockEntityType.SIGN, net.minecraft.world.level.block.entity.BlockEntityType.HANGING_SIGN,
            net.minecraft.world.level.block.entity.BlockEntityType.BANNER, net.minecraft.world.level.block.entity.BlockEntityType.SHULKER_BOX,
            net.minecraft.world.level.block.entity.BlockEntityType.SKULL, net.minecraft.world.level.block.entity.BlockEntityType.DECORATED_POT,
            net.minecraft.world.level.block.entity.BlockEntityType.COPPER_GOLEM_STATUE);
    /** Those whose block's own model already shows what they would draw. */
    private static final java.util.Set<net.minecraft.world.level.block.entity.BlockEntityType<?>> STILL = java.util.Set.of(
            net.minecraft.world.level.block.entity.BlockEntityType.BELL, net.minecraft.world.level.block.entity.BlockEntityType.ENCHANTING_TABLE);

    private static <E extends net.minecraft.world.level.block.entity.BlockEntity,
            S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState> S drawn(E entity, int light, float partialTick) {
        net.minecraft.client.renderer.blockentity.BlockEntityRenderer<E, S> renderer =
                net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null || !entity.getType().isValid(entity.getBlockState())) return null;
        S state = renderer.createRenderState();
        // As if the camera were beside it: it stands in its plot, far from where it is seen.
        renderer.extractRenderState(entity, state, partialTick, net.minecraft.world.phys.Vec3.atCenterOf(entity.getBlockPos()), null);
        state.lightCoords = light;
        return state;
    }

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

        private static final DataTicket<Marking> CORRUPTED = DataTicket.create("agartha_corrupted", Marking.class);

        /** Switch the single eye layer, so the healthy glow cannot shine through a darkened eye. */
        protected void animalLayer(String path) {
            var glow = id("textures/entity/" + path + "_glow.png");
            var primary = id("textures/entity/" + path + "_corrupted.png");
            var alternate = id("textures/entity/" + path + "_corrupted_alt.png");
            var elite = id("textures/entity/" + path + "_corrupted_elite.png");
            withRenderLayer(new TextureLayerGeoLayer<T, Void, R>(this, glow, RenderTypes::eyes) {
                @Override
                protected net.minecraft.client.renderer.rendertype.RenderType getRenderType(R state) {
                    return switch (state.getOrDefaultGeckolibData(CORRUPTED, Marking.NONE)) {
                        case NONE -> super.getRenderType(state);
                        case PRIMARY -> RenderTypes.entityTranslucentEmissive(primary);
                        case ALTERNATE -> RenderTypes.entityTranslucentEmissive(alternate);
                        case ELITE -> RenderTypes.entityTranslucentEmissive(elite);
                    };
                }
            });
        }

        /** A spirit deer passing through blocks while it leads is drawn see-through. */
        private static final DataTicket<Boolean> PHASING = DataTicket.create("agartha_phasing", Boolean.class);

        @Override
        public void captureDefaultRenderState(T entity, Void relatedObject, R renderState, float partialTick) {
            super.captureDefaultRenderState(entity, relatedObject, renderState, partialTick);
            renderState.addGeckolibData(CORRUPTED, CorruptedCreatures.marking(entity));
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
