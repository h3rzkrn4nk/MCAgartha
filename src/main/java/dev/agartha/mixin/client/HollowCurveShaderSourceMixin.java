package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.shaders.ShaderType;
import dev.agartha.client.hollow.HollowCurveShaders;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Bends the world's vertex shaders as they are loaded (see {@link HollowCurveShaders}). */
@Mixin(ShaderManager.class)
public abstract class HollowCurveShaderSourceMixin {
    @ModifyExpressionValue(method = "loadShader", at = @At(value = "INVOKE",
            target = "Ljava/lang/String;join(Ljava/lang/CharSequence;Ljava/lang/Iterable;)Ljava/lang/String;"))
    private static String agartha$bendWorldShaders(String source, @Local(argsOnly = true) Identifier location,
                                                   @Local(argsOnly = true) ShaderType type) {
        if (type != ShaderType.VERTEX) return source;
        String path = location.getPath();
        int dot = path.lastIndexOf('.');
        return HollowCurveShaders.vanilla(location.getNamespace(), dot < 0 ? path : path.substring(0, dot), source);
    }
}
