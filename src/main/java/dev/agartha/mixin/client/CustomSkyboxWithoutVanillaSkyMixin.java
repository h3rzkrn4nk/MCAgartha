package dev.agartha.mixin.client;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import dev.agartha.config.AgarthaConfig;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class CustomSkyboxWithoutVanillaSkyMixin {
    @Shadow
    private LevelRenderState levelRenderState;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void agartha$clearPendingSky(CallbackInfo ci) {
        AgarthaSkyboxRenderer.clearPendingSky();
    }

    @Inject(
        method = "addSkyPass(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Matrix4fc;)V",
        at = @At("HEAD")
    )
    private void agartha$allowCustomSkybox(FrameGraphBuilder frame, CameraRenderState cameraState, GpuBufferSlice skyFog, Matrix4fc modelViewMatrix, CallbackInfo ci) {
        if (levelRenderState.customSkyboxRenderer instanceof AgarthaSkyboxRenderer
            && AgarthaConfig.customSkybox()
            && levelRenderState.skyRenderState.skybox == DimensionType.Skybox.NONE) {
            levelRenderState.skyRenderState.skybox = DimensionType.Skybox.OVERWORLD;
        }
        // The Guardian fight and the mirror trial have no sky at all: the cleared background is its black fog. A shader
        // pack paints its own sky over that background, so with one the sky pass stays and the
        // astral renderer draws the black void over the pack's frame instead.
        if (dev.agartha.client.dream.DreamClient.blackDreamSky()
            && !dev.agartha.client.compat.IrisSkyPipelines.shaderPackInUse()) {
            levelRenderState.skyRenderState.skybox = DimensionType.Skybox.NONE;
        }
    }
}
