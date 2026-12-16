package dev.agartha.network;

import dev.agartha.Agartha;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client, about once a second while the player is inside Atlantis: the client clears its
 * underwater fog there (see {@code dev.agartha.client.AtlantisView}). It carries nothing; the client
 * drops the clear view a few seconds after the last one.
 */
public record AtlantisViewPayload() implements CustomPacketPayload {
    public static final AtlantisViewPayload INSTANCE = new AtlantisViewPayload();
    public static final Type<AtlantisViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "atlantis_view"));
    public static final StreamCodec<ByteBuf, AtlantisViewPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
