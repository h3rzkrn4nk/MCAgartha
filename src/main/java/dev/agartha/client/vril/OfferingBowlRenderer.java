package dev.agartha.client.vril;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.vril.VrilBalance;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Displays each kind of offering around the bowl, with a fan for a single stack. */
public final class OfferingBowlRenderer implements BlockEntityRenderer<OfferingBowlBlockEntity, OfferingBowlRenderer.State> {
    private final ItemModelResolver items;

    public OfferingBowlRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState[] items = new ItemStackRenderState[OfferingBowlBlockEntity.MAX_KINDS];
        float yaw;
        int kinds;
        int shown;

        State() {
            for (int i = 0; i < items.length; i++) items[i] = new ItemStackRenderState();
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(OfferingBowlBlockEntity bowl, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(bowl, state, partialTick, camera, crumbling);
        int seed = (int) bowl.getBlockPos().asLong();
        var stacks = bowl.stacks();
        state.kinds = Math.min(stacks.size(), state.items.length);
        for (int i = 0; i < state.kinds; i++) {
            items.updateForTopItem(state.items[i], stacks.get(i), ItemDisplayContext.FIXED,
                    bowl.getLevel(), null, seed + i);
        }
        state.yaw = Math.floorMod(seed * 37, 360);
        state.shown = state.kinds == 1 ? Math.min(stacks.getFirst().getCount(), VrilBalance.MAX_OFFERING) : state.kinds;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.shown; i++) {
            ItemStackRenderState item = state.items[state.kinds == 1 ? 0 : i];
            if (item.isEmpty()) continue;
            pose.pushPose();
            // Lying flat on the bowl's floor (1 px up), inside its 4 px rim; each further item lies
            // a hair higher, so overlapping ones don't flicker.
            pose.translate(0.5F, (1.6F + i * 0.15F) / 16F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(state.yaw + i * 360F / state.shown));
            if (state.shown > 1) pose.translate(0F, 0F, state.kinds > 1 ? 0.12F : 0.09F);
            pose.mulPose(Axis.XP.rotationDegrees(90F));
            float scale = state.kinds > 1 ? 0.26F : state.shown > 1 ? 0.3F : 0.4F;
            pose.scale(scale, scale, scale);
            item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
