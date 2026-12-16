package dev.agartha.vril;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Faction standing changes (Paths and Progression, "Faction standing"; Core Mechanics, "Faction
 * standing and cost"). Every change goes through {@link #change}, which applies the caps the
 * Hollow Path puts on the Keepers and the Wayfarers and tells the player when a level is crossed.
 */
public final class Standing {
    private Standing() {
    }

    /** The standing level the player holds with {@code faction}. */
    public static Faction.Level level(VrilData data, Faction faction) {
        return VrilBalance.standingLevel(data.standing(faction));
    }

    /** Whether the player's standing with the shrine's faction is Hostile: the shrine turns from them. */
    public static boolean shunned(VrilData data, ShrineType shrine) {
        return level(data, shrine.faction()) == Faction.Level.HOSTILE;
    }

    /** The cost factor of an Effect of {@code path} for this player. Pathless glyphs: 1. */
    public static float costFactor(VrilData data, VrilPath path) {
        Faction f = Faction.of(path);
        return f == null ? 1F : VrilBalance.standingCost(data.standing(f));
    }

    /** Changes standing with {@code faction} by {@code delta}, within the caps; returns whether it moved. */
    public static boolean change(ServerPlayer player, Faction faction, int delta) {
        return apply(player, faction, delta, true);
    }

    /** Standing lost for hurting one of a faction's people. Unlike the Hollow's slow wearing away,
     *  this can turn the Wayfarers Hostile whatever Path the player walks. */
    public static boolean harm(ServerPlayer player, Faction faction, int delta) {
        return apply(player, faction, delta, false);
    }

    private static boolean apply(ServerPlayer player, Faction faction, int delta, boolean hollowFloor) {
        VrilData data = Spells.data(player);
        int before = data.standing(faction);
        int after = Math.clamp((long) before + delta, Faction.MIN, Faction.MAX);
        if (delta > 0) {
            int cap = cap(data, faction);
            after = Math.max(before, Math.min(after, cap)); // a cap never lowers standing on its own
        } else if (hollowFloor && delta < 0 && faction == Faction.WAYFARERS && data.active(VrilPath.HOLLOW)) {
            // The Hollow wears Wayfarer standing down only to Distrusted, never to Hostile.
            after = Math.max(after, Math.min(before, VrilBalance.HOSTILE + 1));
        }
        if (after == before) return false;
        Faction.Level was = VrilBalance.standingLevel(before), now = VrilBalance.standingLevel(after);
        data.setStanding(faction, after);
        if (was != now) {
            player.sendSystemMessage(Component.translatable("message.agartha.standing.changed",
                    Component.translatable("faction.agartha." + faction.getSerializedName()),
                    Component.translatable(now.key())));
        }
        return true;
    }

    /** Sets standing outright (the debug command); no caps. */
    public static void set(ServerPlayer player, Faction faction, int value) {
        Spells.data(player).setStanding(faction, value);
        Spells.sync(player);
    }

    /** The highest {@code faction} standing can rise to for this player. */
    static int cap(VrilData data, Faction faction) {
        if (faction == Faction.KEEPERS) {
            return VrilBalance.keeperStandingCap(data.active(VrilPath.HOLLOW), data.stage());
        }
        return Faction.MAX;
    }

    /** A Hollow cast: −1 Wayfarer standing while it is above Distrusted, and −1 Keeper standing if
     *  a Keeper (one of their people, or a villager in Agartha) is within sight. */
    public static void onHollowCast(ServerPlayer player) {
        VrilData data = Spells.data(player);
        if (level(data, Faction.WAYFARERS).ordinal() > Faction.Level.DISTRUSTED.ordinal()) {
            change(player, Faction.WAYFARERS, VrilBalance.STANDING_HOLLOW_CAST);
        }
        boolean witnessed = !player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.AbstractVillager.class,
                player.getBoundingBox().inflate(VrilBalance.KEEPER_WITNESS_RANGE),
                v -> v.hasLineOfSight(player)).isEmpty()
                || !player.level().getEntitiesOfClass(dev.agartha.npc.VaelNpc.class,
                player.getBoundingBox().inflate(VrilBalance.KEEPER_WITNESS_RANGE),
                npc -> npc.faction(player.serverLevel()) == Faction.KEEPERS && npc.hasLineOfSight(player)).isEmpty();
        if (witnessed) change(player, Faction.KEEPERS, VrilBalance.STANDING_HOLLOW_CAST);
    }
}
