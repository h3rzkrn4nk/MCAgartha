package dev.agartha.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class AgarthaNetwork {
    private AgarthaNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                CrossingStartedPayload.TYPE,
                CrossingStartedPayload.STREAM_CODEC
        );
        event.registrar("1").optional().playToClient(LeylineStatePayload.TYPE, LeylineStatePayload.STREAM_CODEC);
    }
}
