package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.boss.BossPose;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The dream Guardian shares its animated mesh with the emissive layer. */
final class GuardianIronGolemRenderer extends IronGolemRenderer {
    private final ThresholdRenderer threshold;
    private final PoseEase ease = new PoseEase();

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.IRON_GOLEM,
                GuardianIronGolemRenderer::new);
    }

    static final class State extends IronGolemRenderState {
        int guardianPhase;
        BossPose poseId = BossPose.NONE;
        /** Its motion as drawn, one pose run into the next; null for the plain pose. */
        float[] motion;
    }

    GuardianIronGolemRenderer(EntityRendererProvider.Context context) {
        super(context);
        threshold = new ThresholdRenderer(context);
    }

    @Override
    public IronGolemRenderState createRenderState() { return new State(); }

    @Override
    public void extractRenderState(IronGolem entity, IronGolemRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if(state instanceof State guardianState) {
            guardianState.poseId = BossPose.of(entity);
            guardianState.guardianPhase=guardianPhase(entity);
            if(guardianState.guardianPhase>0) {
                // The red flash stays: the server only lets a hit through while the core is exposed.
                state.walkAnimationSpeed=0;
                state.walkAnimationPos=0;
                // The arm swing stays: the server plays it when the Guardian casts and strikes.
                state.offerFlowerTick=0;
                // The body turns with the head (yRot is the head's yaw relative to the body). The
                // client would otherwise ease the body round over many ticks, and in the collapsing
                // threshold it would lag behind the player.
                PoseEase.turnWhole(entity,state);
                state.xRot=0;
                state.deathTime=0;
                state.crackiness=net.minecraft.world.entity.Crackiness.Level.NONE;
                state.flowerBlock.clear();
                guardianState.motion = ease.follow(entity, guardianState.poseId.ordinal() * 8 + guardianState.guardianPhase,
                        state.ageInTicks, ThresholdModel.motion(guardianState));
            }
        }
    }

    /** The Guardian is lit as if glowing from within, so it stays bright in the dark arena. */
    @Override
    protected int getBlockLightLevel(IronGolem entity,net.minecraft.core.BlockPos pos) {
        if(guardianPhase(entity)>0) return 13;
        return super.getBlockLightLevel(entity,pos);
    }

    @Override
    protected boolean shouldShowName(IronGolem entity,double distanceToCameraSq) {
        if(guardianPhase(entity)>0) return false;
        return super.shouldShowName(entity,distanceToCameraSq);
    }

    @Override
    public void submit(IronGolemRenderState state, PoseStack stack, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (state instanceof State guardian && guardian.guardianPhase > 0)
            threshold.submit(guardian, stack, nodes, camera);
        else super.submit(state, stack, nodes, camera);
    }

    /** Only the dream's scripted golem (no AI, in a running Guardian dream) wears the Guardian textures. */
    static int guardianPhase(boolean noAi,int dreamPhase) {
        return noAi && dreamPhase>=1 && dreamPhase<=4 ? dreamPhase : 0;
    }

    private static int guardianPhase(IronGolem entity) {
        return guardianPhase(entity.isNoAi(),dev.agartha.client.dream.DreamClient.guardianVisualPhase());
    }

    private static Identifier texture(int phase,boolean emissive) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"textures/entity/boss/guardian_phase"
                +phase+(emissive ? "_emissive" : "")+".png");
    }

    private static final class ThresholdRenderer extends MobRenderer<IronGolem, State, ThresholdModel> {
        ThresholdRenderer(EntityRendererProvider.Context context) {
            super(context, new ThresholdModel(), .7F);
            addLayer(new EmissiveLayer(this));
        }

        @Override public State createRenderState() { return new State(); }

        @Override public Identifier getTextureLocation(State state) {
            return texture(state.guardianPhase, false);
        }
    }

    private static final class EmissiveLayer extends RenderLayer<State, ThresholdModel> {
        EmissiveLayer(ThresholdRenderer renderer) { super(renderer); }

        @Override
        public void submit(PoseStack stack, SubmitNodeCollector collector, int light, State state, float yaw, float pitch) {
            if (state.isInvisible) return;
            collector.order(1).submitModel(getParentModel(), state, stack,
                    RenderTypes.eyes(texture(state.guardianPhase, true)), 0xF000F0,
                    LivingEntityRenderer.getOverlayCoords(state, 0F), -1, null, state.outlineColor, null);
        }
    }
}
