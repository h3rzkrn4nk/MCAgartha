package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.agartha.client.CastleSkyLight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.lighting.SkyLightEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Covers both individual light queries and section snapshots used by terrain renderers. */
@Mixin(LightEngine.class)
public abstract class CastleSkyLightMixin {
    @Shadow @Final protected LightChunkGetter chunkSource;

    /** Asked for every corner of every block that is drawn, so it creates no objects. */
    @ModifyReturnValue(method = "getLightValue", at = @At("RETURN"))
    private int agartha$diffuseCastleLight(int light, BlockPos pos) {
        return (Object) this instanceof SkyLightEngine ? CastleSkyLight.light(chunkSource, pos, light) : light;
    }

    @Inject(method = "getDataLayerData", at = @At("RETURN"), cancellable = true)
    private void agartha$diffuseCastleSection(SectionPos section, CallbackInfoReturnable<DataLayer> cir) {
        if ((Object) this instanceof SkyLightEngine) {
            cir.setReturnValue(CastleSkyLight.layer(chunkSource, section, cir.getReturnValue()));
        }
    }

    @Inject(method = "checkBlock", at = @At("HEAD"))
    private void agartha$invalidateCastleColumn(BlockPos pos, CallbackInfo ci) {
        if ((Object) this instanceof SkyLightEngine) CastleSkyLight.invalidate(chunkSource, pos);
    }
}
