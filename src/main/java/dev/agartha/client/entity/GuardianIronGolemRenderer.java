package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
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

/** Guardian textures use a motionless golem mesh without vanilla animation or damage layers. */
final class GuardianIronGolemRenderer extends IronGolemRenderer {
    private static final Identifier VANILLA_TEXTURE = Identifier.withDefaultNamespace(
            "textures/entity/iron_golem/iron_golem.png");

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(net.minecraft.world.entity.EntityTypes.IRON_GOLEM,
                GuardianIronGolemRenderer::new);
    }

    private static final class State extends IronGolemRenderState {
        int guardianPhase;
    }

    GuardianIronGolemRenderer(EntityRendererProvider.Context context) {
        super(context);
        addLayer(new EmissiveLayer(this));
    }

    @Override
    public IronGolemRenderState createRenderState() { return new State(); }

    @Override
    public void extractRenderState(IronGolem entity, IronGolemRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if(state instanceof State guardianState) {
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
                state.bodyRot+=state.yRot;
                state.yRot=0;
                state.xRot=0;
                state.deathTime=0;
                state.crackiness=net.minecraft.world.entity.Crackiness.Level.NONE;
                state.flowerBlock.clear();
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
    protected void setupRotations(IronGolemRenderState state,PoseStack poses,float bodyRot,float scale) {
        if(state instanceof State guardianState && guardianState.guardianPhase>0) {
            poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180-bodyRot));
        } else super.setupRotations(state,poses,bodyRot,scale);
    }

    @Override
    public Identifier getTextureLocation(IronGolemRenderState state) {
        return state instanceof State guardianState && guardianState.guardianPhase>0
                ? texture(guardianState.guardianPhase,false) : VANILLA_TEXTURE;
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

    private static final class EmissiveLayer extends RenderLayer<IronGolemRenderState,
            net.minecraft.client.model.animal.golem.IronGolemModel> {
        EmissiveLayer(GuardianIronGolemRenderer renderer) { super(renderer); }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                IronGolemRenderState state, float yRot, float xRot) {
            // Part of the Guardian's look, not a cosmetic effect: drawn even with dream effects off.
            if(!(state instanceof State guardianState) || guardianState.guardianPhase==0 || state.isInvisible) return;
            // Drawn twice: the additive layer then glows clearly brighter than the lit body.
            for(int pass=1;pass<=2;pass++)
                collector.order(pass).submitModel(getParentModel(),state,poseStack,
                        RenderTypes.eyes(texture(guardianState.guardianPhase,true)),0xF000F0,
                        LivingEntityRenderer.getOverlayCoords(state,0F),-1,null,state.outlineColor,null);
        }
    }
}
