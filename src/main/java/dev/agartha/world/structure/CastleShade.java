package dev.agartha.world.structure;

import dev.agartha.Agartha;
import dev.agartha.network.CastleShadePayload;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Sends bounds from saved structure starts, including castles in existing worlds. */
public final class CastleShade {
    private static final ResourceLocation CASTLE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "castle_in_the_sky");

    public static void register() { NeoForge.EVENT_BUS.addListener(CastleShade::sent); }

    private static void sent(ChunkWatchEvent.Sent event) {
        if (!event.getLevel().dimension().location().toString().equals("agartha:agartha")) return;
        var registry = event.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var entry : event.getChunk().getAllStarts().entrySet()) {
            if (CASTLE.equals(registry.getKey(entry.getKey())) && entry.getValue().isValid()) {
                PacketDistributor.sendToPlayer(event.getPlayer(), new CastleShadePayload(
                        event.getPos().x, event.getPos().z, entry.getValue().getBoundingBox().minY()));
                return;
            }
        }
    }
}
