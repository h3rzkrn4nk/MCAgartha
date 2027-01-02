package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.item.VrilFocusItem.Kind;
import dev.agartha.vril.Spells;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The source shown at the shrine and the chosen destination. The server supplies the spells. */
public record CopySpellsPayload(Kind source, Kind target) implements CustomPacketPayload {
    public static final Type<CopySpellsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "copy_spells"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CopySpellsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeEnum(payload.source());
                buf.writeEnum(payload.target());
            },
            buf -> new CopySpellsPayload(buf.readEnum(Kind.class), buf.readEnum(Kind.class)));

    public static void handle(CopySpellsPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Spells.copySavedSpells(player, payload.source(), payload.target());
        }
    }

    @Override
    public Type<CopySpellsPayload> type() {
        return TYPE;
    }
}
