package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.quest.Journal;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client-to-server: the player opened their journal; the server answers with {@link JournalPayload}. */
public record JournalRequestPayload() implements CustomPacketPayload {
    public static final JournalRequestPayload INSTANCE = new JournalRequestPayload();
    public static final Type<JournalRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "journal_request"));
    public static final StreamCodec<FriendlyByteBuf, JournalRequestPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    public static void handle(JournalRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) Journal.send(player);
    }

    @Override
    public Type<JournalRequestPayload> type() {
        return TYPE;
    }
}
