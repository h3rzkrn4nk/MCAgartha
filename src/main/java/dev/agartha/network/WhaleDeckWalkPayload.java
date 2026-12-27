package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.entity.WhaleDeckPhysics;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Where on a whale's deck a player stands, in the whale's frame ({@code whale} −1: on none). A walker's own game
 * tells the server, and the server tells everyone who sees them; {@code player} is only read by them. Sent back
 * to the walker, it puts them there.
 */
public record WhaleDeckWalkPayload(int player, int whale, Vec3 local) implements CustomPacketPayload {
    public static final Type<WhaleDeckWalkPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "whale_deck_walk"));
    public static final StreamCodec<ByteBuf, WhaleDeckWalkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WhaleDeckWalkPayload::player,
            ByteBufCodecs.VAR_INT, WhaleDeckWalkPayload::whale,
            dev.agartha.entity.WhaleDeck.VEC3_CODEC, WhaleDeckWalkPayload::local,
            WhaleDeckWalkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WhaleDeckWalkPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) WhaleDeckPhysics.walked(player, payload);
    }
}
