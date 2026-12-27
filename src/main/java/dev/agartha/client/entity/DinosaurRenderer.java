package dev.agartha.client.entity;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.Agartha;
import dev.agartha.entity.dinosaur.Dinosaur;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.registry.AgarthaDinosaurs;
import java.util.List;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** One renderer for every {@link DinosaurKind}: heads follow what they look at, swimmers tilt as they dive. */
final class DinosaurRenderer<R extends LivingEntityRenderState & GeoRenderState>
        extends AgarthaEntityRenderers.Renderer<Dinosaur, R> {
    private static final DataTicket<Boolean> YOUNG = DataTicket.create("agartha_young_dinosaur", Boolean.class);
    private static final List<String> NECK = List.of("neck", "neck2", "neck3", "neck4", "neck5", "head");

    private final DinosaurKind kind;

    private DinosaurRenderer(EntityRendererProvider.Context context, DinosaurKind kind) {
        super(context, new DefaultedEntityGeoModel<>(id("dinosaur/" + kind.id())),
                id("textures/entity/dinosaur/" + kind.id() + "_glow.png"), kind.body.scale(),
                Math.min(1.5F, kind.body.width() * 0.6F / kind.body.scale()));
        this.kind = kind;
    }

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        AgarthaDinosaurs.TYPES.forEach((kind, type) ->
                event.registerEntityRenderer(type.get(), context -> new DinosaurRenderer<>(context, kind)));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    @Override
    public void captureDefaultRenderState(Dinosaur dinosaur, Void relatedObject, R renderState, float partialTick) {
        super.captureDefaultRenderState(dinosaur, relatedObject, renderState, partialTick);
        renderState.addGeckolibData(YOUNG, dinosaur.isBaby());
    }

    @Override
    public void scaleModelForRender(RenderPassInfo<R> pass, float width, float height) {
        float age = pass.getOrDefaultGeckolibData(YOUNG, false) ? Dinosaur.babyScale(kind) : 1.0F;
        super.scaleModelForRender(pass, width * age, height * age);
    }

    @Override
    protected void applyRotations(RenderPassInfo<R> pass, PoseStack poseStack, float nativeScale) {
        super.applyRotations(pass, poseStack, nativeScale);
        if (kind.realm != DinosaurKind.Realm.WATER) return;
        float middle = kind.body.height() / 2;
        poseStack.translate(0, middle, 0);
        poseStack.mulPose(Axis.XP.rotationDegrees(-pass.renderState().xRot));
        poseStack.translate(0, -middle, 0);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<R> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        R state = pass.renderState();
        if (kind.realm != DinosaurKind.Realm.WATER) {
            // The whole neck turns, each joint a share of it.
            long joints = NECK.stream().filter(name -> bones.get(name).isPresent()).count();
            float yaw = -Mth.clamp(Mth.wrapDegrees(state.yRot), -60, 60) * Mth.DEG_TO_RAD / joints;
            float pitch = -Mth.clamp(state.xRot, -30, 30) * Mth.DEG_TO_RAD / joints;
            for (String name : NECK) {
                bones.ifPresent(name, bone -> {
                    bone.setRotX(bone.getRotX() + pitch);
                    bone.setRotY(bone.getRotY() + yaw);
                });
            }
        }
        if (pass.getOrDefaultGeckolibData(YOUNG, false)) bones.ifPresent("head", bone -> bone.setScale(1.35F, 1.35F, 1.35F));
    }

    /** Necks, tails and flukes reach far past the hitbox. */
    @Override
    protected AABB getBoundingBoxForCulling(Dinosaur dinosaur) {
        double reach = 1.0 + 1.4 * kind.size;
        return dinosaur.getBoundingBox().inflate(reach, reach, reach);
    }
}
