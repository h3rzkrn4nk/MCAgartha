package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.entity.SkyWhale;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server: the player aimed at a deck cell (local, y = −1 for the deck itself) and pressed attack
 * ({@code breaks}) or use, striking {@code face} at the local point {@code at}. What using does is the
 * server's to say.
 */
public record WhaleDeckActionPayload(int whale, boolean breaks, BlockPos cell, Direction face, Vec3 at)
        implements CustomPacketPayload {
    public static final Type<WhaleDeckActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "whale_deck_action"));
    public static final StreamCodec<ByteBuf, WhaleDeckActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WhaleDeckActionPayload::whale,
            ByteBufCodecs.BOOL, WhaleDeckActionPayload::breaks,
            BlockPos.STREAM_CODEC, WhaleDeckActionPayload::cell,
            Direction.STREAM_CODEC, WhaleDeckActionPayload::face,
            dev.agartha.entity.WhaleDeck.VEC3_CODEC, WhaleDeckActionPayload::at,
            WhaleDeckActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WhaleDeckActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator()
                && player.level().getEntity(payload.whale()) instanceof SkyWhale whale) {
            whale.deckAction(player, payload);
        }
    }
}
