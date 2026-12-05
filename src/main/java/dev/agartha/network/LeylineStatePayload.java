package dev.agartha.network;

import dev.agartha.Agartha;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Leyline strength (0..1) where the player stands. Only the server knows the seed the network
 * is hashed from, so it tells each player; the client clears biome fog and atmosphere on lines.
 */
public record LeylineStatePayload(float strength) implements CustomPacketPayload {
    public static final Type<LeylineStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "leyline_state"));
    public static final StreamCodec<ByteBuf, LeylineStatePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, LeylineStatePayload::strength, LeylineStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
