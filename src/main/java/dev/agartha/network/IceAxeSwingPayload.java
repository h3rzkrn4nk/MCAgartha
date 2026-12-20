package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.climbing.Climbing;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The client swung an ice axe on an ice wall (attack: main hand, use: off hand); see Climbing#serverSwing. */
public record IceAxeSwingPayload(boolean offhand, int sequence) implements CustomPacketPayload {
    public static final Type<IceAxeSwingPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "ice_axe_swing"));
    public static final StreamCodec<FriendlyByteBuf, IceAxeSwingPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, IceAxeSwingPayload::offhand,
                    ByteBufCodecs.VAR_INT, IceAxeSwingPayload::sequence, IceAxeSwingPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(IceAxeSwingPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
            Climbing.serverSwing(player, payload.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, payload.sequence());
        }
    }
}
