package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.boss.BossPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The dream Guardian draws the Threshold sentinel mesh, with its emissive layer, in place of the golem.
 * (26.1 swaps meshes through the render state; 1.21.1 renders from the entity, so this renderer hands
 * the golem to a second renderer while the Guardian dream runs.)
 */
final class GuardianIronGolemRenderer extends IronGolemRenderer {
    private final ThresholdRenderer threshold;

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.IRON_GOLEM,
                GuardianIronGolemRenderer::new);
    }

    /** What the Threshold mesh animates from (26.1's render state). */
    static final class State {
        int guardianPhase;
        BossPose poseId = BossPose.NONE;
        float attackTicksRemaining, ageInTicks;
        /** Its motion as drawn, one pose run into the next; null for the plain pose. */
        float[] motion;
    }

    GuardianIronGolemRenderer(EntityRendererProvider.Context context) {
        super(context);
        threshold = new ThresholdRenderer(context);
    }

    @Override
    public void render(IronGolem golem, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        if (guardianPhase(golem) > 0) threshold.render(golem, yaw, partial, stack, buffers, light);
        else super.render(golem, yaw, partial, stack, buffers, light);
    }

    /** Only the dream's scripted golem (no AI, in a running Guardian dream) wears the Guardian textures. */
    static int guardianPhase(boolean noAi, int dreamPhase) {
        return noAi && dreamPhase >= 1 && dreamPhase <= 4 ? dreamPhase : 0;
    }

    static int guardianPhase(IronGolem entity) {
        return guardianPhase(entity.isNoAi(), dev.agartha.client.dream.DreamClient.guardianVisualPhase());
    }

    private static ResourceLocation texture(int phase, boolean emissive) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/entity/boss/guardian_phase"
                + phase + (emissive ? "_emissive" : "") + ".png");
    }

    private static final class ThresholdRenderer extends MobRenderer<IronGolem, ThresholdModel> {
        ThresholdRenderer(EntityRendererProvider.Context context) {
            super(context, new ThresholdModel(), .7F);
            addLayer(new EmissiveLayer(this));
        }

        @Override public ResourceLocation getTextureLocation(IronGolem golem) {
            return texture(Math.max(1, guardianPhase(golem)), false);
        }

        /** The Guardian is lit as if glowing from within, so it stays bright in the dark arena. */
        @Override protected int getBlockLightLevel(IronGolem golem, net.minecraft.core.BlockPos pos) {
            return 13;
        }

        @Override protected boolean shouldShowName(IronGolem golem) {
            return false;
        }

        /** The body turns with the head, with no walk wobble or death roll: the client would otherwise
         *  ease the body round over many ticks, and in the collapsing threshold it would lag behind. */
        @Override protected void setupRotations(IronGolem golem, PoseStack poses, float bob, float bodyRot, float partial,
                float scale) {
            poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - PoseEase.turnWhole(golem, partial)));
        }
    }

    private static final class EmissiveLayer extends RenderLayer<IronGolem, ThresholdModel> {
        EmissiveLayer(ThresholdRenderer renderer) { super(renderer); }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, IronGolem golem, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            // Part of the Guardian's look, not a cosmetic effect: drawn even with dream effects off.
            int phase = guardianPhase(golem);
            if (phase == 0 || golem.isInvisible()) return;
            getParentModel().renderToBuffer(poses, buffers.getBuffer(RenderType.eyes(texture(phase, true))), 0xF000F0,
                    LivingEntityRenderer.getOverlayCoords(golem, 0F), -1);
        }
    }
}
