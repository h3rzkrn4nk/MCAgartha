package dev.agartha.compat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.player.Player;

/**
 * Stands in for 26.1's {@code net.minecraft.world.entity.player.Input}: the movement keys a
 * client holds. 1.21.1 servers only learn a player's keys while riding, so dream clients send
 * theirs every tick ({@link dev.agartha.network.DreamInputPayload}); {@link #last} reads them,
 * as 26.1's {@code ServerPlayer.getLastClientInput()} did.
 */
public record Input(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean shift,
                    boolean sprint) {
    public static final Input EMPTY = new Input(false, false, false, false, false, false, false);
    private static final Map<UUID, Input> LAST = new ConcurrentHashMap<>();

    public static Input last(Player player) {
        return LAST.getOrDefault(player.getUUID(), EMPTY);
    }

    public static void receive(Player player, Input input) {
        LAST.put(player.getUUID(), input);
    }

    public static void forget(Player player) {
        LAST.remove(player.getUUID());
    }

    public int bits() {
        return (forward ? 1 : 0) | (backward ? 2 : 0) | (left ? 4 : 0) | (right ? 8 : 0) | (jump ? 16 : 0)
                | (shift ? 32 : 0) | (sprint ? 64 : 0);
    }

    public static Input fromBits(int bits) {
        return new Input((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0,
                (bits & 32) != 0, (bits & 64) != 0);
    }
}
