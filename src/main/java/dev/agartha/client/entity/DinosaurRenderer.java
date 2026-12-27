package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.agartha.Agartha;
import dev.agartha.entity.dinosaur.Dinosaur;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.registry.AgarthaDinosaurs;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** One renderer for every {@link DinosaurKind}: heads follow what they look at, swimmers tilt as they dive. */
final class DinosaurRenderer extends AgarthaEntityRenderers.Renderer<Dinosaur> {
    private static final List<String> NECK = List.of("neck", "neck2", "neck3", "neck4", "neck5", "head");

    private final DinosaurKind kind;
    /** What each joint of the neck adds this frame (radians). */
    private float jointYaw, jointPitch;

    private DinosaurRenderer(EntityRendererProvider.Context context, DinosaurKind kind) {
        super(context, new DefaultedEntityGeoModel<>(id("dinosaur/" + kind.id())),
                id("textures/entity/dinosaur/" + kind.id() + "_glow.png"), kind.body.scale(),
                Math.min(1.5F, kind.body.width() * 0.6F / kind.body.scale()));
        this.kind = kind;
    }

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        AgarthaDinosaurs.TYPES.forEach((kind, type) ->
                event.registerEntityRenderer(type.get(), context -> new DinosaurRenderer(context, kind)));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    @Override
    public void scaleModelForRender(float width, float height, PoseStack pose, Dinosaur dinosaur, BakedGeoModel model,
            boolean isReRender, float partialTick, int light, int overlay) {
        float age = dinosaur.getAgeScale();
        super.scaleModelForRender(width * age, height * age, pose, dinosaur, model, isReRender, partialTick, light, overlay);
    }

    @Override
    protected void applyRotations(Dinosaur dinosaur, PoseStack pose, float ageInTicks, float bodyYaw, float partialTick,
            float nativeScale) {
        super.applyRotations(dinosaur, pose, ageInTicks, bodyYaw, partialTick, nativeScale);
        if (kind.realm != DinosaurKind.Realm.WATER) return;
        // The pose is in the model's own units by now.
        float middle = kind.body.height() / 2 / kind.body.scale();
        pose.translate(0, middle, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-dinosaur.getViewXRot(partialTick)));
        pose.translate(0, -middle, 0);
    }

    @Override
    public void actuallyRender(PoseStack pose, Dinosaur dinosaur, BakedGeoModel model, RenderType type,
            MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender, float partialTick, int light, int overlay,
            int colour) {
        // The whole neck turns, each joint a share of it.
        long joints = kind.realm == DinosaurKind.Realm.WATER ? 0 : NECK.stream().filter(name -> model.getBone(name).isPresent()).count();
        if (joints == 0) {
            jointYaw = jointPitch = 0;
        } else {
            float yaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, dinosaur.yHeadRotO, dinosaur.yHeadRot)
                    - Mth.rotLerp(partialTick, dinosaur.yBodyRotO, dinosaur.yBodyRot));
            jointYaw = -Mth.clamp(yaw, -60, 60) * Mth.DEG_TO_RAD / joints;
            jointPitch = -Mth.clamp(dinosaur.getViewXRot(partialTick), -30, 30) * Mth.DEG_TO_RAD / joints;
        }
        super.actuallyRender(pose, dinosaur, model, type, buffers, buffer, isReRender, partialTick, light, overlay, colour);
    }

    /**
     * Turns the neck, and makes the head of the young bigger. The baked model is shared by every animal of the kind and
     * keeps what is set on it, so each bone is put back as the animation left it.
     */
    @Override
    public void renderRecursively(PoseStack pose, Dinosaur dinosaur, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, boolean isReRender, float partialTick, int light, int overlay, int colour) {
        if (!NECK.contains(bone.getName())) {
            super.renderRecursively(pose, dinosaur, bone, type, buffers, buffer, isReRender, partialTick, light, overlay, colour);
            return;
        }
        float rotX = bone.getRotX(), rotY = bone.getRotY();
        float scaleX = bone.getScaleX(), scaleY = bone.getScaleY(), scaleZ = bone.getScaleZ();
        bone.setRotX(rotX + jointPitch);
        bone.setRotY(rotY + jointYaw);
        if (dinosaur.isBaby() && bone.getName().equals("head")) {
            bone.setScaleX(1.35F);
            bone.setScaleY(1.35F);
            bone.setScaleZ(1.35F);
        }
        super.renderRecursively(pose, dinosaur, bone, type, buffers, buffer, isReRender, partialTick, light, overlay, colour);
        bone.setRotX(rotX);
        bone.setRotY(rotY);
        bone.setScaleX(scaleX);
        bone.setScaleY(scaleY);
        bone.setScaleZ(scaleZ);
        // Or GeckoLib would take the bone for animated and never bring it back to rest.
        bone.resetStateChanges();
    }

    /** Necks, tails and flukes reach far past the hitbox. */
    @Override
    public boolean shouldRender(Dinosaur dinosaur, Frustum frustum, double x, double y, double z) {
        return dinosaur.shouldRender(x, y, z) && frustum.isVisible(dinosaur.getBoundingBox().inflate(1.0 + 1.4 * kind.size));
    }
}
