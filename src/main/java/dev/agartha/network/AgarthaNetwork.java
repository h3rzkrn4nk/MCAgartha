package dev.agartha.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class AgarthaNetwork {
    private AgarthaNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // Prepared spell profiles change the player attachment's wire format.
        event.registrar("2").playToClient(
                CrossingStartedPayload.TYPE,
                CrossingStartedPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.CrossingAnimation.onPayload(payload))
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
        ).playToClient(
                WayshrineStatusPayload.TYPE,
                WayshrineStatusPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.vril.WayshrineScreen.onStatus(payload))
        ).playToServer(
                WayshrineActionPayload.TYPE,
                WayshrineActionPayload.STREAM_CODEC,
                WayshrineActionPayload::handle
        ).playToClient(
                DialoguePayload.TYPE,
                DialoguePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.npc.DialogueScreen.onPayload(payload))
        ).playToServer(
                DialogueChoicePayload.TYPE,
                DialogueChoicePayload.STREAM_CODEC,
                DialogueChoicePayload::handle
        ).playToClient(
                JournalPayload.TYPE,
                JournalPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.quest.JournalScreen.onPayload(payload))
        ).playToServer(
                JournalRequestPayload.TYPE,
                JournalRequestPayload.STREAM_CODEC,
                JournalRequestPayload::handle
        ).playToClient(
                DreamStatePayload.TYPE,
                DreamStatePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.dream.DreamClient.receive(payload))
        ).playToServer(
                DreamChoicePayload.TYPE,
                DreamChoicePayload.STREAM_CODEC,
                DreamChoicePayload::handle
        ).playToServer(
                DreamInputPayload.TYPE,
                DreamInputPayload.STREAM_CODEC,
                DreamInputPayload::handle
        );
        event.registrar("1").optional().playToClient(LeylineStatePayload.TYPE, LeylineStatePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.LeylineClearing.onPayload(payload)));
        event.registrar("1").optional().playToClient(WeatherOrderPayload.TYPE, WeatherOrderPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.world.weather.RegionalWeather.force(
                        dev.agartha.world.weather.RegionalWeather.Kind.values()[payload.kind()], payload.on(), payload.until())));
        event.registrar("1").playToClient(ShrineTravelPayload.TYPE, ShrineTravelPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.vril.ShrineTravelScreen.open(payload)));
        event.registrar("1").playToClient(ShrineNamePayload.TYPE, ShrineNamePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.vril.ShrineNameScreen.open(payload)));
        event.registrar("1").playToClient(CastleShadePayload.TYPE, CastleShadePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.CastleSkyLight.receive(payload)));
        event.registrar("2").playToClient(ClimbingStaminaPayload.TYPE, ClimbingStaminaPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    dev.agartha.climbing.Climbing.clientStamina = payload.stamina();
                    dev.agartha.climbing.Climbing.clientExhausted = payload.exhausted();
                }))
                .playToClient(ClimbingEnabledPayload.TYPE, ClimbingEnabledPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                dev.agartha.climbing.Climbing.clientEnabled = payload.enabled()))
                .playToServer(IceAxeSwingPayload.TYPE, IceAxeSwingPayload.STREAM_CODEC, IceAxeSwingPayload::handle)
                .playToClient(RopeClipPayload.TYPE, RopeClipPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                dev.agartha.climbing.RopeClip.receive(payload.entityId(),
                                        net.minecraft.client.Minecraft.getInstance().player != null
                                                && net.minecraft.client.Minecraft.getInstance().player.getId() == payload.entityId(),
                                        payload.anchors(), payload.active(), payload.ropeOut(), payload.chainRope())))
                .playToClient(IceAxeStatePayload.TYPE, IceAxeStatePayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            var level = net.minecraft.client.Minecraft.getInstance().level;
                            if (level == null || payload.accepted()) return;
                            dev.agartha.climbing.Climbing.CLIENT_SWINGS.reconcile(
                                    payload.hand(), payload.cooldown(), level.getGameTime());
                        }));
        event.registrar("1").optional().playToClient(AtlantisViewPayload.TYPE, AtlantisViewPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.AtlantisView.receive(payload)));
        event.registrar("1").optional().playToClient(HeartSitePayload.TYPE, HeartSitePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.HeartClearing.receive(payload)));
        event.registrar("1").optional().playToClient(VolcanoFogPayload.TYPE, VolcanoFogPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.VolcanoFog.receive(payload)));
        event.registrar("1").playToClient(DangerZonePayload.TYPE, DangerZonePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.DangerZoneRenderer.receive(payload)));
        event.registrar("2").playToClient(WhaleDeckPayload.TYPE, WhaleDeckPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> dev.agartha.client.WhaleDeckClient.show(payload)))
                .playToClient(WhaleDeckEventPayload.TYPE, WhaleDeckEventPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> dev.agartha.client.WhaleDeckClient.happened(payload)))
                .playBidirectional(WhaleDeckWalkPayload.TYPE, WhaleDeckWalkPayload.STREAM_CODEC,
                        new net.neoforged.neoforge.network.handling.DirectionalPayloadHandler<>(
                                (payload, context) -> context.enqueueWork(() -> dev.agartha.client.WhaleDeckClient.walked(payload)),
                                WhaleDeckWalkPayload::handle))
                .playToServer(WhaleDeckActionPayload.TYPE, WhaleDeckActionPayload.STREAM_CODEC, WhaleDeckActionPayload::handle);
    }
}
