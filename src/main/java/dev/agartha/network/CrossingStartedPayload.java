package dev.agartha.network;

import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client payload that drives the crossing lifecycle.
 *
 * <p>A single crossing is identified by a monotonic {@code session} id so the client can drop
 * stale packets from a previous, superseded crossing. The {@code lifecycle} field says what the
 * client should do; the {@code phase} field carries the Maw animation sub-phase (visual only).
 *
 * <p>{@code durationTicks} is exclusively the animation duration. Destination preparation progress
 * is carried separately in {@code progress}/{@code totalChunks}/{@code completedChunks}.
 */
public record CrossingStartedPayload(
        int session,
        int lifecycle,
        int phase,
        int durationTicks,
        boolean firstCrossing,
        boolean returning,
        boolean mawCrossing,
        float initialFallSpeed,
        boolean originalNoGravity,
        int progress,
        int totalChunks,
        List<Long> completedChunks,
        String targetDimension,
        int centerChunkX,
        int centerChunkZ
)
        implements CustomPacketPayload {
    /** Begin or continue the crossing animation (carries {@code phase} + {@code durationTicks}). */
    public static final int LIFECYCLE_START = 0;
    /** Open the loading screen and begin destination preparation. */
    public static final int LIFECYCLE_PREPARE = 1;
    /** Update destination preparation progress and the set of ready chunks. */
    public static final int LIFECYCLE_PROGRESS = 2;
    /** Destination is ready: close the loading screen and (for Maw) start the arrival animation. */
    public static final int LIFECYCLE_ARRIVE = 3;
    /** Terminal failure/cancel: close the loading screen and restore state. */
    public static final int LIFECYCLE_CANCEL = 4;

    /** Standard (non-Maw) crossing animation. */
    public static final int PHASE_STANDARD = 0;
    /** Maw descent animation. */
    public static final int PHASE_MAW_DESCENT = 1;
    /** Maw fade-to-black before transfer. */
    public static final int PHASE_MAW_FADE_OUT = 2;
    /** Maw fade-from-black after transfer. */
    public static final int PHASE_MAW_FADE_IN = 3;

    public static final Type<CrossingStartedPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "crossing_started")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CrossingStartedPayload> STREAM_CODEC =
            StreamCodec.of(CrossingStartedPayload::encode, CrossingStartedPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, CrossingStartedPayload p) {
        buf.writeVarInt(p.session());
        buf.writeVarInt(p.lifecycle());
        buf.writeVarInt(p.phase());
        buf.writeVarInt(p.durationTicks());
        buf.writeBoolean(p.firstCrossing());
        buf.writeBoolean(p.returning());
        buf.writeBoolean(p.mawCrossing());
        buf.writeFloat(p.initialFallSpeed());
        buf.writeBoolean(p.originalNoGravity());
        buf.writeVarInt(p.progress());
        buf.writeVarInt(p.totalChunks());
        buf.writeVarInt(p.completedChunks().size());
        for (long chunk : p.completedChunks()) {
            buf.writeVarLong(chunk);
        }
        buf.writeUtf(p.targetDimension());
        buf.writeVarInt(p.centerChunkX());
        buf.writeVarInt(p.centerChunkZ());
    }

    private static CrossingStartedPayload decode(RegistryFriendlyByteBuf buf) {
        int session = buf.readVarInt();
        int lifecycle = buf.readVarInt();
        int phase = buf.readVarInt();
        int durationTicks = buf.readVarInt();
        boolean firstCrossing = buf.readBoolean();
        boolean returning = buf.readBoolean();
        boolean mawCrossing = buf.readBoolean();
        float initialFallSpeed = buf.readFloat();
        boolean originalNoGravity = buf.readBoolean();
        int progress = buf.readVarInt();
        int totalChunks = buf.readVarInt();
        int chunkCount = buf.readVarInt();
        List<Long> completedChunks = new ArrayList<>(Math.max(0, chunkCount));
        for (int i = 0; i < chunkCount; i++) {
            completedChunks.add(buf.readVarLong());
        }
        String targetDimension = buf.readUtf();
        int centerChunkX = buf.readVarInt();
        int centerChunkZ = buf.readVarInt();
        return new CrossingStartedPayload(
                session,
                lifecycle,
                phase,
                durationTicks,
                firstCrossing,
                returning,
                mawCrossing,
                initialFallSpeed,
                originalNoGravity,
                progress,
                totalChunks,
                completedChunks,
                targetDimension,
                centerChunkX,
                centerChunkZ
        );
    }

    // --- Factory helpers (server side) ---

    public static CrossingStartedPayload start(
            int session,
            int phase,
            int durationTicks,
            boolean firstCrossing,
            boolean returning,
            boolean mawCrossing,
            float initialFallSpeed,
            boolean originalNoGravity,
            String targetDimension
    ) {
        return new CrossingStartedPayload(
                session, LIFECYCLE_START, phase, durationTicks,
                firstCrossing, returning, mawCrossing, initialFallSpeed, originalNoGravity,
                -1, 0, List.of(), targetDimension, 0, 0
        );
    }

    public static CrossingStartedPayload prepare(int session, int totalChunks, int centerChunkX, int centerChunkZ) {
        return new CrossingStartedPayload(
                session, LIFECYCLE_PREPARE, PHASE_STANDARD, 0,
                false, false, false, 0.0F, false,
                0, totalChunks, List.of(), "", centerChunkX, centerChunkZ
        );
    }

    public static CrossingStartedPayload progress(int session, int progress, int totalChunks, List<Long> completedChunks) {
        return new CrossingStartedPayload(
                session, LIFECYCLE_PROGRESS, PHASE_STANDARD, 0,
                false, false, false, 0.0F, false,
                progress, totalChunks, completedChunks, "", 0, 0
        );
    }

    public static CrossingStartedPayload arrive(
            int session,
            int phase,
            int durationTicks,
            boolean firstCrossing,
            boolean returning,
            boolean mawCrossing,
            boolean originalNoGravity,
            String targetDimension
    ) {
        return new CrossingStartedPayload(
                session, LIFECYCLE_ARRIVE, phase, durationTicks,
                firstCrossing, returning, mawCrossing, 0.0F, originalNoGravity,
                100, 0, List.of(), targetDimension, 0, 0
        );
    }

    public static CrossingStartedPayload cancel(int session) {
        return new CrossingStartedPayload(
                session, LIFECYCLE_CANCEL, PHASE_STANDARD, 0,
                false, false, false, 0.0F, false,
                -1, 0, List.of(), "", 0, 0
        );
    }

    // --- Chunk coordinate packing ---

    public static long packChunk(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xffffffffL);
    }

    public static int unpackChunkX(long packed) {
        return (int) (packed >> 32);
    }

    public static int unpackChunkZ(long packed) {
        return (int) packed;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
