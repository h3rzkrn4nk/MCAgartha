package dev.agartha.boss;

/** Initial Alpha tuning, not final balance. Time values are server ticks (20/s). */
public final class DreamBalance {
    public static final float ENTRY_VRIL = 140, FAILURE_VRIL_FRACTION = .05F, FAILURE_CORRUPTION = .02F;
    public static final int ENTRY_ATTUNEMENT = 30, FAILURE_ATTUNEMENT = 2;
    public static final int INTRO_TICKS = 60, TRIAL_LIMIT = 20 * 180, OFFER_LIMIT = 20 * 60;
    public static final double CHANCE = .25;
    public static final int MAX_SESSIONS = 8;
    private DreamBalance() {}
}
