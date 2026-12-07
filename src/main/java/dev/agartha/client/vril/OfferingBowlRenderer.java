package dev.agartha.client.vril;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.vril.OfferingBowlBlockEntity;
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

/**
 * Draws the offering lying in an Offering Bowl: the actual item, flat in the bowl like an item
 * on a campfire, turned a little per bowl so neighbouring bowls don't look identical. A bowl
 * holding several of its offering (up to five, before a shrine's first Kindling) shows each one,
 * fanned around the bowl's floor.
 */
public final class OfferingBowlRenderer implements BlockEntityRenderer<OfferingBowlBlockEntity, OfferingBowlRenderer.State> {
    private final ItemModelResolver items;

    public OfferingBowlRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float yaw;
        int count;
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
        items.updateForTopItem(state.item, bowl.offering(), ItemDisplayContext.FIXED, bowl.getLevel(), null, seed);
        state.yaw = Math.floorMod(seed * 37, 360);
        state.count = Math.clamp(bowl.offering().getCount(), 0, dev.agartha.vril.VrilBalance.MAX_OFFERING);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty() || state.count <= 0) return;
        for (int i = 0; i < state.count; i++) {
            pose.pushPose();
            // Lying flat on the bowl's floor (1 px up), inside its 4 px rim; each further item lies
            // a hair higher, so overlapping ones don't flicker.
            pose.translate(0.5F, (1.6F + i * 0.15F) / 16F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(state.yaw + i * 360F / state.count));
            if (state.count > 1) pose.translate(0F, 0F, 0.09F);
            pose.mulPose(Axis.XP.rotationDegrees(90F));
            float scale = state.count > 1 ? 0.3F : 0.4F;
            pose.scale(scale, scale, scale);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
