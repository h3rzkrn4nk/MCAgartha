package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntryLight;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugEntryLight.class)
public abstract class DebugEntryLightMixin {
    @ModifyArg(
        method = "display",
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
        method = "display",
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

    @Inject(method = "display", at = @At("TAIL"))
    private void agartha$displayRawClientSkyLight(
        DebugScreenDisplayer displayer,
        Level level,
        LevelChunk clientChunk,
        LevelChunk serverChunk,
        CallbackInfo callback
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel clientLevel = minecraft.level;
        Entity cameraEntity = minecraft.getCameraEntity();
        if (clientLevel == null || cameraEntity == null || !isAgartha(clientLevel)) {
            return;
        }

        BlockPos position = cameraEntity.blockPosition();
        displayer.addToGroup(
            DebugEntryLight.GROUP,
            "Raw Client Sky Light: " + clientLevel.getBrightness(LightLayer.SKY, position)
        );
    }

    private static boolean isAgartha(ClientLevel level) {
        return level != null
            && level.dimension().identifier().equals(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));
    }
}
