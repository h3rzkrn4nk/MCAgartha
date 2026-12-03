package dev.agartha.mixin.client;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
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
    private net.minecraft.client.renderer.state.level.LevelRenderState levelRenderState;

    @Inject(
        method = "addSkyPass(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Matrix4fc;)V",
        at = @At("HEAD")
    )
    private void agartha$allowCustomSkybox(FrameGraphBuilder frame, CameraRenderState cameraState, GpuBufferSlice skyFog, Matrix4fc modelViewMatrix, CallbackInfo ci) {
        if (levelRenderState.customSkyboxRenderer instanceof AgarthaSkyboxRenderer
            && levelRenderState.skyRenderState.skybox == DimensionType.Skybox.NONE) {
            levelRenderState.skyRenderState.skybox = DimensionType.Skybox.OVERWORLD;
        }
    }
}