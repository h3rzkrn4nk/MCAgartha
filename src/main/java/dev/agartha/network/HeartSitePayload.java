package dev.agartha.network;

import dev.agartha.Agartha;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-to-client, with each chunk of a Heart of the Sun: the column the site is centred on. The
 *  client keeps the air around it clear (see {@code dev.agartha.client.HeartClearing}). */
public record HeartSitePayload(int x, int z) implements CustomPacketPayload {
    public static final Type<HeartSitePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "heart_site"));
    public static final StreamCodec<ByteBuf, HeartSitePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, HeartSitePayload::x, ByteBufCodecs.INT, HeartSitePayload::z, HeartSitePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
