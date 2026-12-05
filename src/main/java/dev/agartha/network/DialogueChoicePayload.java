package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.npc.Dialogues;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server: the player picked the {@code index}-th choice shown in the dialogue, or
 * closed it ({@link #CLOSED}). The server checks it against what it showed ({@link Dialogues#choose}).
 */
public record DialogueChoicePayload(int index) implements CustomPacketPayload {
    public static final int CLOSED = -1;

    public static final Type<DialogueChoicePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dialogue_choice"));

    public static final StreamCodec<FriendlyByteBuf, DialogueChoicePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeVarInt(p.index + 1),
            buf -> new DialogueChoicePayload(buf.readVarInt() - 1));

    public static void handle(DialogueChoicePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) Dialogues.choose(player, payload.index);
    }

    @Override
    public Type<DialogueChoicePayload> type() {
        return TYPE;
    }
}
