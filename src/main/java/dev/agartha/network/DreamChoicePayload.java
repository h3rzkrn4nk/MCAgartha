package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.boss.DreamEncounterManager;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Consent: 0 decline, 1 accept. Factions: 2 Keeper, 3 Hollow, 4 Wayfarer, 5 Seeker. 6 requests status. 7 signals a rendered arena. */
public record DreamChoicePayload(UUID session, int choice) implements CustomPacketPayload {
    public static final Type<DreamChoicePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "dream_choice"));
    public static final StreamCodec<FriendlyByteBuf, DreamChoicePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeUUID(p.session()); buf.writeVarInt(p.choice()); },
            buf -> new DreamChoicePayload(buf.readUUID(), buf.readVarInt()));

    public static void handle(DreamChoicePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        if (payload.choice() == 6) DreamEncounterManager.requestStatus(player);
        else if (payload.choice() == 7) DreamEncounterManager.clientReady(player, payload.session());
        else if (payload.choice() >= 0 && payload.choice() <= 5)
            DreamEncounterManager.choose(player, payload.session(), payload.choice());
    }

    @Override
    public Type<DreamChoicePayload> type() { return TYPE; }
}
