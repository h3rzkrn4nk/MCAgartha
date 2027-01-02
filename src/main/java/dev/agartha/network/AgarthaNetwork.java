package dev.agartha.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class AgarthaNetwork {
    private AgarthaNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // Prepared spell profiles change the player attachment's wire format.
        event.registrar("2").playToClient(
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
                VrilActionPayload.TYPE,
                VrilActionPayload.STREAM_CODEC,
                VrilActionPayload::handle
        ).playToServer(
                SaveSpellPayload.TYPE,
                SaveSpellPayload.STREAM_CODEC,
                SaveSpellPayload::handle
        ).playToServer(
                CopySpellsPayload.TYPE,
                CopySpellsPayload.STREAM_CODEC,
                CopySpellsPayload::handle
        ).playToClient(
                WayshrineStatusPayload.TYPE,
                WayshrineStatusPayload.STREAM_CODEC
        ).playToServer(
                WayshrineActionPayload.TYPE,
                WayshrineActionPayload.STREAM_CODEC,
                WayshrineActionPayload::handle
        ).playToClient(
                DialoguePayload.TYPE,
                DialoguePayload.STREAM_CODEC
        ).playToServer(
                DialogueChoicePayload.TYPE,
                DialogueChoicePayload.STREAM_CODEC,
                DialogueChoicePayload::handle
        ).playToClient(
                JournalPayload.TYPE,
                JournalPayload.STREAM_CODEC
        ).playToServer(
                JournalRequestPayload.TYPE,
                JournalRequestPayload.STREAM_CODEC,
                JournalRequestPayload::handle
        ).playToClient(
                DreamStatePayload.TYPE,
                DreamStatePayload.STREAM_CODEC
        ).playToServer(
                DreamChoicePayload.TYPE,
                DreamChoicePayload.STREAM_CODEC,
                DreamChoicePayload::handle
        );
        event.registrar("1").optional().playToClient(LeylineStatePayload.TYPE, LeylineStatePayload.STREAM_CODEC);
        event.registrar("1").optional().playToClient(WeatherOrderPayload.TYPE, WeatherOrderPayload.STREAM_CODEC);
        event.registrar("1").optional().playToClient(VolcanoFogPayload.TYPE, VolcanoFogPayload.STREAM_CODEC);
        event.registrar("1").playToClient(CastleShadePayload.TYPE, CastleShadePayload.STREAM_CODEC);
        event.registrar("2").playToClient(ClimbingStaminaPayload.TYPE, ClimbingStaminaPayload.STREAM_CODEC)
                .playToClient(ClimbingEnabledPayload.TYPE, ClimbingEnabledPayload.STREAM_CODEC)
                .playToServer(IceAxeSwingPayload.TYPE, IceAxeSwingPayload.STREAM_CODEC, IceAxeSwingPayload::handle)
                .playToClient(RopeClipPayload.TYPE, RopeClipPayload.STREAM_CODEC)
                .playToClient(IceAxeStatePayload.TYPE, IceAxeStatePayload.STREAM_CODEC);
        event.registrar("1").optional().playToClient(AtlantisViewPayload.TYPE, AtlantisViewPayload.STREAM_CODEC);
        event.registrar("1").optional().playToClient(HeartSitePayload.TYPE, HeartSitePayload.STREAM_CODEC);
        event.registrar("1").playToClient(DangerZonePayload.TYPE, DangerZonePayload.STREAM_CODEC);
        event.registrar("2").playToClient(WhaleDeckPayload.TYPE, WhaleDeckPayload.STREAM_CODEC)
                .playToClient(WhaleDeckEventPayload.TYPE, WhaleDeckEventPayload.STREAM_CODEC)
                .playBidirectional(WhaleDeckWalkPayload.TYPE, WhaleDeckWalkPayload.STREAM_CODEC, WhaleDeckWalkPayload::handle)
                .playToServer(WhaleDeckActionPayload.TYPE, WhaleDeckActionPayload.STREAM_CODEC, WhaleDeckActionPayload::handle);
    }
}
