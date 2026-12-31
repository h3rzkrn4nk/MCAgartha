package dev.agartha.client.entity;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;
import software.bernie.geckolib.renderer.layer.ItemArmorGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.Color;
import com.mojang.math.Axis;
import dev.agartha.Agartha;
import dev.agartha.entity.CorruptedCreatures;
import dev.agartha.entity.CorruptedCreatures.Marking;
import dev.agartha.entity.Hollowed;
import dev.agartha.entity.VrilSteed;
import dev.agartha.vril.RitualResults;
import dev.agartha.npc.VaelNpc;
import dev.agartha.registry.AgarthaEntities;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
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
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED_ARCHER.get(), context -> holding(new Renderer<>(context,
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
        event.registerEntityRenderer(AgarthaEntities.HOLLOWED_DROWNED.get(), context -> armored(new Renderer<>(context,
                new DefaultedEntityGeoModel<dev.agartha.entity.HollowedDrowned>(id("creature/hollowed_drowned"))
                        .withAltModel(id("creature/hollowed"))
                        .withAltAnimations(id("creature/hollowed")),
                id("textures/entity/creature/hollowed_glow.png"), 0.9375F, 0.5F)));
        event.registerEntityRenderer(AgarthaEntities.DROWNED_WARDEN.get(), context -> armored(new Renderer<>(context,
                new DefaultedEntityGeoModel<dev.agartha.entity.DrownedWarden>(id("creature/drowned_warden"))
                        .withAltModel(id("creature/hollowed"))
                        .withAltAnimations(id("creature/hollowed")),
                id("textures/entity/creature/drowned_warden_glow.png"), 0.9375F, 0.5F)));
        event.registerEntityRenderer(AgarthaEntities.SKY_WHALE.get(), AgarthaEntityRenderers::whale);
        // Nothing to see but its shadow (SkyShadowRenderer).
        event.registerEntityRenderer(AgarthaEntities.SHADOW_FISH.get(),
                net.minecraft.client.renderer.entity.NoopRenderer::new);
        // Each Binding form (stag, tiger, serpent) has its own model, animations and glow.
        event.registerEntityRenderer(AgarthaEntities.VRIL_STEED.get(), context -> new Renderer<>(context,
                new SteedModel(), id("textures/entity/creature/vril_steed_glow.png"), 1.6F, 0.6F) {
            @Override ResourceLocation glow(VrilSteed steed) {
                return id("textures/entity/" + SteedModel.asset(steed.form()).getPath() + "_glow.png");
            }
        });
        event.registerEntityRenderer(AgarthaEntities.SPIRIT_SKIFF.get(), context -> new Renderer<>(context,
                new DefaultedEntityGeoModel<>(id("vehicle/spirit_skiff")), id("textures/entity/vehicle/spirit_skiff_glow.png"),
                1.0F, 0.8F));
        event.registerEntityRenderer(dev.agartha.registry.AgarthaSeafaring.VAEL_TIDEFARER.get(), AgarthaEntityRenderers::tidefarer);
        event.registerEntityRenderer(AgarthaEntities.VAEL_NPC.get(), context -> new Renderer<>(context, new NpcModel(),
                null, 0.9375F, 0.5F));
    }

    /** The plain Hollowed: one of several skins, with whatever weapon and armor it carries. */
    private static Renderer<Hollowed> hollowed(EntityRendererProvider.Context context) {
        return armored(new Renderer<>(context, new HollowedModel(),
                id("textures/entity/creature/hollowed_glow.png"), 0.9375F, 0.5F));
    }

    private static <T extends Hollowed> Renderer<T> armored(Renderer<T> renderer) {
        holding(renderer).addRenderLayer(new ItemArmorGeoLayer<T>(renderer) {
            @Override
            protected ItemStack getArmorItemForBone(GeoBone bone, T hollowed) {
                EquipmentSlot slot = slot(bone.getName());
                return slot == null ? null : hollowed.getItemBySlot(slot);
            }

            @Override
            protected EquipmentSlot getEquipmentSlotForBone(GeoBone bone, ItemStack stack, T hollowed) {
                EquipmentSlot slot = slot(bone.getName());
                return slot == null ? super.getEquipmentSlotForBone(bone, stack, hollowed) : slot;
            }

            @Override
            protected ModelPart getModelPartForBone(GeoBone bone, EquipmentSlot slot, ItemStack stack, T hollowed,
                    HumanoidModel<?> model) {
                return switch (bone.getName()) {
                    case "body" -> model.body;
                    case "right_arm" -> model.rightArm;
                    case "left_arm" -> model.leftArm;
                    case "right_leg" -> model.rightLeg;
                    case "left_leg" -> model.leftLeg;
                    default -> model.head;
                };
            }
        });
        return renderer;
    }

    /** The armor slot drawn over each bone. A leg bone carries leggings; boots ride on it too. */
    private static EquipmentSlot slot(String bone) {
        return switch (bone) {
            case "head" -> EquipmentSlot.HEAD;
            case "body", "right_arm", "left_arm" -> EquipmentSlot.CHEST;
            case "right_leg", "left_leg" -> EquipmentSlot.LEGS;
            default -> null;
        };
    }

    private static <T extends Hollowed> Renderer<T> holding(Renderer<T> renderer) {
        renderer.addRenderLayer(new BlockAndItemGeoLayer<T>(renderer) {
            @Override
            protected ItemStack getStackForBone(GeoBone bone, T hollowed) {
                return switch (bone.getName()) {
                    case "RightHandItem" -> hollowed.getMainHandItem();
                    case "LeftHandItem" -> hollowed.getOffhandItem();
                    default -> null;
                };
            }

            @Override
            protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, T hollowed) {
                return bone.getName().equals("LeftHandItem") ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
            }

            @Override
            protected void renderStackForBone(com.mojang.blaze3d.vertex.PoseStack pose, GeoBone bone, ItemStack stack,
                    T hollowed, MultiBufferSource buffers, float partialTick, int light, int overlay) {
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                super.renderStackForBone(pose, bone, stack, hollowed, buffers, partialTick, light, overlay);
            }
        });
        return renderer;
    }

    private static final class HollowedModel extends DefaultedEntityGeoModel<Hollowed> {
        HollowedModel() {
            super(id("creature/hollowed"));
        }

        /** Variant 0 is the original skin; the glow layer is shared, every skin's eyes being alike. */
        @Override
        public ResourceLocation getTextureResource(Hollowed hollowed) {
            int variant = hollowed.variant();
            return variant == 0 ? super.getTextureResource(hollowed)
                    : id("textures/entity/creature/hollowed_" + variant + ".png");
        }
    }

    private static Renderer<dev.agartha.entity.VaelTidefarer> tidefarer(EntityRendererProvider.Context context) {
        return new Renderer<>(context, new DefaultedEntityGeoModel<>(id("vehicle/vael_tidefarer")),
                id("textures/entity/vehicle/vael_tidefarer_glow.png"), 1.0F, 1.6F);
    }

    private static Renderer<dev.agartha.entity.SkyWhale> whale(EntityRendererProvider.Context context) {
        var blocks = context.getBlockRenderDispatcher();
        return new Renderer<dev.agartha.entity.SkyWhale>(context, new WhaleModel(),
                id("textures/entity/creature/sky_whale_glow.png"), 6.0F, 2.0F) {
            // The body and fins reach far past the hitbox.
            @Override
            public boolean shouldRender(dev.agartha.entity.SkyWhale whale, net.minecraft.client.renderer.culling.Frustum frustum,
                    double x, double y, double z) {
                return whale.shouldRender(x, y, z) && frustum.isVisible(whale.getBoundingBox().inflate(75, 30, 75));
            }

            /** What is built on the deck, turned with the whale (see WhaleDeck for its frame). */
            @Override
            public void render(dev.agartha.entity.SkyWhale whale, float yaw, float partialTick,
                    com.mojang.blaze3d.vertex.PoseStack poseStack, MultiBufferSource buffers, int light) {
                super.render(whale, yaw, partialTick, poseStack, buffers, light);
                if (!whale.harnessed()) return;
                java.util.List<dev.agartha.entity.WhaleDeck.Cell> cells = whale.deck().cells();
                if (cells.isEmpty()) return;
                float bodyRot = net.minecraft.util.Mth.rotLerp(partialTick, whale.yBodyRotO, whale.yBodyRot);
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(-bodyRot));
                var entities = net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher();
                for (var cell : cells) {
                    poseStack.pushPose();
                    poseStack.translate(cell.pos().getX(), dev.agartha.entity.WhaleDeck.DECK_Y + cell.pos().getY(), cell.pos().getZ());
                    var entity = whale.deckEntities().get(cell.pos());
                    boolean drawn = entity != null && drawEntity(entities.getRenderer(entity), entity, partialTick, poseStack, buffers, light);
                    // Chests, beds, signs and the like are drawn whole by their block entity.
                    if (!drawn || cell.state().getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL) blocks.renderSingleBlock(cell.state(), poseStack, buffers, light,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                    poseStack.popPose();
                }
                poseStack.popPose();
            }
        };
    }

    /** What the block entity of a deck block draws (a lid, a sign's text). Called directly: it stands in its plot, too far off for the dispatcher. */
    private static <E extends net.minecraft.world.level.block.entity.BlockEntity> boolean drawEntity(
            net.minecraft.client.renderer.blockentity.BlockEntityRenderer<E> renderer, E entity, float partialTick,
            com.mojang.blaze3d.vertex.PoseStack poseStack, MultiBufferSource buffers, int light) {
        if (renderer == null || !entity.getType().isValid(entity.getBlockState())) return false;
        renderer.render(entity, partialTick, poseStack, buffers, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        return true;
    }

    private static final class WhaleModel extends DefaultedEntityGeoModel<dev.agartha.entity.SkyWhale> {
        WhaleModel() {
            super(id("creature/sky_whale"));
        }

        @Override
        public ResourceLocation getTextureResource(dev.agartha.entity.SkyWhale whale) {
            return whale.harnessed() ? id("textures/entity/creature/sky_whale_harnessed.png")
                    : super.getTextureResource(whale);
        }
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

    private static final class SteedModel extends DefaultedEntityGeoModel<VrilSteed> {
        private static final ResourceLocation STAG = id("creature/vril_steed");
        private static final ResourceLocation CAT = id("creature/vril_steed_cat");
        private static final ResourceLocation SERPENT = id("creature/vril_steed_serpent");

        SteedModel() {
            super(STAG);
        }

        static ResourceLocation asset(int form) {
            return switch (form) {
                case RitualResults.CAT -> CAT;
                case RitualResults.SERPENT -> SERPENT;
                default -> STAG;
            };
        }

        @Override
        public ResourceLocation getModelResource(VrilSteed steed) {
            return buildFormattedModelPath(asset(steed.form()));
        }

        @Override
        public ResourceLocation getTextureResource(VrilSteed steed) {
            return buildFormattedTexturePath(asset(steed.form()));
        }

        @Override
        public ResourceLocation getAnimationResource(VrilSteed steed) {
            return buildFormattedAnimationPath(asset(steed.form()));
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    /** A GeckoLib model with an optional full-bright {@code _glow} layer and a scale. */
    static class Renderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
        private final @Nullable ResourceLocation glow;

        Renderer(EntityRendererProvider.Context context, DefaultedEntityGeoModel<T> model, @Nullable ResourceLocation glow,
                float scale, float shadow) {
            super(context, model);
            this.glow = glow;
            if (glow != null) addRenderLayer(new GeoRenderLayer<T>(this) {
                @Override
                public void render(com.mojang.blaze3d.vertex.PoseStack pose, T entity,
                        software.bernie.geckolib.cache.object.BakedGeoModel baked, RenderType type,
                        MultiBufferSource buffers, com.mojang.blaze3d.vertex.VertexConsumer buffer,
                        float partialTick, int light, int overlay) {
                    RenderType emissive = RenderType.eyes(glow(entity));
                    getRenderer().reRender(baked, pose, buffers, entity, emissive, buffers.getBuffer(emissive),
                            partialTick, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay,
                            getRenderColor(entity, partialTick, light).argbInt());
                }
            });
            if (scale != 1.0F) withScale(scale);
            this.shadowRadius = shadow * scale;
        }

        /** Switch the single eye layer, so the healthy glow cannot shine through a darkened eye. */
        protected void animalLayer(String path) {
            var healthy = id("textures/entity/" + path + "_glow.png");
            var primary = id("textures/entity/" + path + "_corrupted.png");
            var alternate = id("textures/entity/" + path + "_corrupted_alt.png");
            var elite = id("textures/entity/" + path + "_corrupted_elite.png");
            addRenderLayer(new GeoRenderLayer<T>(this) {
                @Override
                public void render(com.mojang.blaze3d.vertex.PoseStack pose, T entity,
                        software.bernie.geckolib.cache.object.BakedGeoModel baked, RenderType type,
                        MultiBufferSource buffers, com.mojang.blaze3d.vertex.VertexConsumer buffer,
                        float partialTick, int light, int overlay) {
                    RenderType emissive = switch (dev.agartha.entity.CorruptedCreatures.marking(entity)) {
                        case NONE -> RenderType.eyes(healthy);
                        case PRIMARY -> RenderType.entityTranslucentEmissive(primary);
                        case ALTERNATE -> RenderType.entityTranslucentEmissive(alternate);
                        case ELITE -> RenderType.entityTranslucentEmissive(elite);
                    };
                    getRenderer().reRender(baked, pose, buffers, entity, emissive, buffers.getBuffer(emissive),
                            partialTick, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay,
                            getRenderColor(entity, partialTick, light).argbInt());
                }
            });
        }

        /** The full-bright texture drawn over the model. */
        ResourceLocation glow(T entity) {
            return glow;
        }

        /** Keep the non-living Skiff model aligned with its interpolated boat heading. */
        @Override
        protected void applyRotations(T entity, com.mojang.blaze3d.vertex.PoseStack pose,
                float ageInTicks, float bodyYaw, float partialTick, float nativeScale) {
            // GeckoLib 4 supplies body yaw only for LivingEntity. Boats carry their
            // heading on Entity, so use that heading for the visible hull.
            if (entity instanceof dev.agartha.entity.SpiritSkiff || entity instanceof dev.agartha.entity.VaelTidefarer) {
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
            return super.getRenderColor(entity, partialTick, packedLight);
        }

    }
}
