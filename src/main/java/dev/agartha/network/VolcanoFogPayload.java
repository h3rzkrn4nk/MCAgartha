package dev.agartha.network;

import dev.agartha.Agartha;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client: a waking volcano, and how it is faring. Only the server knows where the cones stand.
 *
 * @param tip the top of the crater
 * @param reach how far from the tip the ash hangs, in blocks
 * @param strength how thick it is, 0 to 1
 * @param fury how hard the volcano erupts, 0 to 1
 * @param crater the radius of its crater
 */
public record VolcanoFogPayload(BlockPos tip, float reach, float strength, float fury, float crater) implements CustomPacketPayload {
    public static final Type<VolcanoFogPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "volcano_fog"));
    public static final StreamCodec<ByteBuf, VolcanoFogPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, VolcanoFogPayload::tip,
            ByteBufCodecs.FLOAT, VolcanoFogPayload::reach,
            ByteBufCodecs.FLOAT, VolcanoFogPayload::strength,
            ByteBufCodecs.FLOAT, VolcanoFogPayload::fury,
            ByteBufCodecs.FLOAT, VolcanoFogPayload::crater,
            VolcanoFogPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
