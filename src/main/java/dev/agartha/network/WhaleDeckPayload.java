package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.entity.WhaleDeck;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client: what is built on a whale's deck ({@link WhaleDeck}): all of it, or only the cells that
 * changed (air where a block is gone). {@code contents} is what block entities show, such as a sign's text.
 */
public record WhaleDeckPayload(int whale, int plot, boolean all, List<WhaleDeck.Cell> cells, List<Contents> contents)
        implements CustomPacketPayload {
    public record Contents(BlockPos cell, CompoundTag tag) {
        static final StreamCodec<ByteBuf, Contents> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Contents::cell, ByteBufCodecs.TRUSTED_COMPOUND_TAG, Contents::tag, Contents::new);
    }

    public static final Type<WhaleDeckPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "whale_deck"));
    public static final StreamCodec<ByteBuf, WhaleDeckPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WhaleDeckPayload::whale,
            ByteBufCodecs.VAR_INT, WhaleDeckPayload::plot,
            ByteBufCodecs.BOOL, WhaleDeckPayload::all,
            WhaleDeck.Cell.STREAM_CODEC.apply(ByteBufCodecs.list()), WhaleDeckPayload::cells,
            Contents.STREAM_CODEC.apply(ByteBufCodecs.list()), WhaleDeckPayload::contents,
            WhaleDeckPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
