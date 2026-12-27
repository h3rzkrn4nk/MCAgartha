package dev.agartha.network;

import dev.agartha.Agartha;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client: something happened at a deck cell: a block event such as a chest's lid moving ({@link #BLOCK},
 * its two numbers in {@code a} and {@code b}), a record starting ({@code a} is the song) or stopping, or a sign to
 * be written on by the receiver ({@code a} is 1 for its front).
 */
public record WhaleDeckEventPayload(int whale, int kind, BlockPos cell, int a, int b) implements CustomPacketPayload {
    public static final int BLOCK = 0, RECORD = 1, RECORD_STOPPED = 2, WRITE_SIGN = 3;
    public static final Type<WhaleDeckEventPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "whale_deck_event"));
    public static final StreamCodec<ByteBuf, WhaleDeckEventPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WhaleDeckEventPayload::whale,
            ByteBufCodecs.VAR_INT, WhaleDeckEventPayload::kind,
            BlockPos.STREAM_CODEC, WhaleDeckEventPayload::cell,
            ByteBufCodecs.VAR_INT, WhaleDeckEventPayload::a,
            ByteBufCodecs.VAR_INT, WhaleDeckEventPayload::b,
            WhaleDeckEventPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
