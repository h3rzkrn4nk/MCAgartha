package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.compat.Input;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The movement keys a dreaming client holds (1.21.1 port: 26.1 syncs them itself). */
public record DreamInputPayload(int keys) implements CustomPacketPayload {
    public static final Type<DreamInputPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dream_input"));
    public static final StreamCodec<FriendlyByteBuf, DreamInputPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeByte(p.keys()),
            buf -> new DreamInputPayload(buf.readUnsignedByte()));

    public static void handle(DreamInputPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) Input.receive(player, Input.fromBits(payload.keys()));
    }

    @Override
    public Type<DreamInputPayload> type() { return TYPE; }
}
