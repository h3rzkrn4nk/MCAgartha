package dev.agartha.mixin;

import dev.agartha.entity.WhaleDeckPhysics;
import dev.agartha.entity.WhalePlots;
import java.util.List;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a player writes on a sign of their whale's deck goes to the sign in its plot. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class PlotSignUpdateMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "updateSignText", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(ServerboundSignUpdatePacket packet, List<FilteredText> lines, CallbackInfo ci) {
        // Only from the deck the sign is on.
        if (WhaleDeckPhysics.inPlot(player, packet.getPos()) == null) return;
        ServerLevel plots = player.level().getServer().getLevel(WhalePlots.LEVEL);
        if (plots != null && plots.getBlockEntity(packet.getPos()) instanceof SignBlockEntity sign) {
            sign.updateSignText(player, packet.isFrontText(), lines);
        }
        ci.cancel();
    }
}
