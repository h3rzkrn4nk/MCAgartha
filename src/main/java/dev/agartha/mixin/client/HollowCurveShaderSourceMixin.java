package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.shaders.Program;
import dev.agartha.client.hollow.HollowCurveShaders;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Bends the world's vertex shaders as they are loaded (see {@link HollowCurveShaders}). */
@Mixin(Program.class)
public abstract class HollowCurveShaderSourceMixin {
    @ModifyExpressionValue(method = "compileShaderInternal", at = @At(value = "INVOKE", remap = false,
            target = "Lorg/apache/commons/io/IOUtils;toString(Ljava/io/InputStream;Ljava/nio/charset/Charset;)Ljava/lang/String;"))
    private static String agartha$bendWorldShaders(String source, @Local(argsOnly = true) Program.Type type,
                                                   @Local(argsOnly = true, ordinal = 0) String name) {
        ResourceLocation location = type == Program.Type.VERTEX && source != null ? ResourceLocation.tryParse(name) : null;
        return location == null ? source : HollowCurveShaders.vanilla(location.getNamespace(), location.getPath(), source);
    }
}
