package dev.agartha.network;

import dev.agartha.Agartha;
import net.minecraft.network.FriendlyByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the anchors a player (by entity id) is clipped to with the Climbing Clip, oldest
 *  first (empty: unclipped), the one holding them now (the last they passed), with the rope led out from the last one and fixed between them. Sent to the player and to everyone tracking them, who draw the rope. */
public record RopeClipPayload(int entityId, List<BlockPos> anchors, BlockPos active, int ropeOut, int chainRope) implements CustomPacketPayload {
    public static final Type<RopeClipPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "rope_clip"));
    public static final StreamCodec<FriendlyByteBuf, RopeClipPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RopeClipPayload::entityId,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(16)), RopeClipPayload::anchors,
            BlockPos.STREAM_CODEC, RopeClipPayload::active,
            ByteBufCodecs.VAR_INT, RopeClipPayload::ropeOut, ByteBufCodecs.VAR_INT, RopeClipPayload::chainRope,
            RopeClipPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
