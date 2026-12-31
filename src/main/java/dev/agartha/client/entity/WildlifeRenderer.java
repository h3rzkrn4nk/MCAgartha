package dev.agartha.client.entity;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.TextureLayerGeoLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.Agartha;
import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.entity.wildlife.Plumage;
import dev.agartha.entity.wildlife.SeaWildlife;
import dev.agartha.entity.wildlife.SmallWildlife;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.registry.AgarthaWildlife;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Quaternionf;

/** One renderer for every {@link WildlifeKind}: heads follow what they look at, rays tilt as they dive
 * and jellyfish lean the way they drift. */
final class WildlifeRenderer<T extends LivingEntity & GeoAnimatable, R extends LivingEntityRenderState & GeoRenderState>
        extends AgarthaEntityRenderers.Renderer<T, R> {
    private static final DataTicket<Vec3> DRIFT = DataTicket.create("agartha_jellyfish_drift", Vec3.class);

    private static final DataTicket<Integer> PLUMAGE = DataTicket.create("agartha_plumage", Integer.class);

    private final WildlifeKind kind;

    private WildlifeRenderer(EntityRendererProvider.Context context, WildlifeKind kind) {
        super(context, kind.small() ? new PlumageModel<>(kind) : new DefaultedEntityGeoModel<>(id("wildlife/" + kind.id())),
                null, 1.0F, kind.width * 0.45F);
        this.kind = kind;
        if (kind.small()) plumageGlow();
        else animalLayer("wildlife/" + kind.id());
    }

    /** One model, a texture for every plumage. */
    private static final class PlumageModel<T extends LivingEntity & GeoAnimatable> extends DefaultedEntityGeoModel<T> {
        private final Identifier[] skins, glows;

        PlumageModel(WildlifeKind kind) {
            super(id("wildlife/" + kind.id()));
            int count = Plumage.of(kind).size();
            skins = new Identifier[count];
            glows = new Identifier[count];
            for (int i = 0; i < count; i++) {
                String path = "textures/entity/wildlife/" + Plumage.texture(kind, i);
                skins[i] = id(path + ".png");
                glows[i] = id(path + "_glow.png");
            }
        }

        @Override
        public Identifier getTextureResource(GeoRenderState state) {
            return skins[state.getOrDefaultGeckolibData(PLUMAGE, 0)];
        }
    }

    private void plumageGlow() {
        PlumageModel<T> model = (PlumageModel<T>) getGeoModel();
        withRenderLayer(new TextureLayerGeoLayer<T, Void, R>(this, model.glows[0], RenderTypes::eyes) {
            @Override
            protected RenderType getRenderType(R state) {
                return RenderTypes.eyes(model.glows[state.getOrDefaultGeckolibData(PLUMAGE, 0)]);
            }
        });
    }

    @SuppressWarnings("unchecked")
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        for (WildlifeKind kind : WildlifeKind.values()) {
            if (kind.home == WildlifeKind.Home.SEA) {
                event.registerEntityRenderer((EntityType<SeaWildlife>) AgarthaWildlife.type(kind),
                        context -> new WildlifeRenderer<>(context, kind));
            } else {
                event.registerEntityRenderer((EntityType<LandWildlife>) AgarthaWildlife.type(kind),
                        context -> new WildlifeRenderer<>(context, kind));
            }
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    @Override
    public void captureDefaultRenderState(T animal, Void relatedObject, R state, float partialTick) {
        super.captureDefaultRenderState(animal, relatedObject, state, partialTick);
        if (animal instanceof SmallWildlife small) state.addGeckolibData(PLUMAGE, small.plumage());
        if (kind == WildlifeKind.GLOW_JELLYFISH && animal instanceof SeaWildlife jellyfish) {
            state.addGeckolibData(DRIFT, jellyfish.drift(partialTick));
        }
    }

    @Override
    protected void applyRotations(RenderPassInfo<R> pass, PoseStack poseStack, float nativeScale) {
        if (kind == WildlifeKind.GLOW_JELLYFISH) lean(pass.renderState().getOrDefaultGeckolibData(DRIFT, Vec3.ZERO), poseStack);
        super.applyRotations(pass, poseStack, nativeScale);
        if (kind != WildlifeKind.DREAM_RAY) return;
        poseStack.translate(0, kind.height / 2, 0);
        poseStack.mulPose(Axis.XP.rotationDegrees(-pass.renderState().xRot));
        poseStack.translate(0, -kind.height / 2, 0);
    }

    /** Tips the bell towards where it is going; upright at rest. */
    private void lean(Vec3 drift, PoseStack poseStack) {
        double along = drift.horizontalDistance();
        if (along < 1.0E-4) return;
        float angle = (float) Math.min(Math.atan2(along, 0.03 + Math.max(drift.y, 0)), 1.2);
        poseStack.translate(0, kind.height * 0.6F, 0);
        poseStack.mulPose(new Quaternionf().rotationAxis(angle, (float) (drift.z / along), 0, (float) (-drift.x / along)));
        poseStack.translate(0, -kind.height * 0.6F, 0);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<R> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        if (kind.home == WildlifeKind.Home.SEA) return;
        R state = pass.renderState();
        bones.ifPresent("head", bone -> {
            bone.setRotX(bone.getRotX() - Mth.clamp(state.xRot, -30, 30) * Mth.DEG_TO_RAD);
            bone.setRotY(bone.getRotY() - Mth.clamp(Mth.wrapDegrees(state.yRot), -50, 50) * Mth.DEG_TO_RAD);
        });
    }

    /** The jellyfish is glass around a bright core. */
    @Override
    public RenderType getRenderType(R state, Identifier texture) {
        return kind == WildlifeKind.GLOW_JELLYFISH ? RenderTypes.entityTranslucent(texture) : super.getRenderType(state, texture);
    }

    /** Wings, tentacles and tails reach past the hitbox. */
    @Override
    protected AABB getBoundingBoxForCulling(T animal) {
        return animal.getBoundingBox().inflate(2.0);
    }
}
