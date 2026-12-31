package dev.agartha.boss;

import dev.agartha.network.DangerZonePayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** One boss's ground markings, sent to everyone near enough to see them. */
public final class DangerZones {
    /** Farther than any arena is wide. */
    private static final double SEEN_FROM = 112;
    /** Slots below this belong to markings that move; {@link #mark} hands out the ones above. */
    private static final int FIXED = 16;
    private final ServerLevel level;
    private final int owner;
    private int next = FIXED;
    private double x, y, z;
    private boolean any;

    public DangerZones(ServerLevel level, int owner) {
        this.level = level;
        this.owner = owner;
    }

    /** Marks a blow and returns its slot, to take it back with {@link #remove}. */
    public int mark(DangerZone zone) {
        int slot = next++;
        set(slot, zone);
        return slot;
    }

    /** Puts a marking in a slot of the caller's own, below {@link #FIXED}, moving what was there. */
    public void set(int slot, DangerZone zone) {
        x = zone.x(); y = zone.y(); z = zone.z();
        any = true;
        send(new DangerZonePayload(owner, slot, zone));
    }

    public void remove(int slot) { if (any) send(new DangerZonePayload(owner, slot, null)); }

    public void clear() {
        if (!any) return;
        send(new DangerZonePayload(owner, DangerZonePayload.ALL, null));
        any = false;
    }

    private void send(DangerZonePayload payload) {
        for (ServerPlayer player : level.players())
            if (player.distanceToSqr(x, y, z) < SEEN_FROM * SEEN_FROM && player.connection.hasChannel(payload)) PacketDistributor.sendToPlayer(player, payload);
    }
}
