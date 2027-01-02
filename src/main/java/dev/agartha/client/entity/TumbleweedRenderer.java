package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.entity.Tumbleweed;
import dev.agartha.registry.AgarthaFlora;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import org.joml.Quaternionf;

/** The plant's own model, turned about its middle as it rolls. */
final class TumbleweedRenderer extends EntityRenderer<Tumbleweed, TumbleweedRenderer.State> {
    static final class State extends EntityRenderState {
        final MovingBlockRenderState block = new MovingBlockRenderState();
        final Quaternionf turned = new Quaternionf();
    }

    TumbleweedRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.35F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Tumbleweed weed, State state, float partialTicks) {
        super.extractRenderState(weed, state, partialTicks);
        weed.turnedBefore.slerp(weed.turned, partialTicks, state.turned);
        BlockPos pos = BlockPos.containing(weed.getX(), weed.getY() + Tumbleweed.RADIUS, weed.getZ());
        state.block.randomSeedPos = BlockPos.ZERO;
        state.block.blockPos = pos;
        state.block.blockState = AgarthaFlora.block("galewood_tumbleweed").defaultBlockState();
        if (weed.level() instanceof ClientLevel level) {
            state.block.biome = level.getBiome(pos);
            state.block.cardinalLighting = level.cardinalLighting();
            state.block.lightEngine = level.getLightEngine();
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0, Tumbleweed.RADIUS, 0);
        pose.mulPose(state.turned);
        pose.translate(-0.5, -0.45, -0.5);
        nodes.submitMovingBlock(pose, state.block);
        pose.popPose();
        super.submit(state, pose, nodes, camera);
    }
}
