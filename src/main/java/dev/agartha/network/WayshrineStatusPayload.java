package dev.agartha.network;

import dev.agartha.Agartha;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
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
 * @param kindlingsLeft how many more times this shrine can ever be kindled; -1 while its limit is
 *                      not yet rolled (it is rolled at its first Kindling, once per offered item);
 *                      {@link #UNLIMITED} for the creative-only Debug Wayshrine
 * @param tierGates which high tiers the player has unlocked: bit 0 tier 4 (the Guardian beaten),
 *                  bit {@code 1 + path ordinal} tier 5 for that Path (the faction choice)
 * @param offeringCount how many items lie in the bowl
 * @param shrine the {@link dev.agartha.vril.ShrineType} ordinal: the dialog's colours, name and rest action
 * @param standing the player's standing with the shrine's faction, −100..100
 * @param rows the waking ritual's checklist rows beyond the Kindling's (unlit candles, lanterns,
 *             roots, open sky, the lens, the road travelled, the blood price)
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
        int kindlingsLeft,
        int tierGates,
        int offeringCount,
        int shrine,
        int standing,
        List<Row> rows
) implements CustomPacketPayload {
    /** One checklist row: its text, and 0 pending, 1 met, 2 not met. */
    public record Row(net.minecraft.network.chat.Component label, int state) {}

    public dev.agartha.vril.ShrineType shrineType() {
        return dev.agartha.vril.ShrineType.byOrdinal(shrine);
    }

    /** {@link #kindlingsLeft} of a shrine that never runs out (the most the stream carries). */
    public static final int UNLIMITED = 63;

    public boolean guardianTierOpen() {
        return (tierGates & 1) != 0;
    }

    public boolean factionTierOpen(dev.agartha.vril.VrilPath path) {
        return (tierGates & (1 << (1 + path.ordinal()))) != 0;
    }
    public static final Type<WayshrineStatusPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "wayshrine_status"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WayshrineStatusPayload> STREAM_CODEC =
            StreamCodec.of(WayshrineStatusPayload::encode, WayshrineStatusPayload::decode);

    public static WayshrineStatusPayload gone(BlockPos pos) {
        return new WayshrineStatusPayload(pos, false, false, false, false, false, false, 0F, 0, 0, 0, 0, 0F,
                List.of(), false, false, 0, -1, 0, 0, 0, 0, 0, List.of());
    }

    private static void encode(RegistryFriendlyByteBuf buf, WayshrineStatusPayload p) {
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
        buf.writeVarInt(p.kindlingsLeft + 1);
        buf.writeVarInt(p.tierGates);
        buf.writeVarInt(p.offeringCount);
        buf.writeVarInt(p.shrine);
        buf.writeVarInt(p.standing - dev.agartha.vril.Faction.MIN);
        buf.writeVarInt(Math.min(p.rows.size(), MAX_ROWS));
        for (Row row : p.rows.subList(0, Math.min(p.rows.size(), MAX_ROWS))) {
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, row.label());
            buf.writeByte(row.state());
        }
    }

    private static final int MAX_ROWS = 8;

    private static WayshrineStatusPayload decode(RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int flags = buf.readUnsignedByte();
        float ritualProgress = buf.readFloat();
        int candles = buf.readVarInt(), candlesNeeded = buf.readVarInt();
        int crystals = buf.readVarInt(), crystalsNeeded = buf.readVarInt();
        float vrilCost = buf.readFloat();
        int itemCount = Math.min(buf.readVarInt(), 8);
        List<ResourceLocation> offeringItems = new java.util.ArrayList<>(itemCount);
        for (int i = 0; i < itemCount; i++) offeringItems.add(buf.readResourceLocation());
        int cooldown = buf.readVarInt();
        int meditationTicks = buf.readVarInt() - 1;
        int kindlingsLeft = Math.min(buf.readVarInt(), 64) - 1;
        int tierGates = buf.readVarInt();
        int offeringCount = Math.min(buf.readVarInt(), 64);
        int shrine = buf.readVarInt();
        int standing = buf.readVarInt() + dev.agartha.vril.Faction.MIN;
        int rowCount = Math.min(buf.readVarInt(), MAX_ROWS);
        List<Row> rows = new java.util.ArrayList<>(rowCount);
        for (int i = 0; i < rowCount; i++) {
            rows.add(new Row(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readUnsignedByte()));
        }
        return new WayshrineStatusPayload(pos, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0,
                (flags & 8) != 0, (flags & 16) != 0, (flags & 32) != 0, ritualProgress,
                Math.min(candles, 64), Math.min(candlesNeeded, 64), Math.min(crystals, 64), Math.min(crystalsNeeded, 64),
                vrilCost, List.copyOf(offeringItems), (flags & 64) != 0, (flags & 128) != 0, cooldown, meditationTicks, kindlingsLeft,
                tierGates, offeringCount, shrine, standing, List.copyOf(rows));
    }

    @Override
    public Type<WayshrineStatusPayload> type() {
        return TYPE;
    }
}
