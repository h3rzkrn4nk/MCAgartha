package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.agartha.Agartha;
import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.entity.wildlife.Plumage;
import dev.agartha.entity.wildlife.SeaWildlife;
import dev.agartha.entity.wildlife.SmallWildlife;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.registry.AgarthaWildlife;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Quaternionf;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** One renderer for every {@link WildlifeKind}: heads follow what they look at, rays tilt as they dive
 * and jellyfish lean the way they drift. */
final class WildlifeRenderer<T extends LivingEntity & GeoAnimatable> extends AgarthaEntityRenderers.Renderer<T> {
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
        private final ResourceLocation[] skins, glows;

        PlumageModel(WildlifeKind kind) {
            super(id("wildlife/" + kind.id()));
            int count = Plumage.of(kind).size();
            skins = new ResourceLocation[count];
            glows = new ResourceLocation[count];
            for (int i = 0; i < count; i++) {
                String path = "textures/entity/wildlife/" + Plumage.texture(kind, i);
                skins[i] = id(path + ".png");
                glows[i] = id(path + "_glow.png");
            }
        }

        @Override
        public ResourceLocation getTextureResource(T animal) {
            return skins[plumage(animal)];
        }
    }

    private static int plumage(LivingEntity animal) {
        return animal instanceof SmallWildlife small ? small.plumage() : 0;
    }

    private void plumageGlow() {
        PlumageModel<T> model = (PlumageModel<T>) getGeoModel();
        addRenderLayer(new GeoRenderLayer<T>(this) {
            @Override
            public void render(PoseStack pose, T animal, BakedGeoModel baked, RenderType type, MultiBufferSource buffers,
                    VertexConsumer buffer, float partialTick, int light, int overlay) {
                RenderType emissive = RenderType.eyes(model.glows[plumage(animal)]);
                getRenderer().reRender(baked, pose, buffers, animal, emissive, buffers.getBuffer(emissive), partialTick,
                        net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay, getRenderColor(animal, partialTick, light).argbInt());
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

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    @Override
    public void scaleModelForRender(float width, float height, PoseStack pose, T animal, BakedGeoModel model,
            boolean isReRender, float partialTick, int light, int overlay) {
        float age = animal.getAgeScale();
        super.scaleModelForRender(width * age, height * age, pose, animal, model, isReRender, partialTick, light, overlay);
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
    protected void applyRotations(T animal, PoseStack pose, float ageInTicks, float bodyYaw, float partialTick, float nativeScale) {
        if (kind == WildlifeKind.GLOW_JELLYFISH && animal instanceof SeaWildlife jellyfish) lean(jellyfish.drift(partialTick), pose);
        super.applyRotations(animal, pose, ageInTicks, bodyYaw, partialTick, nativeScale);
        if (kind != WildlifeKind.DREAM_RAY) return;
        pose.translate(0, kind.height / 2, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-animal.getViewXRot(partialTick)));
        pose.translate(0, -kind.height / 2, 0);
    }

    /** Turns the head, then puts it back: the baked model is shared by every animal of the kind (see {@link DinosaurRenderer}). */
    @Override
    public void renderRecursively(PoseStack pose, T animal, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, boolean isReRender, float partialTick, int light, int overlay, int colour) {
        if (kind.home == WildlifeKind.Home.SEA || !bone.getName().equals("head")) {
            super.renderRecursively(pose, animal, bone, type, buffers, buffer, isReRender, partialTick, light, overlay, colour);
            return;
        }
        float rotX = bone.getRotX(), rotY = bone.getRotY();
        float yaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, animal.yHeadRotO, animal.yHeadRot)
                - Mth.rotLerp(partialTick, animal.yBodyRotO, animal.yBodyRot));
        bone.setRotX(rotX - Mth.clamp(animal.getViewXRot(partialTick), -30, 30) * Mth.DEG_TO_RAD);
        bone.setRotY(rotY - Mth.clamp(yaw, -50, 50) * Mth.DEG_TO_RAD);
        super.renderRecursively(pose, animal, bone, type, buffers, buffer, isReRender, partialTick, light, overlay, colour);
        bone.setRotX(rotX);
        bone.setRotY(rotY);
        bone.resetStateChanges();
    }

    /** The jellyfish is glass around a bright core. */
    @Override
    public RenderType getRenderType(T animal, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return kind == WildlifeKind.GLOW_JELLYFISH ? RenderType.entityTranslucent(texture)
                : super.getRenderType(animal, texture, buffers, partialTick);
    }

    /** Wings, tentacles and tails reach past the hitbox. */
    @Override
    public boolean shouldRender(T animal, Frustum frustum, double x, double y, double z) {
        return animal.shouldRender(x, y, z) && frustum.isVisible(animal.getBoundingBox().inflate(2.0));
    }
}
