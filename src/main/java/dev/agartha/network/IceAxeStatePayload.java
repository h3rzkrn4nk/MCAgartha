package dev.agartha.network;

import dev.agartha.Agartha;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server acknowledgement of the alternating axe sequence. */
public record IceAxeStatePayload(int sequence, int hand, int cooldown, boolean accepted) implements CustomPacketPayload {
    public static final Type<IceAxeStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "ice_axe_state"));
    public static final StreamCodec<FriendlyByteBuf, IceAxeStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, IceAxeStatePayload::sequence,
            ByteBufCodecs.VAR_INT, IceAxeStatePayload::hand,
            ByteBufCodecs.VAR_INT, IceAxeStatePayload::cooldown,
            ByteBufCodecs.BOOL, IceAxeStatePayload::accepted, IceAxeStatePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
