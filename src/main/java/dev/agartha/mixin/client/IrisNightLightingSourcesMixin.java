package dev.agartha.mixin.client;

import com.google.common.collect.ImmutableList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adjusts recognized pack lighting before Iris compiles it, without editing the installed pack. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.include.IncludeProcessor", remap = false)
public abstract class IrisNightLightingSourcesMixin {
    @Inject(method = "process", at = @At("RETURN"), cancellable = true, require = 0)
    private void agartha$tuneLighting(@Coerce Object path, CallbackInfoReturnable<ImmutableList<String>> callback) {
        String lighting = switch (path.toString()) {
            case "/lib/lighting/mainLighting.glsl" ->
                    "vec3 finalDiffuse = pow2(directionShade * vanillaAO) * (blockLighting + pow2(sceneLighting) + minLighting) + pow2(emission);";
            case "/lib/lighting/forwardLighting.glsl" ->
                    "albedo *= max(sceneLighting + blockLighting + emissiveLighting + nightVisionLighting + minLighting, vec3(0.0));";
            case "/lib/lighting/gbuffersLighting.glsl" ->
                    "diffuseAlbedo *= sceneLighting + blockLighting + emission * EMISSION_STRENGTH + lightningFlash;";
            default -> null;
        };
        ImmutableList<String> original = callback.getReturnValue();
        if (lighting == null || original == null || original.stream().noneMatch(line -> line.strip().equals(lighting))) {
            return;
        }

        var source = ImmutableList.<String>builder();
        source.add("uniform float agarthaSkyDimming;", "uniform float agarthaBlockDimming;");
        for (String line : original) {
            if (line.strip().equals(lighting)) {
                source.add("    blockLighting *= 1.0 - agarthaBlockDimming;");
                // Keep night vision separate when the pack includes it in ambient lighting.
                if (lighting.startsWith("vec3 finalDiffuse")) {
                    source.add("    sceneLighting *= 1.0 - agarthaSkyDimming;");
                } else if (lighting.startsWith("albedo *=")) {
                    source.add("    sceneLighting *= 1.0 - agarthaSkyDimming;");
                    source.add("    minLighting *= 1.0 - agarthaSkyDimming;");
                } else {
                    source.add("    sceneLighting -= nightVision * vec3(0.075, 0.15, 0.1);");
                    source.add("    sceneLighting *= 1.0 - agarthaSkyDimming;");
                    source.add("    sceneLighting += nightVision * vec3(0.075, 0.15, 0.1);");
                }
            }
            source.add(line);
        }
        callback.setReturnValue(source.build());
    }
}
