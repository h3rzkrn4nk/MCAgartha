package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.vril.Spells;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server: a quick-cast key was pressed for saved spell {@code slot} (0-based). The
 * server checks the focus in hand and casts the slot as it would a bound spell ({@link Spells#quickCast}).
 */
public record QuickCastPayload(int slot) implements CustomPacketPayload {
    public static final Type<QuickCastPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "quick_cast"));

    public static final StreamCodec<ByteBuf, QuickCastPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, QuickCastPayload::slot, QuickCastPayload::new);

    public static void handle(QuickCastPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) Spells.quickCast(player, payload.slot());
    }

    @Override
    public Type<QuickCastPayload> type() {
        return TYPE;
    }
}
