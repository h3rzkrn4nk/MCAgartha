package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.boss.DangerZone;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Marks the ground of a boss's attack. A zone sent again with the same owner and slot moves there.
 * Without a zone it takes the marking away: the slot's, or all of the owner's with {@link #ALL}.
 */
public record DangerZonePayload(int owner, int slot, DangerZone zone) implements CustomPacketPayload {
    public static final int ALL = -1;
    public static final Type<DangerZonePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "danger_zone"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DangerZonePayload> STREAM_CODEC =
            StreamCodec.of(DangerZonePayload::write, DangerZonePayload::read);

    private static void write(RegistryFriendlyByteBuf buf, DangerZonePayload payload) {
        buf.writeVarInt(payload.owner);
        buf.writeInt(payload.slot);
        DangerZone zone = payload.zone;
        buf.writeBoolean(zone != null);
        if (zone == null) return;
        buf.writeEnum(zone.shape());
        buf.writeEnum(zone.kind());
        buf.writeDouble(zone.x());
        buf.writeDouble(zone.y());
        buf.writeDouble(zone.z());
        buf.writeFloat(zone.inner());
        buf.writeFloat(zone.outer());
        buf.writeFloat(zone.yaw());
        buf.writeFloat(zone.spread());
        buf.writeVarInt(zone.rays());
        buf.writeFloat(zone.grow());
        buf.writeVarInt(zone.ticks());
        buf.writeVarInt(zone.hold());
    }

    private static DangerZonePayload read(RegistryFriendlyByteBuf buf) {
        int owner = buf.readVarInt(), slot = buf.readInt();
        if (!buf.readBoolean()) return new DangerZonePayload(owner, slot, null);
        return new DangerZonePayload(owner, slot, new DangerZone(buf.readEnum(DangerZone.Shape.class), buf.readEnum(DangerZone.Kind.class),
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readVarInt(), buf.readFloat(), buf.readVarInt(), buf.readVarInt()));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
