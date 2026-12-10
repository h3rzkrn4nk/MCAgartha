package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The Guardian fight takes place in near darkness, and the brightness option is ignored there.
 * The sky, block and ambient light are dimmed in AstralSkyRenderer.adjustLightmapColors; this
 * reads the brightness as "Moody" (0) while the lightmap is rebuilt. (26.1 dimmed the
 * extracted LightmapRenderState instead.)
 */
@Mixin(LightTexture.class)
public abstract class GuardianDarkLightmapMixin {
    @Unique
    private static final OptionInstance<Double> AGARTHA$NO_BRIGHTNESS = new OptionInstance<>("options.gamma",
            OptionInstance.noTooltip(), (caption, value) -> caption, OptionInstance.UnitDouble.INSTANCE, 0.0, value -> { });

    @Redirect(method = "updateLightTexture",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;"))
    private OptionInstance<Double> agartha$darkGuardianWorld(Options options) {
        return (DreamClient.darkGuardianWorld() || DreamClient.darkLessonWorld()) ? AGARTHA$NO_BRIGHTNESS : options.gamma();
    }
}
