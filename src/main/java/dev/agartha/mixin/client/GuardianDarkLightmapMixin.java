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
    /** The Keeper's labyrinth is read on the brightest curve whatever the option: Light is the only way to see. */
    @Unique
    private static final OptionInstance<Double> AGARTHA$FULL_BRIGHTNESS = new OptionInstance<>("options.gamma",
            OptionInstance.noTooltip(), (caption, value) -> caption, OptionInstance.UnitDouble.INSTANCE, 1.0, value -> { });

    @Redirect(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V"))
    private void agartha$hollowBlack(com.mojang.blaze3d.platform.NativeImage image, int x, int y, int color) {
        // Full-bright UI items and text share this lightmap corner.
        if (x == 15 && y == 15) {
            image.setPixelRGBA(x, y, -1);
            return;
        }
        if (DreamClient.hollowLessonWorld()) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            var sight = player == null ? null : player.getEffect(dev.agartha.registry.AgarthaMagic.SHADOWSIGHT);
            float strength = sight == null ? 0F
                    : Math.max(0.25F, dev.agartha.vril.SpellLevels.shadowsightIntensity(sight.getAmplifier() + 1));
            if (sight != null && !sight.isInfiniteDuration())
                strength *= Math.clamp(sight.getDuration() / 30F, 0F, 1F);
            int channel = Math.round(255F * strength);
            color = 0xFF000000 | channel << 16 | channel << 8 | channel;
        } else {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level != null && mc.level.dimension().location().equals(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha", "agartha"))
                    && mc.player != null && !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)) {
                long ticks = mc.level.getDayTime();
                float darkness = dev.agartha.world.AgarthaTimeline.nightDarkness(ticks);
                long time = Math.floorMod(ticks, 24_000L);
                float midnight = Math.clamp(1F - Math.abs(time - 18_000L) / 3_000F, 0F, 1F);
                float block = x / 15F;
                block = block / (4F - 3F * block);
                // Keep a faint ambient contribution at midnight; block light keeps its full strength.
                float retained = 1F - (0.83F + 0.065F * midnight) * darkness * (1F - block);
                int r = Math.round((color & 255) * retained);
                int g = Math.round(((color >>> 8) & 255) * retained);
                int b = Math.round(((color >>> 16) & 255) * retained);
                color = 0xFF000000 | b << 16 | g << 8 | r;
            }
        }
        if (!DreamClient.hollowLessonWorld()) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            var sight = player == null ? null : player.getEffect(dev.agartha.registry.AgarthaMagic.SHADOWSIGHT);
            if (sight != null) {
                float strength = dev.agartha.vril.SpellLevels.shadowsightIntensity(sight.getAmplifier() + 1);
                if (!sight.isInfiniteDuration()) strength *= Math.clamp(sight.getDuration() / 30F, 0F, 1F);
                int r = Math.round((color & 255) + (255 - (color & 255)) * strength);
                int g = Math.round(((color >>> 8) & 255) + (255 - ((color >>> 8) & 255)) * strength);
                int b = Math.round(((color >>> 16) & 255) + (255 - ((color >>> 16) & 255)) * strength);
                color = 0xFF000000 | b << 16 | g << 8 | r;
            }
        }
        image.setPixelRGBA(x, y, color);
    }

    @Unique
    private static final OptionInstance<Double> AGARTHA$NO_BRIGHTNESS = new OptionInstance<>("options.gamma",
            OptionInstance.noTooltip(), (caption, value) -> caption, OptionInstance.UnitDouble.INSTANCE, 0.0, value -> { });

    @Redirect(method = "updateLightTexture",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;"))
    private OptionInstance<Double> agartha$darkGuardianWorld(Options options) {
        if (DreamClient.darkLessonWorld() && !DreamClient.hollowLessonWorld()) return AGARTHA$FULL_BRIGHTNESS;
        return (DreamClient.darkGuardianWorld() || DreamClient.hollowLessonWorld()) ? AGARTHA$NO_BRIGHTNESS : options.gamma();
    }
}
