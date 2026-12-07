package dev.agartha.vril;

/**
 * Magic-prototype balance values (first solo pass; see "Vril magic prototype" in
 * docs/Agartha Design Document.md §6). Pure arithmetic, no game state, so unit tests can pin it.
 * Glyph costs, magnitudes and cooldowns live in the glyph data instead.
 */
public final class VrilBalance {
    /** Vril capacity before any attunement. */
    public static final int BASE_MAX_VRIL = 50;
    /** Extra capacity per attunement point earned. There is no cap: every point counts. */
    public static final double VRIL_PER_ATTUNEMENT = 0.1;
    /** Max Vril bought at a shrine's Level up tab ("Widen your well"): each purchase adds
     *  {@link #VRIL_PER_WIDENING}, with no limit on how many. The attunement price rises with each
     *  one ({@link #wideningCost}), and the shrine goes dormant after. */
    public static final int VRIL_PER_WIDENING = 10;
    public static final int WIDENING_BASE_COST = 10;
    public static final int WIDENING_COST_STEP = 5;

    /** Vril regenerated per second anywhere, except on Hard difficulty (where it is 0). */
    public static final float BASE_REGEN_PER_SECOND = 0.5F;
    /** Extra Vril per second inside a kindled Wayshrine's pocket (total 1.4/s off Hard). */
    public static final float SHRINE_REGEN_PER_SECOND = 0.9F;
    /** Extra Vril per second next to a Vril crystal that still holds charge. */
    public static final float CRYSTAL_REGEN_PER_SECOND = 1.5F;
    /** How close (blocks, cube radius) a player must be to draw on a Vril crystal. */
    public static final int CRYSTAL_DRAW_RADIUS = 4;
    /** A crystal's charge levels, full; it loses one per {@link #CRYSTAL_VRIL_PER_CHARGE} Vril
     *  drawn and is spent at 0 (it does not refill). */
    public static final int CRYSTAL_MAX_CHARGE = 4;
    public static final float CRYSTAL_VRIL_PER_CHARGE = 25F;

    /** How many times one Wayshrine can ever be kindled: each shrine rolls its own limit, from
     *  {@link #MIN_KINDLINGS_PER_SHRINE} to {@link #MAX_KINDLINGS_PER_SHRINE}, the first time it is
     *  used. Limit and count live in the block's state and travel with the dropped item, so mining
     *  and replacing a shrine resets neither. */
    public static final int MIN_KINDLINGS_PER_SHRINE = 1;
    public static final int MAX_KINDLINGS_PER_SHRINE = 5;

    /** Highest Path tier in the prototype. */
    public static final int MAX_TIER = 2;
    /** Available attunement spent to raise a Path to tier 2 (Practiced) at a Wayshrine. */
    public static final int TIER_TWO_ATTUNEMENT = 30;
    /** Experience levels spent to raise a Path to tier 2 at a Wayshrine. */
    public static final int TIER_TWO_LEVELS = 10;
    /** Tier-up reward measured in shrine widening units: 30 bonus max Vril per tier. */
    public static final int LEVEL_UP_FREE_WIDENINGS = 3;

    /** Available attunement a shrine lesson ("Learn a glyph") costs. */
    public static final int LESSON_ATTUNEMENT = 10;
    /** Attunement granted for killing a Hollowed. */
    public static final int HOLLOWED_KILL_ATTUNEMENT = 1;

    /** Attunement for shrine meditation, at most once per {@link #MEDITATION_ATTUNEMENT_INTERVAL}. */
    public static final int MEDITATION_ATTUNEMENT = 1;
    public static final long MEDITATION_ATTUNEMENT_INTERVAL = 24000L;
    /** Ticks of crouching at a lit Wayshrine to complete a meditation. */
    public static final int MEDITATION_TICKS = 60;
    /** Ticks after a meditation before the next may start. */
    public static final long MEDITATION_COOLDOWN = 2400L;
    /** Corruption a meditation removes: one stage. */
    public static final float MEDITATION_CLEANSE = 0.25F;

    /** Corruption at which stage one (Touched) begins. */
    public static final float TOUCHED = 0.25F;
    /**
     * Highest corruption the prototype allows: just below stage two (Marked, 0.5), which is not
     * built yet. Raise to 1 once stages two to four exist.
     */
    public static final float CORRUPTION_CAP = 0.499F;
    /** Corruption per Vril a cast is short of: casting on too little Vril pays the rest in
     *  corruption (25 Vril short = +10%), unless that would pass {@link #CORRUPTION_CAP}. */
    public static final float OVERDRAW_CORRUPTION_PER_VRIL = 0.004F;
    /** Corruption added by a cast that leaves the caster below {@link #STRAIN_FRACTION} of max Vril. */
    public static final float STRAIN_CORRUPTION = 0.01F;
    public static final float STRAIN_FRACTION = 0.1F;

    /** Hollowbone: corruption per use, and the Vril it releases. */
    public static final float HOLLOWBONE_CORRUPTION = 0.10F;
    public static final float HOLLOWBONE_VRIL = 40F;

    /** Spiritwood Staff durability, and the wear of one cast and of starting a ritual. */
    public static final int STAFF_DURABILITY = 250;
    public static final int STAFF_CAST_WEAR = 1;
    public static final int STAFF_RITUAL_WEAR = 5;

    /** Shortest pause between two casts, in ticks, whatever the glyphs say. */
    public static final int MIN_CAST_COOLDOWN = 10;
    /** The Power modifier's full-strength field: a leyline, node or kindled shrine (design: strong magic
     *  draws on a leyline or well). */
    public static final float STRONG_MAGIC_FIELD = 0.3F;
    /** Extra cost multiplier for each glyph cast below its {@code min_field}: it still works, but
     *  draws harder on the caster (Power: x1.6 in a field, x2.4 away from one). */
    public static final float WEAK_FIELD_COST_MULTIPLIER = 1.5F;

    /** Field strength inside a kindled Wayshrine's pocket, and its radius in blocks. */
    public static final float SHRINE_POCKET_STRENGTH = 0.6F;
    public static final int SHRINE_POCKET_RADIUS = 24;
    /** How close to a kindled Wayshrine a player must be to save (or clear) a spell slot. */
    public static final int SHRINE_SAVE_RADIUS = 6;

    // ---- Wayfarer Path (design §6, §8) ----

    /** Air-dash: the fastest launch speed in blocks per tick, whatever Power multiplies it to, and
     *  the steepest climb (the vertical part of the launch, blocks per tick). */
    public static final float DASH_MAX_SPEED = 2.2F;
    public static final float DASH_MAX_RISE = 0.9F;
    /** Glide: the slowest a glider falls (blocks per tick) and how hard it drifts toward where it
     *  looks each tick, up to {@link #GLIDE_MAX_DRIFT} blocks per tick across the ground. */
    public static final double GLIDE_FALL_SPEED = 0.12;
    public static final double GLIDE_DRIFT = 0.02;
    public static final double GLIDE_MAX_DRIFT = 0.55;
    /** Wayfarer's Satchel: slots per Wayfarer tier (9, 18, 27); tier 3 arrives with Phase 6. */
    public static final int SATCHEL_SLOTS_PER_TIER = 9;
    public static final int SATCHEL_MAX_SLOTS = 27;
    /** The corruption stage (Hollowing) at which the Satchel closes. The prototype caps corruption
     *  below stage two, so this cannot happen yet; the rule is in place for Phase 6. */
    public static final int SATCHEL_CLOSED_STAGE = 3;
    /** Vril Steed: Vril drawn from its rider or summoner each second it stays, and how far (blocks)
     *  it may be from its summoner before it fades. */
    public static final float STEED_UPKEEP_PER_SECOND = 0.4F;
    /** Vril Steed: ground speed (a fast horse is about 0.34) and the slowest it sinks when gliding
     *  after a jump or off a ledge (blocks per tick; Glide is 0.12). */
    public static final double STEED_SPEED = 0.4;
    public static final double STEED_GLIDE_FALL_SPEED = 0.1;
    public static final double STEED_LEASH_RANGE = 48.0;

    /** Spirit Skiff: Vril the bound wisp takes to call the Skiff. */
    public static final float SKIFF_CALL_COST = 5F;

    /** Satchel slots at Wayfarer {@code tier}: 0 unawakened, then 9 per tier up to 27. */
    public static int satchelSlots(int tier) {
        return Math.clamp((long) SATCHEL_SLOTS_PER_TIER * Math.max(0, tier), 0, SATCHEL_MAX_SLOTS);
    }

    private VrilBalance() {
    }

    public static float maxVril(int attunement) {
        return maxVril(attunement, 0);
    }

    /** Capacity from earned attunement plus the widenings bought at shrines; uncapped. */
    /** Integer debug state that represents {@code value} exactly as attunement plus widenings. */
    public static int[] maxVrilDebugState(int value) {
        int remaining=Math.max(0,value-BASE_MAX_VRIL);
        int widenings=remaining/VRIL_PER_WIDENING;
        int leftover=remaining-widenings*VRIL_PER_WIDENING;
        return new int[]{leftover*10,widenings};
    }

    public static float maxVril(int attunement, int widenings) {
        return (float) (BASE_MAX_VRIL + VRIL_PER_ATTUNEMENT * Math.max(0, attunement)
                + (long) VRIL_PER_WIDENING * Math.max(0, widenings));
    }

    /** Display a nonnegative Vril amount to the nearest tenth. */
    public static String formatVril(float amount) {
        long tenths = Math.round(amount * 10D);
        long whole = tenths / 10;
        long fraction = tenths % 10;
        return fraction == 0 ? Long.toString(whole) : whole + "." + fraction;
    }

    /** Attunement for the next widening after {@code done} of them: 10, 15, 20, 25 ... rising
     *  by 5 each time, without end. */
    public static int wideningCost(int done) {
        return WIDENING_BASE_COST + WIDENING_COST_STEP * Math.max(0, done);
    }

    /** Vril regenerated per tick: the base rate (none on Hard), plus a kindled shrine's pocket,
     *  plus a charged Vril crystal close by. Leylines add nothing. */
    public static float regenPerTick(boolean hard, boolean nearShrine, boolean nearCrystal) {
        float perSecond = (hard ? 0F : BASE_REGEN_PER_SECOND)
                + (nearShrine ? SHRINE_REGEN_PER_SECOND : 0F)
                + (nearCrystal ? CRYSTAL_REGEN_PER_SECOND : 0F);
        return perSecond / 20F;
    }

    /** Kindlings a shrine with the given limit that has been kindled {@code kindlings} times has left. */
    public static int kindlingsLeft(int kindlings, int limit) {
        return Math.max(0, Math.min(limit, MAX_KINDLINGS_PER_SHRINE) - kindlings);
    }

    /** Attunement spent to raise a Path to {@code tier}; 0 for tiers that can't be bought. */
    public static int tierUpAttunement(int tier) {
        return tier == 2 ? TIER_TWO_ATTUNEMENT : 0;
    }

    /** Experience levels spent to raise a Path to {@code tier}; 0 for tiers that can't be bought. */
    public static int tierUpLevels(int tier) {
        return tier == 2 ? TIER_TWO_LEVELS : 0;
    }

    /** Dead Vael Roots: corruption per interval a survival player stands in them, the interval in
     *  ticks, and how many intervals a root lasts before it crumbles (+8% corruption in all). */
    public static final float ROOT_CORRUPTION = 0.01F;
    public static final int ROOT_INTERVAL = 40;
    public static final int ROOT_TAINT = 8;

    /** Damage per missing Vril that corruption can't absorb because it is at its cap
     *  (25 short at the cap = 5 damage, two and a half hearts). */
    public static final float OVERDRAW_DAMAGE_PER_VRIL = 0.2F;

    /** Corruption a cast adds for being {@code missingVril} short. */
    public static float overdrawCorruption(float missingVril) {
        return Math.max(0F, missingVril) * OVERDRAW_CORRUPTION_PER_VRIL;
    }

    /** How a cast {@code missingVril} short is paid by a caster at {@code corruption}. */
    public record Overdraw(float corruption, float damage) {}

    /** Missing Vril goes to corruption while there is room under the cap; the rest is damage. */
    public static Overdraw overdraw(float missingVril, float corruption) {
        float missing = Math.max(0F, missingVril);
        float room = Math.max(0F, CORRUPTION_CAP - corruption);
        float absorbed = Math.min(missing, room / OVERDRAW_CORRUPTION_PER_VRIL);
        return new Overdraw(absorbed * OVERDRAW_CORRUPTION_PER_VRIL, (missing - absorbed) * OVERDRAW_DAMAGE_PER_VRIL);
    }

    /** Corruption after adding {@code amount}, kept within 0..{@link #CORRUPTION_CAP}. */
    public static float addCorruption(float corruption, float amount) {
        return Math.clamp(corruption + amount, 0F, CORRUPTION_CAP);
    }

    /** Corruption stage: 0 clean, 1 Touched (2-4 are not reachable in the prototype). */
    public static int stage(float corruption) {
        if (corruption >= 1F) return 4;
        if (corruption >= 0.75F) return 3;
        if (corruption >= 0.5F) return 2;
        return corruption >= TOUCHED ? 1 : 0;
    }

    /** Whether a cast that leaves {@code vrilAfter} of {@code maxVril} strains the caster. */
    public static boolean strained(float vrilAfter, float maxVril) {
        return vrilAfter < STRAIN_FRACTION * maxVril;
    }
}
