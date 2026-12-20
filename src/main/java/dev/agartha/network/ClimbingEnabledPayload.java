package dev.agartha.network;

import dev.agartha.Agartha;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client climbing behavior state. */
public record ClimbingEnabledPayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<ClimbingEnabledPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "climbing_enabled"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClimbingEnabledPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, ClimbingEnabledPayload::enabled,
                    ClimbingEnabledPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
