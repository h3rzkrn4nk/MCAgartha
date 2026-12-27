package dev.agartha.quest;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

/** Server-only advancement counters. Samples are transient so reconnecting cannot add movement. */
public final class AdventureProgress implements ValueIOSerializable {
    public static final double TRAVEL_GOAL = 20_000;
    public static final int NIGHT_GOAL = 14;
    static final int QUIET_GOAL = 100 * 24_000;
    private int quietTicks;

    boolean quietTick() {
        return quietTicks < QUIET_GOAL && ++quietTicks == QUIET_GOAL;
    }

    void resetQuietDays() { quietTicks = 0; }

    private double distance;
    private int nights;
    private long lastCompletedNight = -1;
    private long lastClock = -1;
    private long lastGameTime = -1;
    private long candidateNight = -1;
    private String lastDimension = "";
    private Vec3 lastPosition;
    private boolean lastTravelEligible;

    public double distance() { return distance; }
    public int nights() { return nights; }

    /** Called every server player tick; large position jumps and clock skips are not progress. */
    public void sample(String dimension, Vec3 position, long gameTime, long clock,
            boolean inAgartha, boolean hasNight, boolean sleeping, boolean hollow) {
        boolean continuous = lastPosition != null && dimension.equals(lastDimension) && gameTime == lastGameTime + 1;
        if (inAgartha && lastTravelEligible && continuous) {
            double step = position.distanceTo(lastPosition);
            if (step <= 16) distance = Math.min(TRAVEL_GOAL, distance + step);
        }
        long time = Math.floorMod(clock, 24_000L);
        long day = Math.floorDiv(clock, 24_000L);
        boolean clockContinuous = lastClock >= 0 && (clock == lastClock || clock == lastClock + 1);
        if (lastClock >= 0 && !clockContinuous && crossesNight(lastClock, clock)) resetNights();
        boolean observed = (lastGameTime >= 0 && gameTime == lastGameTime + 1)
                || (lastPosition == null && dimension.equals(lastDimension) && clockContinuous);
        if (sleeping || hollow || !hasNight) {
            if (sleeping || hollow || isNight(clock)) resetNights();
            candidateNight = -1;
        } else if (observed && clockContinuous) {
            long previousTime = Math.floorMod(lastClock, 24_000L);
            if (time >= 13_000 && previousTime < 13_000 && day == Math.floorDiv(lastClock, 24_000L)) {
                candidateNight = day;
            }
            if (time >= 23_000 && previousTime < 23_000 && day == Math.floorDiv(lastClock, 24_000L)) {
                if (candidateNight == day) {
                    if (lastCompletedNight != day - 1) nights = 0;
                    nights = Math.min(NIGHT_GOAL, nights + 1);
                    lastCompletedNight = day;
                } else resetNights();
                candidateNight = -1;
            }
        } else {
            candidateNight = -1;
            if (isNight(clock)) resetNights();
        }
        if (isNight(clock) && candidateNight != day) resetNights();
        lastClock = clock;
        lastGameTime = gameTime;
        lastDimension = dimension;
        lastPosition = position;
        lastTravelEligible = inAgartha;
    }

    public static boolean isNight(long clock) {
        long time = Math.floorMod(clock, 24_000L);
        return time >= 13_000 && time < 23_000;
    }

    private static boolean crossesNight(long from, long to) {
        return to < from || isNight(from) || isNight(to)
                || Math.floorDiv(from - 13_000, 24_000L) != Math.floorDiv(to - 13_000, 24_000L);
    }

    private void resetNights() {
        nights = 0;
        lastCompletedNight = -1;
        candidateNight = -1;
    }

    public void interruptMovement() { lastPosition = null; }

    @Override public void serialize(ValueOutput output) {
        output.putInt("quiet_ticks", quietTicks);
        output.putDouble("distance", distance);
        output.putInt("nights", nights);
        output.putLong("last_completed_night", lastCompletedNight);
        output.putLong("last_clock", lastClock);
        output.putLong("candidate_night", candidateNight);
        output.putString("last_dimension", lastDimension);
    }

    @Override public void deserialize(ValueInput input) {
        quietTicks = Math.clamp(input.getIntOr("quiet_ticks", 0), 0, QUIET_GOAL);
        distance = Math.clamp(input.getDoubleOr("distance", 0), 0, TRAVEL_GOAL);
        nights = Math.clamp(input.getIntOr("nights", 0), 0, NIGHT_GOAL);
        lastCompletedNight = input.getLongOr("last_completed_night", -1);
        lastClock = input.getLongOr("last_clock", -1);
        lastGameTime = -1;
        candidateNight = input.getLongOr("candidate_night", -1);
        lastDimension = input.getStringOr("last_dimension", "");
        lastPosition = null;
        lastTravelEligible = false;
    }
}
