package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/**
 * An active Hollow Path turns the sleeper's day around: they sleep only while it is light,
 * and a day's sleep carries the world on to nightfall. Dreams come on any sleep
 * ({@link dev.agartha.boss.DreamEncounterManager}), so theirs come by day. 1.21.1 has no
 * per-biome bed rule (every bed follows the sun), so there is nothing to leave alone.
 */
public final class HollowSleep {
    /** Well inside the dark hours: the world's time a day-sleep carries on to. */
    private static final long NIGHTFALL = 14000L;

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

    private static void canStart(CanPlayerSleepEvent e) {
        ServerPlayer p = e.getEntity();
        if (!daySleeper(p)) return;
        Level level = e.getLevel();
        Player.BedSleepingProblem problem = e.getProblem();
        if (!daytime(level)) {
            // Night is the Hollow's waking time. Other problems (too far, obstructed) still speak first.
            if (problem == null) {
                e.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
                p.displayClientMessage(Component.translatable("message.agartha.hollow.sleep_by_day"), true);
            }
        } else if (problem == Player.BedSleepingProblem.NOT_POSSIBLE_NOW) {
            // By day vanilla refuses; that is the refusal the Hollow ignores.
            // (Vanilla's monster check ran only after that refusal, so it is repeated here.)
            if (!p.isCreative() && !level.getEntitiesOfClass(Monster.class,
                    new AABB(e.getPos()).inflate(8, 5, 8),
                    m -> m.isPreventingPlayerRest(p)).isEmpty()) {
                e.setProblem(Player.BedSleepingProblem.NOT_SAFE);
            } else {
                e.setProblem(null);
            }
        }
    }

    private static void canContinue(CanContinueSleepingEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !daySleeper(p)) return;
        BlockPos bed = p.getSleepingPos().orElse(null);
        if (bed == null || !p.serverLevel().getBlockState(bed).isBed(p.serverLevel(), bed, p)) {
            e.setContinueSleeping(false);
            return;
        }
        // Awake at dusk: the reverse of the vanilla sleeper, who is woken by daylight.
        e.setContinueSleeping(daytime(p.serverLevel()));
    }

    private static boolean daytime(Level level) {
        return !level.dimensionType().hasFixedTime() && daytime(level.getDayTime());
    }

    /** Clock-based sleep eligibility must not depend on cached sky brightness or weather. */
    static boolean daytime(long time) {
        return Math.floorMod(time, 24000L) < 12000L;
    }

    private static void finished(SleepFinishedTimeEvent e) {
        // Only where the sun moves: a level with fixed time has no day to sleep through.
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimensionType().hasFixedTime()) return;
        // Everyone asleep in daylight is a Hollow: the world moves on to nightfall, not to the next morning.
        // Not gated on isDay(): the deep-sleep tick can land just past the (light-based) dusk edge,
        // and a day-sleeper is only ever asleep by day, so the anyMatch below is the real guard.
        if (level.players().stream().anyMatch(p -> p.isSleeping() && daySleeper(p))) {
            e.setTimeAddition(nextNightfall(level.getDayTime()));
        }
    }

    /** SleepFinishedTimeEvent expects an absolute time, never an offset within day zero. */
    static long nextNightfall(long currentTime) {
        long target = currentTime - Math.floorMod(currentTime, 24000L) + NIGHTFALL;
        return target > currentTime ? target : target + 24000L;
    }
}
