package dev.agartha.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class AgarthaNetwork {
    private AgarthaNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                CrossingStartedPayload.TYPE,
                CrossingStartedPayload.STREAM_CODEC
        ).playToServer(
                PrepareSpellPayload.TYPE,
                PrepareSpellPayload.STREAM_CODEC,
                PrepareSpellPayload::handle
        ).playToServer(
                QuickCastPayload.TYPE,
                QuickCastPayload.STREAM_CODEC,
                QuickCastPayload::handle
        ).playToServer(
                SaveSpellPayload.TYPE,
                SaveSpellPayload.STREAM_CODEC,
                SaveSpellPayload::handle
        ).playToClient(
                WayshrineStatusPayload.TYPE,
                WayshrineStatusPayload.STREAM_CODEC
        ).playToServer(
                WayshrineActionPayload.TYPE,
                WayshrineActionPayload.STREAM_CODEC,
                WayshrineActionPayload::handle
        );
        event.registrar("1").optional().playToClient(LeylineStatePayload.TYPE, LeylineStatePayload.STREAM_CODEC);
    }
}
