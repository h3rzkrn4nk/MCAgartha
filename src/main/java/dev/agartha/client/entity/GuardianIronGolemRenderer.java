package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Guardian textures use a motionless golem mesh without vanilla animation or damage layers.
 * (26.1 cleared the golem's render state; 1.21.1 renders from the entity, so the model and
 * the crackiness layer skip the Guardian themselves.)
 */
final class GuardianIronGolemRenderer extends IronGolemRenderer {
    private static final ResourceLocation VANILLA_TEXTURE = ResourceLocation.withDefaultNamespace(
            "textures/entity/iron_golem/iron_golem.png");

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.IRON_GOLEM,
                GuardianIronGolemRenderer::new);
    }

    GuardianIronGolemRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new GuardianModel(context.bakeLayer(ModelLayers.IRON_GOLEM));
        // No damage cracks on the Guardian; vanilla golems keep them.
        layers.removeIf(layer -> layer instanceof IronGolemCrackinessLayer);
        addLayer(new IronGolemCrackinessLayer(this) {
            @Override
            public void render(PoseStack poses, MultiBufferSource buffers, int light, IronGolem entity, float limbSwing,
                               float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
                if (guardianPhase(entity) > 0) return;
                super.render(poses, buffers, light, entity, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
            }
        });
        addLayer(new EmissiveLayer(this));
    }

    /** The Guardian's body turns with its head. The client would otherwise ease the body toward
     *  the head over many ticks, and in the collapsing threshold it would lag behind the player. */
    @Override
    public void render(IronGolem entity, float entityYaw, float partialTick, PoseStack poses, MultiBufferSource buffers,
                       int light) {
        if (guardianPhase(entity) > 0) {
            entity.yBodyRot = entity.yHeadRot;
            entity.yBodyRotO = entity.yHeadRotO;
        }
        super.render(entity, entityYaw, partialTick, poses, buffers, light);
    }

    /** Stands still: no walk cycle and no head turn. The red hurt flash and the arm swing stay
     *  (the server plays the swing when the Guardian casts and strikes). */
    private static final class GuardianModel extends IronGolemModel<IronGolem> {
        GuardianModel(ModelPart root) { super(root); }

        @Override
        public void setupAnim(IronGolem entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                              float headPitch) {
            if (guardianPhase(entity) > 0) super.setupAnim(entity, 0, 0, ageInTicks, 0, 0);
            else super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        }

        @Override
        public void prepareMobModel(IronGolem entity, float limbSwing, float limbSwingAmount, float partialTick) {
            if (guardianPhase(entity) > 0) super.prepareMobModel(entity, 0, 0, partialTick);
            else super.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
        }
    }

    /** The Guardian is lit as if glowing from within, so it stays bright in the dark arena. */
    @Override
    protected int getBlockLightLevel(IronGolem entity, net.minecraft.core.BlockPos pos) {
        if (guardianPhase(entity) > 0) return 13;
        return super.getBlockLightLevel(entity, pos);
    }

    @Override
    protected boolean shouldShowName(IronGolem entity) {
        if (guardianPhase(entity) > 0) return false;
        return super.shouldShowName(entity);
    }

    /** No walk wobble and no death roll for the Guardian. */
    @Override
    protected void setupRotations(IronGolem entity, PoseStack poses, float bob, float bodyRot, float partialTick, float scale) {
        if (guardianPhase(entity) > 0) {
            poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - bodyRot));
        } else super.setupRotations(entity, poses, bob, bodyRot, partialTick, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(IronGolem entity) {
        int phase = guardianPhase(entity);
        return phase > 0 ? texture(phase, false) : VANILLA_TEXTURE;
    }

    /** Only the dream's scripted golem (no AI, in a running Guardian dream) wears the Guardian textures. */
    static int guardianPhase(boolean noAi, int dreamPhase) {
        return noAi && dreamPhase >= 1 && dreamPhase <= 4 ? dreamPhase : 0;
    }

    private static int guardianPhase(IronGolem entity) {
        return guardianPhase(entity.isNoAi(), dev.agartha.client.dream.DreamClient.guardianVisualPhase());
    }

    private static ResourceLocation texture(int phase, boolean emissive) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/boss/guardian_phase"
                + phase + (emissive ? "_emissive" : "") + ".png");
    }

    private static final class EmissiveLayer extends RenderLayer<IronGolem, IronGolemModel<IronGolem>> {
        EmissiveLayer(GuardianIronGolemRenderer renderer) { super(renderer); }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, IronGolem entity, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            // Part of the Guardian's look, not a cosmetic effect: drawn even with dream effects off.
            int phase = guardianPhase(entity);
            if (phase == 0 || entity.isInvisible()) return;
            var consumer = buffers.getBuffer(RenderType.eyes(texture(phase, true)));
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0F);
            // Drawn twice: the additive layer then glows clearly brighter than the lit body.
            for (int pass = 1; pass <= 2; pass++)
                getParentModel().renderToBuffer(poses, consumer, 0xF000F0, overlay, -1);
        }
    }
}
