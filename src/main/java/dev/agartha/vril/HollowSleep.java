package dev.agartha.vril;

import dev.agartha.entity.WhalePlots;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.ClockAdjustment;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/**
 * An active Hollow Path turns the sleeper's day around: they sleep only while it is light,
 * and a day's sleep carries the world on to nightfall. Dreams come on any sleep
 * ({@link dev.agartha.boss.DreamEncounterManager}), so theirs come by day. Only beds that follow
 * the sun (the Overworld's "when dark" rule) are turned around; other rules are left alone.
 */
public final class HollowSleep {
    private HollowSleep() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CanPlayerSleepEvent.class, HollowSleep::canStart);
        NeoForge.EVENT_BUS.addListener(CanContinueSleepingEvent.class, HollowSleep::canContinue);
        NeoForge.EVENT_BUS.addListener(SleepFinishedTimeEvent.class, HollowSleep::finished);
    }

    public static boolean daySleeper(Player player) {
        return Spells.data(player).active(VrilPath.HOLLOW);
    }

    private static BedRule rule(Level level, BlockPos pos) {
        return level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, pos);
    }

    /** Whether sleeping here follows the sun. */
    private static boolean followsSun(BedRule rule) {
        return rule.canSleep() == BedRule.Rule.WHEN_DARK;
    }

    public static Player.BedSleepingProblem deckProblem(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.level();
        BedRule rule = rule(level, at);
        if (followsSun(rule) && daySleeper(player)) {
            return level.isBrightOutside() ? null : new Player.BedSleepingProblem(
                    Component.translatable("message.agartha.hollow.sleep_by_day"));
        }
        return rule.canSleep(level) ? null : rule.asProblem();
    }

    private static void canStart(CanPlayerSleepEvent e) {
        ServerPlayer p = e.getEntity();
        if (!daySleeper(p)) return;
        BedRule rule = rule(e.getLevel(), e.getPos());
        if (!followsSun(rule)) return;
        Player.BedSleepingProblem problem = e.getProblem();
        if (e.getLevel().isDarkOutside()) {
            // Night is the Hollow's waking time. Other problems (too far, obstructed) still speak first.
            if (problem == null || problem.equals(rule.asProblem())) {
                e.setProblem(new Player.BedSleepingProblem(Component.translatable("message.agartha.hollow.sleep_by_day")));
            }
        } else if (problem != null && problem.equals(rule.asProblem())) {
            // By day vanilla refuses with the bed rule's own problem; that is the one the Hollow ignores.
            // (Vanilla's monster check ran only after that refusal, so it is repeated here.)
            if (!p.isCreative() && !e.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,
                    new net.minecraft.world.phys.AABB(e.getPos()).inflate(8, 5, 8),
                    m -> m.isPreventingPlayerRest((ServerLevel) e.getLevel(), p)).isEmpty()) {
                e.setProblem(Player.BedSleepingProblem.NOT_SAFE);
            } else {
                e.setProblem(null);
            }
        }
    }

    private static void canContinue(CanContinueSleepingEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BlockPos bed = p.getSleepingPos().orElse(null);
        // The bed is in the deck plot. Both the bed-existence and time checks run in the whale's world.
        if (bed != null && WhalePlots.holdsSleeper(p)) {
            e.setContinueSleeping(deckProblem(p, bed) == null);
            return;
        }
        if (!daySleeper(p)) return;
        if (bed == null || !p.level().getBlockState(bed).isBed(p.level(), bed, p)) {
            e.setContinueSleeping(false);
            return;
        }
        BedRule rule = rule(p.level(), p.blockPosition());
        if (!followsSun(rule)) return;
        // Awake at dusk: the reverse of the vanilla sleeper, who is woken by daylight.
        e.setContinueSleeping(!p.level().isDarkOutside());
    }

    private static void finished(SleepFinishedTimeEvent e) {
        // Only where the sun moves: a level with fixed time has no day to sleep through.
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimensionType().hasFixedTime() || level.isDarkOutside()) return;
        // Everyone asleep in daylight is a Hollow: the world moves on to nightfall, not to the next morning.
        if (level.players().stream().anyMatch(p -> p.isSleeping() && daySleeper(p))) {
            e.setAdjustment(new ClockAdjustment.Marker(ClockTimeMarkers.NIGHT));
        }
    }
}
