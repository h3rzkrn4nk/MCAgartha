package dev.agartha.network;

import dev.agartha.Agartha;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The local player's ice-axe stamina (whole points) and whether it is spent; see dev.agartha.climbing.Climbing. */
public record ClimbingStaminaPayload(int stamina, boolean exhausted) implements CustomPacketPayload {
    public static final Type<ClimbingStaminaPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "climbing_stamina"));
    public static final StreamCodec<FriendlyByteBuf, ClimbingStaminaPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ClimbingStaminaPayload::stamina, ByteBufCodecs.BOOL, ClimbingStaminaPayload::exhausted,
            ClimbingStaminaPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
