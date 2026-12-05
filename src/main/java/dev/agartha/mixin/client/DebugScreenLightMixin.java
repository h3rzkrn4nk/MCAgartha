package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The F3 "Client Light" line in Agartha shows the sky light the timeline lets through (the
 * effective level after this hour's darkening), as 26.1's light debug entry did, with the raw
 * client sky light on a line of its own.
 */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenLightMixin {
    @ModifyArg(
        method = "getGameInformation",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/lighting/LevelLightEngine;getRawBrightness(Lnet/minecraft/core/BlockPos;I)I"
        ),
        index = 1
    )
    private int agartha$applySkyDarken(int ambientDarkness) {
        ClientLevel clientLevel = Minecraft.getInstance().level;
        return isAgartha(clientLevel) ? clientLevel.getSkyDarken() : ambientDarkness;
    }

    @Redirect(
        method = "getGameInformation",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBrightness(Lnet/minecraft/world/level/LightLayer;Lnet/minecraft/core/BlockPos;)I",
            ordinal = 0
        )
    )
    private int agartha$displayEffectiveSkyLight(ClientLevel clientLevel, LightLayer layer, BlockPos position) {
        int rawSkyLight = clientLevel.getBrightness(layer, position);
        return isAgartha(clientLevel) && layer == LightLayer.SKY
            ? Math.max(0, rawSkyLight - clientLevel.getSkyDarken())
            : rawSkyLight;
    }

    @Inject(method = "getGameInformation", at = @At("RETURN"))
    private void agartha$displayRawClientSkyLight(CallbackInfoReturnable<List<String>> callback) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel clientLevel = minecraft.level;
        Entity cameraEntity = minecraft.getCameraEntity();
        if (clientLevel == null || cameraEntity == null || !isAgartha(clientLevel)) {
            return;
        }
        BlockPos position = cameraEntity.blockPosition();
        callback.getReturnValue().add("Raw Client Sky Light: " + clientLevel.getBrightness(LightLayer.SKY, position));
    }

    private static boolean isAgartha(ClientLevel level) {
        return level != null
            && level.dimension().location().equals(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));
    }
}
