package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.vril.Wayshrines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server: the Wayshrine dialog asks for fresh state ({@link #REFRESH}), to begin a
 * meditation ({@link #MEDITATE}) or, on closing, to end one ({@link #STOP}); or, at a kindled
 * shrine, to awaken a Path, raise one a tier, or learn a glyph. The server validates the shrine
 * and the player's reach ({@link Wayshrines#handle}).
 */
public record WayshrineActionPayload(BlockPos pos, int action, int path, int quiet, ResourceLocation glyph)
        implements CustomPacketPayload {
    /** No glyph (every action but {@link #MASTERY} and {@link #SPELL_LEVEL}). */
    public static final ResourceLocation NO_GLYPH = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "none");
    public static final int REFRESH = 0;
    public static final int MEDITATE = 1;
    public static final int STOP = 2;
    /** Awaken the Path {@link #path} (a {@code VrilPath} ordinal). */
    public static final int AWAKEN = 3;
    /** Raise the Path {@link #path} one tier. */
    public static final int LEVEL_UP = 4;
    /** Learn a random glyph; the shrine goes dormant. */
    public static final int LEARN = 5;
    /** Put the shrine out; it needs a new Kindling to burn again. */
    public static final int EXTINGUISH = 6;
    /** Spend attunement on the next max-Vril widening; the shrine goes dormant. */
    public static final int WIDEN = 7;
    /** Reopen the quieted Path {@link #path} (quieting {@link #quiet} if two are active); the
     *  shrine goes dormant. {@link #AWAKEN} also reads {@link #quiet}. */
    public static final int REOPEN = 8;
    /** Make the active Path {@link #path} the primary one; the shrine goes dormant. */
    public static final int PRIMARY = 9;
    /** Buy the next mastery rank of {@link #glyph} with Insight. */
    public static final int MASTERY = 10;
    /** Raise {@link #glyph}'s spell level by one, paid in experience levels. */
    public static final int SPELL_LEVEL = 11;
    /** Respite's second button at a marked Waystone: set the respawn point here. */
    public static final int REST_HERE = 12;
    /** Asks for the list of shrines to travel to ({@link dev.agartha.vril.ShrineTravel}). */
    public static final int TRAVEL = 13;
    /** Asks for the box to name this shrine in, for the travel list. */
    public static final int NAME = 14;

    public WayshrineActionPayload(BlockPos pos, int action) {
        this(pos, action, 0);
    }

    public WayshrineActionPayload(BlockPos pos, int action, int path) {
        this(pos, action, path, 0, NO_GLYPH);
    }

    public static final Type<WayshrineActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "wayshrine_action"));

    public static final StreamCodec<FriendlyByteBuf, WayshrineActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos);
                buf.writeByte(p.action);
                buf.writeByte(p.path);
                buf.writeByte(p.quiet);
                buf.writeResourceLocation(p.glyph);
            },
            buf -> new WayshrineActionPayload(buf.readBlockPos(), buf.readUnsignedByte(), buf.readUnsignedByte(),
                    buf.readUnsignedByte(), buf.readResourceLocation()));

    public static void handle(WayshrineActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) Wayshrines.handle(player, payload);
    }

    @Override
    public Type<WayshrineActionPayload> type() {
        return TYPE;
    }
}
