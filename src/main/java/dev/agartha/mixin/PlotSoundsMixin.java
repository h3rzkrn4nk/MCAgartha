package dev.agartha.mixin;

import dev.agartha.entity.WhalePlots;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sounds, level events and block events in the plots of whale decks reach the people near the whale. */
@Mixin(PlayerList.class)
abstract class PlotSoundsMixin {
    @Inject(method = "broadcast", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(@Nullable Player except, double x, double y, double z, double range, ResourceKey<Level> dimension,
            Packet<?> packet, CallbackInfo ci) {
        if (dimension != WhalePlots.LEVEL) return;
        WhalePlots.forward(x, y, z, range, packet);
        ci.cancel();
    }
}
