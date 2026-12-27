package dev.agartha.client.entity;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.Agartha;
import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.entity.wildlife.SeaWildlife;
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
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** One renderer for every {@link WildlifeKind}: heads follow what they look at, rays tilt as they dive. */
final class WildlifeRenderer<T extends LivingEntity & GeoAnimatable, R extends LivingEntityRenderState & GeoRenderState>
        extends AgarthaEntityRenderers.Renderer<T, R> {
    private final WildlifeKind kind;

    private WildlifeRenderer(EntityRendererProvider.Context context, WildlifeKind kind) {
        super(context, new DefaultedEntityGeoModel<>(id("wildlife/" + kind.id())),
                id("textures/entity/wildlife/" + kind.id() + "_glow.png"), 1.0F, kind.width * 0.45F);
        this.kind = kind;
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
    protected void applyRotations(RenderPassInfo<R> pass, PoseStack poseStack, float nativeScale) {
        super.applyRotations(pass, poseStack, nativeScale);
        if (kind != WildlifeKind.DREAM_RAY) return;
        poseStack.translate(0, kind.height / 2, 0);
        poseStack.mulPose(Axis.XP.rotationDegrees(-pass.renderState().xRot));
        poseStack.translate(0, -kind.height / 2, 0);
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
