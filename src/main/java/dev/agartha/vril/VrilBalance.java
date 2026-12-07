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
    public static final int MAX_TIER = 5;
    /** Available attunement spent to raise a Path to tier 2 (Practiced) at a Wayshrine. */
    public static final int TIER_TWO_ATTUNEMENT = 30;
    /** Experience levels spent to raise a Path to tier 2 at a Wayshrine. */
    public static final int TIER_TWO_LEVELS = 10;
    /** Tier 3 (Seasoned): attunement and levels, no other gate. */
    public static final int TIER_THREE_ATTUNEMENT = 45;
    public static final int TIER_THREE_LEVELS = 15;
    /** Tier 4 (Adept): attunement and levels; it also needs the Guardian of the Threshold beaten. */
    public static final int TIER_FOUR_ATTUNEMENT = 60;
    public static final int TIER_FOUR_LEVELS = 20;
    /** Tier 5 (Master): attunement and levels; only for the Path the faction choice named. */
    public static final int TIER_FIVE_ATTUNEMENT = 100;
    public static final int TIER_FIVE_LEVELS = 30;
    /** The tier the Guardian of the Threshold gates, and the tier only the faction's Path may reach. */
    public static final int GUARDIAN_TIER = 4;
    public static final int FACTION_TIER = 5;

    /** At most this many awakened Paths are active; the others are quieted. */
    public static final int MAX_ACTIVE_PATHS = 2;

    /** Glyph mastery: highest rank, and the Insight each rank costs (rank I, II, III). */
    public static final int MAX_MASTERY = 3;
    private static final int[] MASTERY_INSIGHT = {1, 2, 3};
    /** Insight for each story chapter completed, for the Guardian of the Threshold, and for each
     *  Path tier above the first. */
    public static final int CHAPTER_INSIGHT = 2;
    public static final int BOSS_INSIGHT = 3;
    /** Void Collapse's scar: maximum Vril lost while it lasts, never below the floor. */
    public static final float VOID_SCAR = 10F, VOID_SCAR_FLOOR = 10F;
    /** Leyline nodes a player must have found before the Seeker Path awakens. */
    public static final int SEEKER_NODES = 3;
    /** Insight for each named side quest. */
    public static final int SIDE_QUEST_INSIGHT = 1;
    public static final int HIGH_TIER_INSIGHT = 1;

    /** Regular meditation draws dreams: each of the last {@link #DREAM_MEDITATION_WINDOW} game days
     *  with a completed meditation adds {@link #DREAM_MEDITATION_BONUS} to the nightly dream chance. */
    public static final int DREAM_MEDITATION_WINDOW = 3;
    public static final double DREAM_MEDITATION_BONUS = 0.10;
    /** Meditation days remembered (enough for the window). */
    public static final int MEDITATION_DAYS_KEPT = 8;

    /** A Kindling offering holds up to this many items. On the shrine's first Kindling each item
     *  rolls its Kindling limit once and the best roll is kept, so offering more makes a shrine
     *  more likely to last. */
    public static final int MAX_OFFERING = 5;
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

    /** Corruption at which each stage begins: Touched, Marked, Hollowing, Hollowed. */
    public static final float TOUCHED = 0.25F, MARKED = 0.5F, HOLLOWING = 0.75F;
    /** Highest corruption: reaching it is the Hollowed burn-out. */
    public static final float CORRUPTION_CAP = 1F;
    /** The Hollowed burn-out: how long Vril stays at 0 (10 minutes), and where corruption falls back to. */
    public static final int BURNOUT_TICKS = 12000;
    public static final float BURNOUT_CORRUPTION = 0.9F;
    /** From Marked on, meditation only soothes: this much, and never below Marked. */
    public static final float MARKED_MEDITATION_CLEANSE = 0.05F;
    /** Hollow casts by stage (clean, Touched, Marked, Hollowing): cost and strength. */
    private static final float[] HOLLOW_COST = {1F, 0.9F, 0.8F, 0.65F};
    private static final float[] HOLLOW_STRENGTH = {1F, 1F, 1.15F, 1.3F};
    /** Keeper casts by stage: their cost. */
    private static final float[] KEEPER_COST = {1F, 1F, 1.1F, 1.25F};
    /** At Hollowing, healing a Keeper Effect gives the caster themself is halved. */
    public static final float HOLLOWING_SELF_HEAL = 0.5F;

    /** What a cast costs at corruption {@code stage}, for a spell whose Effect is of {@code path}. */
    public static float corruptionCost(VrilPath path, int stage) {
        int s = Math.clamp(stage, 0, 3);
        return switch (path) {
            case HOLLOW -> HOLLOW_COST[s];
            case KEEPER -> KEEPER_COST[s];
            default -> 1F;
        };
    }

    /** How strong a cast is at corruption {@code stage}, for a spell whose Effect is of {@code path}. */
    public static float corruptionStrength(VrilPath path, int stage) {
        return path == VrilPath.HOLLOW ? HOLLOW_STRENGTH[Math.clamp(stage, 0, 3)] : 1F;
    }

    /** A Hollow never burns out: from Hollowing on, every cast costs more instead, rising evenly to
     *  this much at 100%. */
    public static final float HOLLOW_STRAIN_AT_FULL = 1.5F;

    /** What every cast of a player with the Hollow Path active costs at {@code corruption}: ×1 up to
     *  Hollowing (75%), then rising evenly to {@link #HOLLOW_STRAIN_AT_FULL} at 100%. */
    public static float hollowStrain(float corruption) {
        float over = Math.clamp((corruption - HOLLOWING) / (CORRUPTION_CAP - HOLLOWING), 0F, 1F);
        return 1F + (HOLLOW_STRAIN_AT_FULL - 1F) * over;
    }

    /** Healing a caster's own Keeper spell gives them at corruption {@code stage}. */
    public static float selfHealFactor(int stage) {
        return stage >= 3 ? HOLLOWING_SELF_HEAL : 1F;
    }

    /** Corruption after a meditation: a whole stage off below Marked; from Marked on only a little,
     *  and never below Marked. */
    public static float afterMeditation(float corruption) {
        if (corruption < MARKED) return Math.max(0F, corruption - MEDITATION_CLEANSE);
        return Math.max(MARKED, corruption - MARKED_MEDITATION_CLEANSE);
    }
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
    /** Wayfarer's Satchel: slots per Wayfarer tier (9 to 45), plus 9 for each Satchel special
     *  (spell levels 5 and 10), up to a double chest's 54. */
    public static final int SATCHEL_SLOTS_PER_TIER = 9;
    public static final int SATCHEL_MAX_SLOTS = 54;
    /** The corruption stage (Hollowing) at which the Satchel closes. */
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

    /** Satchel slots at Wayfarer {@code tier}, before the Satchel's specials: 0 unawakened, then 9 per tier. */
    public static int satchelSlots(int tier) {
        return Math.clamp((long) SATCHEL_SLOTS_PER_TIER * Math.clamp(tier, 0, MAX_TIER), 0, SATCHEL_MAX_SLOTS);
    }

    /** Recall's cooldown in ticks, counted from when it carries the caster home (10 minutes). */
    public static final int RECALL_COOLDOWN = 12000;

    // ---- Passive Vril: the primary Path's own way of drawing it in ----

    /** Hollow: Vril a second while standing where the light is at most {@link #HOLLOW_DARK_LIGHT}. */
    public static final int HOLLOW_DARK_LIGHT = 4;
    /** Keeper: Vril a second while standing where the light is at least {@link #KEEPER_BRIGHT_LIGHT}. */
    public static final int KEEPER_BRIGHT_LIGHT = 12;
    public static final float LIGHT_VRIL_PER_SECOND = 0.4F;
    /** Wayfarer: Vril per block travelled across the ground (on foot, swimming or gliding; not riding),
     *  at most {@link #WAYFARER_MAX_PER_SECOND} a second (a sprint is about 5.6 blocks a second). */
    public static final float WAYFARER_VRIL_PER_BLOCK = 0.08F;
    public static final float WAYFARER_MAX_PER_SECOND = 0.6F;
    /** Seeker: Vril for each chunk entered for the first time, each new biome and each new structure. */
    public static final float SEEKER_CHUNK_VRIL = 1F;
    /** Max Vril a Seeker gains for good from each biome entered for the first time (was +6 current Vril). */
    public static final float SEEKER_BIOME_MAX_VRIL = 1F;
    public static final float SEEKER_STRUCTURE_VRIL = 6F;
    /** Seeker: how many explored chunks are remembered (the oldest are forgotten first). */
    public static final int SEEKER_CHUNKS_KEPT = 16384;

    /** Hollow (Hunger): Vril for each creature killed, a quarter of its maximum health, from 1 to 10. */
    public static final float HOLLOW_KILL_VRIL_PER_HEALTH = 0.25F;
    public static final float HOLLOW_KILL_VRIL_MIN = 1F, HOLLOW_KILL_VRIL_MAX = 10F;

    /** The Vril a Hollow kill of a creature with {@code maxHealth} restores. */
    public static float hollowKillVril(float maxHealth) {
        return Math.clamp(Math.max(0F, maxHealth) * HOLLOW_KILL_VRIL_PER_HEALTH, HOLLOW_KILL_VRIL_MIN, HOLLOW_KILL_VRIL_MAX);
    }

    /** The Hollow's and Keeper's passive Vril a second at raw light level {@code light}. */
    public static float lightVril(VrilPath primary, int light) {
        return switch (primary) {
            case HOLLOW -> light <= HOLLOW_DARK_LIGHT ? LIGHT_VRIL_PER_SECOND : 0F;
            case KEEPER -> light >= KEEPER_BRIGHT_LIGHT ? LIGHT_VRIL_PER_SECOND : 0F;
            default -> 0F;
        };
    }

    /** The Wayfarer's passive Vril for {@code blocks} travelled in {@code seconds}. */
    public static float travelVril(double blocks, float seconds) {
        return (float) Math.min(WAYFARER_MAX_PER_SECOND * seconds, Math.max(0, blocks) * WAYFARER_VRIL_PER_BLOCK);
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
        return switch (tier) {
            case 2 -> TIER_TWO_ATTUNEMENT;
            case 3 -> TIER_THREE_ATTUNEMENT;
            case 4 -> TIER_FOUR_ATTUNEMENT;
            case 5 -> TIER_FIVE_ATTUNEMENT;
            default -> 0;
        };
    }

    /** Insight that buys mastery rank {@code rank} (1 to {@link #MAX_MASTERY}); 0 otherwise. */
    public static int masteryInsight(int rank) {
        return rank >= 1 && rank <= MAX_MASTERY ? MASTERY_INSIGHT[rank - 1] : 0;
    }

    /** The Path tier a mastery rank needs: rank I only the glyph, II tier 2, III tier 3. */
    public static int masteryTier(int rank) {
        return rank <= 1 ? 1 : rank;
    }

    /** Tonight's dream chance: the configured base plus the meditation bonus, at most 1. */
    public static double dreamChance(double base, int meditationDays) {
        int days = Math.clamp(meditationDays, 0, DREAM_MEDITATION_WINDOW);
        return Math.min(1.0, Math.max(0.0, base) + days * DREAM_MEDITATION_BONUS);
    }

    /** A shrine's Kindling limit from {@code rolls} draws of {@code draw} (each 1 to 5): the best. */
    public static int bestLimit(int rolls, java.util.function.IntSupplier draw) {
        int best = MIN_KINDLINGS_PER_SHRINE;
        for (int i = 0; i < Math.clamp(rolls, 1, MAX_OFFERING); i++) best = Math.max(best, draw.getAsInt());
        return Math.clamp(best, MIN_KINDLINGS_PER_SHRINE, MAX_KINDLINGS_PER_SHRINE);
    }

    /** Experience levels spent to raise a Path to {@code tier}; 0 for tiers that can't be bought. */
    public static int tierUpLevels(int tier) {
        return switch (tier) {
            case 2 -> TIER_TWO_LEVELS;
            case 3 -> TIER_THREE_LEVELS;
            case 4 -> TIER_FOUR_LEVELS;
            case 5 -> TIER_FIVE_LEVELS;
            default -> 0;
        };
    }

    /** Dead Vael Roots: corruption per interval a survival player stands in them, the interval in
     *  ticks, and how many intervals a root lasts before it crumbles (+8% corruption in all). */
    public static final float ROOT_CORRUPTION = 0.01F;
    public static final int ROOT_INTERVAL = 40;
    public static final int ROOT_TAINT = 8;

    /** Damage per missing Vril that corruption can't absorb because it is at its cap
     *  (25 short at the cap = 5 damage, two and a half hearts). */
    public static final float OVERDRAW_DAMAGE_PER_VRIL = 0.2F;
    /** A caster with the Hollow Path active takes this much of that damage: their body bears corruption better. */
    public static final float HOLLOW_OVERDRAW_DAMAGE = 0.5F;
    /** Hollow Effects add this much more corruption per cast than their glyph lists. */
    public static final float HOLLOW_CORRUPTION_FACTOR = 1.5F;

    /** Corruption a cast adds for being {@code missingVril} short. */
    public static float overdrawCorruption(float missingVril) {
        return Math.max(0F, missingVril) * OVERDRAW_CORRUPTION_PER_VRIL;
    }

    /** How a cast {@code missingVril} short is paid by a caster at {@code corruption}. */
    public record Overdraw(float corruption, float damage) {}

    /** Missing Vril goes to corruption while there is room under the cap; the rest is damage. */
    public static Overdraw overdraw(float missingVril, float corruption) {
        return overdraw(missingVril, corruption, false);
    }

    /** As {@link #overdraw(float, float)}; a {@code hollow} caster takes {@link #HOLLOW_OVERDRAW_DAMAGE} of the damage. */
    public static Overdraw overdraw(float missingVril, float corruption, boolean hollow) {
        float missing = Math.max(0F, missingVril);
        float room = Math.max(0F, CORRUPTION_CAP - corruption);
        float absorbed = Math.min(missing, room / OVERDRAW_CORRUPTION_PER_VRIL);
        float perVril = OVERDRAW_DAMAGE_PER_VRIL * (hollow ? HOLLOW_OVERDRAW_DAMAGE : 1F);
        return new Overdraw(absorbed * OVERDRAW_CORRUPTION_PER_VRIL, (missing - absorbed) * perVril);
    }

    /** Corruption after adding {@code amount}, kept within 0..{@link #CORRUPTION_CAP}. */
    public static float addCorruption(float corruption, float amount) {
        return Math.clamp(corruption + amount, 0F, CORRUPTION_CAP);
    }

    /** Corruption stage: 0 clean, 1 Touched, 2 Marked, 3 Hollowing, 4 Hollowed (the burn-out). */
    public static int stage(float corruption) {
        if (corruption >= CORRUPTION_CAP) return 4;
        if (corruption >= HOLLOWING) return 3;
        if (corruption >= MARKED) return 2;
        return corruption >= TOUCHED ? 1 : 0;
    }

    /** Whether a cast that leaves {@code vrilAfter} of {@code maxVril} strains the caster. */
    public static boolean strained(float vrilAfter, float maxVril) {
        return vrilAfter < STRAIN_FRACTION * maxVril;
    }
}
