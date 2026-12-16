package dev.agartha.network;

import dev.agartha.Agartha;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The lower edge of a castle tile in a chunk the client has just received. */
public record CastleShadePayload(int chunkX, int chunkZ, int bottomY) implements CustomPacketPayload {
    public static final Type<CastleShadePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "castle_shade"));
    public static final StreamCodec<ByteBuf, CastleShadePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, CastleShadePayload::chunkX, ByteBufCodecs.INT, CastleShadePayload::chunkZ,
            ByteBufCodecs.INT, CastleShadePayload::bottomY, CastleShadePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
