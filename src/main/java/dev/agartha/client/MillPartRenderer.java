package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.mill.MillGrindstoneBlock;
import dev.agartha.mill.MillPower;
import dev.agartha.registry.AgarthaMills;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Draws a mill's turning shafts, and the stone of its grindstone with what lies in the trough. */
public final class MillPartRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, MillPartRenderer.State> {
    /** The stone is this much smaller in the trough than as a block of its own. */
    private static final float STONE_SIZE = 0.8F;
    /**
     * A grindstone's axle ends at the inner sides of its bearings. Running through them, its ends and sides would lie in
     * the same planes as theirs and flicker.
     */
    private static final float AXLE_LENGTH = 12 / 16F;
    private final ItemModelResolver items;
    private BlockStateModelSet models;
    private List<BlockStateModelPart> shaft = List.of(), stone = List.of();

    public MillPartRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        private Direction.Axis axis = Direction.Axis.X;
        private boolean turning, grinds, grainBlock, mealBlock;
        private float angle;
        private final ItemStackRenderState grain = new ItemStackRenderState(), meal = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T part, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(part, state, partialTick, camera, crumbling);
        BlockStateModelSet current = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (current != models) {
            shaft = parts(current, AgarthaMills.MILL_SHAFT.get().defaultBlockState());
            stone = parts(current, AgarthaMills.MILLSTONE.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            models = current;
        }
        BlockState block = part.getBlockState();
        state.axis = block.getValue(BlockStateProperties.AXIS);
        state.turning = block.getValue(MillPower.TURNING);
        state.angle = state.turning ? MillTurning.angle(partialTick) : 0;
        state.grinds = false;
        if (part instanceof MillGrindstoneBlock.Entity grindstone) {
            state.grinds = true;
            var grain = grindstone.getItem(MillGrindstoneBlock.Entity.INPUT);
            var meal = grindstone.getItem(MillGrindstoneBlock.Entity.OUTPUT);
            state.grainBlock = grain.getItem() instanceof BlockItem;
            state.mealBlock = meal.getItem() instanceof BlockItem;
            items.updateForTopItem(state.grain, grain, ItemDisplayContext.GROUND, part.getLevel(), null, 0);
            items.updateForTopItem(state.meal, meal, ItemDisplayContext.GROUND, part.getLevel(), null, 1);
        }
    }

    private static List<BlockStateModelPart> parts(BlockStateModelSet models, BlockState state) {
        var baked = new ArrayList<BlockStateModelPart>();
        models.get(state).collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, RandomSource.create(42L), baked);
        return List.copyOf(baked);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // A still shaft is part of the chunk; only its turning is drawn here.
        if (!state.turning && !state.grinds) return;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (state.grinds) {
            pose.pushPose();
            pose.mulPose(MillTurning.lying(state.axis));
            lay(state.grain, state, pose, collector, state.grainBlock ? 0.56F : 0.49F);
            lay(state.meal, state, pose, collector, state.mealBlock ? -0.56F : -0.49F);
            pose.popPose();
        }
        pose.mulPose(MillTurning.shaft(state.axis, state.angle));
        pose.pushPose();
        if (state.grinds) pose.scale(AXLE_LENGTH, 1, 1);
        draw(shaft, state, pose, collector);
        pose.popPose();
        if (state.grinds) {
            pose.scale(STONE_SIZE, STONE_SIZE, STONE_SIZE);
            draw(stone, state, pose, collector);
        }
        pose.popPose();
    }

    private static void draw(List<BlockStateModelPart> model, State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.pushPose();
        pose.translate(-0.5, -0.5, -0.5);
        collector.submitBlockModel(pose, Sheets.cutoutBlockSheet(), model, BlockModelRenderState.EMPTY_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** Show each stack above its rim, facing out and slightly up, clear of the spinning stone. */
    private static void lay(ItemStackRenderState item, State state, PoseStack pose, SubmitNodeCollector collector, float side) {
        if (item.isEmpty()) return;
        pose.pushPose();
        pose.translate(0, -0.05, side);
        if (side < 0) pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.XP.rotationDegrees(-12));
        pose.scale(0.65F, 0.65F, 0.65F);
        item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
