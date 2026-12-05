package dev.agartha.network;

import dev.agartha.Agartha;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client: a Wayshrine as its dialog shows it (see {@code dev.agartha.vril.Wayshrines}).
 * Sent when a player uses the shrine ({@code open}) and in answer to the dialog's polls.
 *
 * @param present false when the shrine is gone or out of reach: the dialog closes
 * @param kindling whether a Kindling ritual is defined (the rest of the dormant fields are 0 if not)
 * @param ritualProgress the running Kindling's progress, 0..1; 0 when none runs
 * @param meditationCooldown ticks until this player may meditate again
 * @param meditationTicks ticks this player has meditated here so far; -1 when not meditating here
 * @param kindlingsLeft how many more times this shrine can ever be kindled
 */
public record WayshrineStatusPayload(
        BlockPos pos,
        boolean open,
        boolean present,
        boolean lit,
        boolean kindling,
        boolean bowl,
        boolean offering,
        float ritualProgress,
        int candles,
        int candlesNeeded,
        int crystals,
        int crystalsNeeded,
        float vrilCost,
        List<ResourceLocation> offeringItems,
        boolean needsField,
        boolean fieldOk,
        int meditationCooldown,
        int meditationTicks,
        int kindlingsLeft
) implements CustomPacketPayload {
    public static final Type<WayshrineStatusPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "wayshrine_status"));

    public static final StreamCodec<FriendlyByteBuf, WayshrineStatusPayload> STREAM_CODEC =
            StreamCodec.of(WayshrineStatusPayload::encode, WayshrineStatusPayload::decode);

    public static WayshrineStatusPayload gone(BlockPos pos) {
        return new WayshrineStatusPayload(pos, false, false, false, false, false, false, 0F, 0, 0, 0, 0, 0F,
                List.of(), false, false, 0, -1, 0);
    }

    private static void encode(FriendlyByteBuf buf, WayshrineStatusPayload p) {
        buf.writeBlockPos(p.pos);
        int flags = (p.open ? 1 : 0) | (p.present ? 2 : 0) | (p.lit ? 4 : 0) | (p.kindling ? 8 : 0)
                | (p.bowl ? 16 : 0) | (p.offering ? 32 : 0) | (p.needsField ? 64 : 0) | (p.fieldOk ? 128 : 0);
        buf.writeByte(flags);
        buf.writeFloat(p.ritualProgress);
        buf.writeVarInt(p.candles);
        buf.writeVarInt(p.candlesNeeded);
        buf.writeVarInt(p.crystals);
        buf.writeVarInt(p.crystalsNeeded);
        buf.writeFloat(p.vrilCost);
        buf.writeVarInt(p.offeringItems.size());
        p.offeringItems.forEach(buf::writeResourceLocation);
        buf.writeVarInt(p.meditationCooldown);
        buf.writeVarInt(p.meditationTicks + 1);
        buf.writeVarInt(p.kindlingsLeft);
    }

    private static WayshrineStatusPayload decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int flags = buf.readUnsignedByte();
        float ritualProgress = buf.readFloat();
        int candles = buf.readVarInt(), candlesNeeded = buf.readVarInt();
        int crystals = buf.readVarInt(), crystalsNeeded = buf.readVarInt();
        float vrilCost = buf.readFloat();
        int offeringCount = Math.min(buf.readVarInt(), 8);
        List<ResourceLocation> offeringItems = new java.util.ArrayList<>(offeringCount);
        for (int i = 0; i < offeringCount; i++) offeringItems.add(buf.readResourceLocation());
        int cooldown = buf.readVarInt();
        int meditationTicks = buf.readVarInt() - 1;
        int kindlingsLeft = Math.min(buf.readVarInt(), 64);
        return new WayshrineStatusPayload(pos, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0,
                (flags & 8) != 0, (flags & 16) != 0, (flags & 32) != 0, ritualProgress,
                Math.min(candles, 64), Math.min(candlesNeeded, 64), Math.min(crystals, 64), Math.min(crystalsNeeded, 64),
                vrilCost, List.copyOf(offeringItems), (flags & 64) != 0, (flags & 128) != 0, cooldown, meditationTicks, kindlingsLeft);
    }

    @Override
    public Type<WayshrineStatusPayload> type() {
        return TYPE;
    }
}
