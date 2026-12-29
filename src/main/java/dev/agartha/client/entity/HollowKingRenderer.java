package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.entity.HollowKing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

final class HollowKingRenderer extends MobRenderer<HollowKing, HollowKingRenderer.State, HollowKingModel> {
    private static final Identifier ARMOR = Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"textures/entity/boss/hollow_king.png");
    private static final Identifier FIRE = Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"textures/entity/boss/hollow_king_glow.png");

    private static final int OWN_LIGHT = 10;
    private final PoseEase ease = new PoseEase();

    static final class State extends LivingEntityRenderState {
        HollowKing.Action action = HollowKing.Action.WATCH;
        float elapsed;
        /** His motion as drawn, one action run into the next; null for the plain action. */
        float[] motion;
    }

    HollowKingRenderer(EntityRendererProvider.Context context) {
        super(context, new HollowKingModel(), .64F);
        addLayer(new RenderLayer<State, HollowKingModel>(this) {
            @Override public void submit(PoseStack stack, SubmitNodeCollector nodes, int light, State state, float yaw, float pitch) {
                if (!state.isInvisible) nodes.order(1).submitModel(getParentModel(), state, stack,
                        RenderTypes.eyes(FIRE), 0xF000F0, LivingEntityRenderer.getOverlayCoords(state,0F),
                        -1, null, state.outlineColor, null);
            }
        });
    }

    @Override public State createRenderState() { return new State(); }
    @Override public Identifier getTextureLocation(State state) { return ARMOR; }

    @Override public void extractRenderState(HollowKing king, State state, float partial) {
        super.extractRenderState(king, state, partial);
        state.action = king.action();
        state.elapsed = Math.max(0, king.actionAge() + partial);
        state.motion = ease.follow(king, state.action.ordinal(), state.ageInTicks, HollowKingModel.motion(state));
        // His soul-fire lights his own plate, so he stands out from the unlit hall behind him.
        state.lightCoords = LightCoordsUtil.pack(Math.max(OWN_LIGHT, LightCoordsUtil.block(state.lightCoords)),
                LightCoordsUtil.sky(state.lightCoords));
        PoseEase.turnWhole(king, state);
    }
}
