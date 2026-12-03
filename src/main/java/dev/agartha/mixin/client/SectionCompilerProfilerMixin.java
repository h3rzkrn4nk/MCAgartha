package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import dev.agartha.world.WorldgenProfiler;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerProfilerMixin {
    static {
        Agartha.LOGGER.info("[AgarthaWorldgen] mixin injected SectionCompilerProfilerMixin");
    }

    private final ThreadLocal<Long> agartha$compileStart = new ThreadLocal<>();

    @Inject(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;", at = @At("HEAD"))
    private void agartha$startCompile(
        SectionPos sectionPos,
        RenderSectionRegion region,
        VertexSorting sorting,
        SectionBufferBuilderPack buffers,
        CallbackInfoReturnable<SectionCompiler.Results> cir
    ) {
        if (WorldgenProfiler.isEnabled()) agartha$compileStart.set(System.nanoTime());
    }

    @Inject(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;", at = @At("RETURN"))
    private void agartha$finishCompile(
        SectionPos sectionPos,
        RenderSectionRegion region,
        VertexSorting sorting,
        SectionBufferBuilderPack buffers,
        CallbackInfoReturnable<SectionCompiler.Results> cir
    ) {
        Long started = agartha$compileStart.get();
        agartha$compileStart.remove();
        if (WorldgenProfiler.isEnabled() && started != null) {
            WorldgenProfiler.recordSectionCompile(
                sectionPos.x(), sectionPos.y(), sectionPos.z(), System.nanoTime() - started
            );
        }
    }
}
