package dev.agartha.vril;

import dev.agartha.entity.VrilLight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * A wisp bound by the Binding ritual (Rituals.md, "Binding"): a small light (10) that follows its
 * player. It is a {@link VrilLight} renewed every few seconds while {@link VrilData#wisp} holds,
 * so it is never lost: left behind in another dimension, it returns beside the player.
 */
public final class WispCompanion {
    /** How long one renewal keeps the wisp, in ticks; renewed well before it runs out. */
    private static final int LEASE = 200;
    private static final double FIND_RANGE = 32.0;

    private WispCompanion() {
    }

    /** Makes sure the player's wisp is with them, if they have bound one. */
    public static void ensure(ServerPlayer player) {
        if (!Spells.data(player).wisp() || player.isSpectator() || !player.isAlive()) return;
        ServerLevel level = player.serverLevel();
        var mine = level.getEntitiesOfClass(VrilLight.class, player.getBoundingBox().inflate(FIND_RANGE),
                l -> l.wisp() && l.follows(player.getUUID()));
        if (!mine.isEmpty()) {
            mine.getFirst().extend(LEASE);
            for (int i = 1; i < mine.size(); i++) mine.get(i).discard();
            return;
        }
        VrilLight wisp = VrilLight.following(level, player, LEASE);
        wisp.setWisp(true);
        level.addFreshEntity(wisp);
    }
}
