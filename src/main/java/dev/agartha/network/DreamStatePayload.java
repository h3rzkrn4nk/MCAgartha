package dev.agartha.network;

import dev.agartha.Agartha;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-authoritative dream snapshot. Ticks are elapsed state ticks; exposure is a 0..1 fraction; completed is the four-trial bitmask. */
public record DreamStatePayload(UUID session, String state, String stage, String text, int ticks, int phase,
        float exposure, boolean debug, boolean visualEffects, int completed, boolean victory, String faction) implements CustomPacketPayload {
    public static final Type<DreamStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dream_state"));
    public static final StreamCodec<FriendlyByteBuf, DreamStatePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.session());
                buf.writeUtf(p.state(), 64);
                buf.writeUtf(p.stage(), 64);
                buf.writeUtf(p.text(), 4096);
                buf.writeVarInt(p.ticks());
                buf.writeVarInt(p.phase());
                buf.writeFloat(p.exposure());
                buf.writeBoolean(p.debug());
                buf.writeBoolean(p.visualEffects());
                buf.writeVarInt(p.completed());
                buf.writeBoolean(p.victory());
                buf.writeUtf(p.faction(), 64);
            },
            buf -> new DreamStatePayload(buf.readUUID(), buf.readUtf(64), buf.readUtf(64), buf.readUtf(4096),
                    buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readBoolean(), buf.readBoolean(),
                    buf.readVarInt(), buf.readBoolean(), buf.readUtf(64)));

    @Override
    public Type<DreamStatePayload> type() { return TYPE; }
}
