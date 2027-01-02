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

    /** Corruption a death takes with it: one stage. */
    public static final float DEATH_CLEANSE = 0.25F;
    /** Corruption a full sleep in a bed takes away, at any stage. */
    public static final float SLEEP_CLEANSE = 0.05F;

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
    private static final float[] HOLLOW_STRENGTH = {1F, 1.1F, 1.2F, 1.35F};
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

    /** Corruption after dying: a stage less, however deep it ran. */
    public static float afterDeath(float corruption) {
        return Math.max(0F, corruption - DEATH_CLEANSE);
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
    /** Each form's Agartha Action move: Vril cost and cooldown in ticks (the stag's Antler Charge, the
     *  tiger's Roar, the serpent's Dive, which then costs {@link #SERPENT_DIVE_PER_SECOND} a second). */
    public static final float[] STEED_ABILITY_COST = {5F, 6F, 2F};
    public static final int[] STEED_ABILITY_COOLDOWN = {200, 400, 20};
    /** Stag: the charge's length (ticks), speed (blocks per tick), and what it does to those it runs down. */
    public static final int STAG_CHARGE_TICKS = 30;
    public static final double STAG_CHARGE_SPEED = 0.75;
    public static final float STAG_CHARGE_DAMAGE = 5F;
    /** Tiger: Roar's reach and how long the frightened flee; Pounce's landing blow, reach and lift. */
    public static final double TIGER_ROAR_RADIUS = 10.0;
    public static final int TIGER_ROAR_TICKS = 100;
    public static final float TIGER_POUNCE_DAMAGE = 6F;
    public static final double TIGER_POUNCE_REACH = 2.5, TIGER_POUNCE_FORWARD = 1.0;
    /** Serpent: Vril a second while under water; the leap out of water (×jump); its ground speed (×). */
    public static final float SERPENT_DIVE_PER_SECOND = 1F;
    public static final float SERPENT_BREACH_JUMP = 1.5F;
    public static final double SERPENT_LAND_SPEED = 0.9;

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
    /** Vampyrism: half a percentage point of corruption removed per creature killed. */
    public static final float VAMPYRISM_KILL_CLEANSE = 0.005F;
    /** Natural health regeneration while Hollow is active, primary or secondary. */
    public static final float HOLLOW_NATURAL_REGEN = 0.5F;
    /** Bloodletting: five hearts for five percentage points, once every thirty seconds. */
    public static final float BLOODLETTING_HEALTH = 10F, BLOODLETTING_CLEANSE = 0.05F;
    public static final int BLOODLETTING_COOLDOWN = 600;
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

    // ---- Faction shrines (docs/magic/Shrines.md) ----

    /** A marked Waystone's regeneration reaches this far (the others reach {@link #SHRINE_POCKET_RADIUS}). */
    public static final int WAYSTONE_REGEN_RADIUS = 16;
    /** A fed Hollow Altar's corruption field, and the weakest corruption field the Feeding needs. */
    public static final float ALTAR_CORRUPTION_FIELD = 0.4F, FEEDING_MIN_CORRUPTION_FIELD = 0.2F;
    /** Hollow Calm, from Communion at a fed altar: how long, and how much Hollow casts then corrupt. */
    public static final int HOLLOW_CALM_TICKS = 12000;
    public static final float HOLLOW_CALM_FACTOR = 0.5F;
    /** A Star Lens's Study maps shrines and structures this far around it. */
    public static final int STUDY_RADIUS = 256;
    /** Blocks of road in Agartha each Waymarking uses up (the first needs none); extra road is banked, up to 1,000,000 blocks. */
    public static final float WAYMARKING_TRAVEL = 1_500F;
    /** Waking a shrine at Revered standing gives this much attunement instead of the ritual's own. */
    public static final int REVERED_WAKING_ATTUNEMENT = 12;
    /** A lesson's price at Distrusted standing (10 otherwise). */
    public static final int DISTRUSTED_LESSON_ATTUNEMENT = 15;
    /** The Rekindling's fresh Kindling limit: 1 to 3, rolled twice, the higher kept. */
    public static final int REKINDLED_MAX_KINDLINGS = 3;

    // ---- Faction standing (Core Mechanics, "Faction standing and cost") ----

    public static final int REVERED = 75, TRUSTED = 25, DISTRUSTED = -25, HOSTILE = -75;
    /** Standing changes. */
    public static final int STANDING_WAKING = 2, STANDING_FEEDING_KEEPERS = -2, STANDING_CLEANSE_OTHER = 3,
            STANDING_REKINDLING = 10, STANDING_HOLLOW_TIER_TWO = 10, STANDING_HOLLOW_TIER_TWO_KEEPERS = -5,
            STANDING_HOLLOW_CAST = -1;
    /** Standing lost for hurting, or killing, one of a faction's people. */
    public static final int STANDING_HARM_PERSON = -5, STANDING_KILL_PERSON = -25;
    /** Hollow casts within this many blocks of a Keeper NPC cost the Keepers' trust. */
    public static final double KEEPER_WITNESS_RANGE = 64.0;

    /** The standing level of a reputation from −100 to 100. */
    public static Faction.Level standingLevel(int standing) {
        if (standing >= REVERED) return Faction.Level.REVERED;
        if (standing >= TRUSTED) return Faction.Level.TRUSTED;
        if (standing > DISTRUSTED) return Faction.Level.NEUTRAL;
        return standing > HOSTILE ? Faction.Level.DISTRUSTED : Faction.Level.HOSTILE;
    }

    /** What a Path's Effects cost at this standing with its faction (Forms and Modifiers aside). */
    public static float standingCost(int standing) {
        return switch (standingLevel(standing)) {
            case REVERED -> 0.85F;
            case TRUSTED -> 0.92F;
            case NEUTRAL -> 1F;
            case DISTRUSTED -> 1.1F;
            case HOSTILE -> 1.25F;
        };
    }

    /** The highest Keeper standing can rise to: Trusted while the Hollow Path is active, Distrusted
     *  from Hollowing on, otherwise the top. */
    public static int keeperStandingCap(boolean hollowActive, int stage) {
        if (stage >= 3) return DISTRUSTED;
        return hollowActive ? REVERED - 1 : Faction.MAX;
    }

    // ---- Path passives (Paths and Progression, "Path passives") ----

    /** Keeper 1, Hearthkeeper: the Kindling's Vril. */
    public static final float HEARTHKEEPER_KINDLING_COST = 20F;
    /** Keeper 2, Shrinewarden: the rest actions' cooldown. */
    public static final long SHRINEWARDEN_COOLDOWN = 1200L;
    /** Keeper 4, Sun-touched: harm to the Hollowed. */
    public static final float SUN_TOUCHED_DAMAGE = 1.15F;
    /** Hollow 4, Hollow tolerance: corruption per Vril a cast is short of. */
    public static final float HOLLOW_TOLERANCE_OVERDRAW = 0.003F;
    /** Hollow 5, The Embrace: Hollow cost by stage, one stage deeper. */
    private static final float[] EMBRACE_COST = {1F, 0.8F, 0.65F, 0.5F};
    /** Wayfarer 1, Light step: what is left of fall damage. */
    public static final float LIGHT_STEP_FALL = 0.75F;
    /** Wayfarer 4: a double jump's Vril and its upward speed. */
    public static final float DOUBLE_JUMP_VRIL = 2F;
    public static final double DOUBLE_JUMP_SPEED = 0.52;
    /** Wayfarer 4: share of the fall so far that a double jump leaves. */
    public static final double DOUBLE_JUMP_FALL = 0.5;
    /** Wayfarer 5, Leyline stride: speed on a leyline. */
    public static final double LEYLINE_STRIDE_SPEED = 0.2;
    /** Seeker 1, Line-sense: ticks crouching, and how far it reaches (tier 5: True cartography). */
    public static final int LINE_SENSE_TICKS = 40;
    public static final int LINE_SENSE_RANGE = 512, CARTOGRAPHY_RANGE = 2048;
    /** Seeker 4, Gatewright: Gate's cost. */
    public static final float GATEWRIGHT_COST = 0.75F;
    /** Seeker 2, Lore-reader: attunement for the first reading of each Vael site. */
    public static final int LORE_READER_ATTUNEMENT = 1;

    /** Hollow cost at {@code stage} with The Embrace (Hollow tier 5). */
    public static float embraceCost(int stage) {
        return EMBRACE_COST[Math.clamp(stage, 0, 3)];
    }

    /** Hollow strength at {@code stage} with The Embrace: the stage bonus doubled. */
    public static float embraceStrength(int stage) {
        return 1F + 2F * (HOLLOW_STRENGTH[Math.clamp(stage, 0, 3)] - 1F);
    }

    // ---- Focuses and items (Focuses and Items.md) ----

    /** Modifier slots of each focus. */
    public static final int STAFF_SLOTS = 2, ROD_SLOTS = 1, MOONGLASS_SLOTS = 3, GAUNTLET_SLOTS = 1, BONE_FOCUS_SLOTS = 2;
    public static final int ROD_DURABILITY = 150, MOONGLASS_DURABILITY = 500, GAUNTLET_DURABILITY = 800,
            BONE_FOCUS_DURABILITY = 200;
    /** The Rod's longest Beam, in pulses (2 s), and the Moonglass Staff's longer Beam reach. */
    public static final int ROD_BEAM_PULSES = 4;
    public static final double MOONGLASS_BEAM_REACH = 4.0;
    /** The Gauntlet: spells in its loadout, and how much dearer they are. */
    public static final int GAUNTLET_LOADOUT = 3;
    public static final float GAUNTLET_COST = 1.1F;
    /** Bone Focus: corruption from a cast that carries two Modifiers. */
    public static final float BONE_FOCUS_CORRUPTION = 0.005F;
    /** Focus roles (Focuses and Items.md "A role for each focus"): a focus's best Forms are this
     *  much stronger or cheaper, its weak ones this much dearer or shorter. */
    public static final float FOCUS_STRONG = 1.15F, FOCUS_CHEAP = 0.85F, FOCUS_DEAR = 1.15F;
    public static final float BONE_FOCUS_RANGE = 0.75F;
    /** Resonance (the focus enchantment): the strength its first level adds, and each one after it. */
    public static final float RESONANCE_FIRST = 0.1F, RESONANCE_STEP = 0.05F;

    /** How strong a cast is with a focus carrying Resonance {@code level} (0 for none). */
    public static float resonance(int level) {
        return level <= 0 ? 1F : 1F + RESONANCE_FIRST + RESONANCE_STEP * (level - 1);
    }

    /** Rooted (Spiritwood): ticks standing still to root, and the next spell's cost. */
    public static final int ROOTED_TICKS = 20;
    public static final float ROOTED_COST = 0.8F;
    /** Charge (Rod): most charges, how long they last, and the strength each adds. */
    public static final int ROD_MAX_CHARGES = 3, ROD_CHARGE_TICKS = 120;
    public static final float ROD_CHARGE_STRENGTH = 0.1F;
    /** Weave (Moonglass): two different Forms within this many ticks ready a weave for so long. */
    public static final int WEAVE_WINDOW = 60, WEAVE_TICKS = 100;
    public static final float WEAVE_COST = 0.7F, WEAVE_STRENGTH = 1.15F;
    /** Overcast (Bone): once per so many ticks a spell on cooldown casts, for this much more Vril and corruption. */
    public static final int OVERCAST_COOLDOWN = 200;
    public static final float OVERCAST_COST = 2F, OVERCAST_CORRUPTION = 0.01F;
    /** Reflex (Gauntlet): a hit opens a window this long, at most once per so many ticks. */
    public static final int REFLEX_WINDOW = 20, REFLEX_COOLDOWN = 160;
    /** Hollowbone Charm: Hollow Effects' cost, and the corruption it gives each interval it is held. */
    public static final float CHARM_HOLLOW_COST = 0.85F, CHARM_CORRUPTION = 0.01F;
    public static final int CHARM_INTERVAL = 2400;
    /** Lanterns: how much each holds, and how fast it gives and takes Vril (per second). */
    public static final int LANTERN_CAPACITY = 30, HOLLOW_LANTERN_CAPACITY = 60;
    public static final float LANTERN_DRAW_PER_SECOND = 1.5F, LANTERN_REFILL_PER_SECOND = 1F;
    /** The Hollowbone Lantern: corruption each time it is drained empty. */
    public static final float HOLLOW_LANTERN_EMPTY_CORRUPTION = 0.02F;
    /** Glyph Chisel: what one copy costs. */
    public static final int CHISEL_ATTUNEMENT = 5, CHISEL_WEAR = 10, CHISEL_DURABILITY = 64;
    /** Glyph Fragments per scroll. */
    public static final int FRAGMENTS_PER_SCROLL = 3;
    /** Vril foods and the Vril tonic share this cooldown (ticks). */
    public static final int VRIL_FOOD_COOLDOWN = 1200;
    public static final float LANTERNFRUIT_VRIL = 6F, DRIED_LANTERNFRUIT_VRIL = 3F, CHOIR_BREAD_VRIL = 10F,
            VRIL_TONIC_VRIL = 20F;
    /** Mist tea: corruption it takes each interval, and the stage it stops working at (Hollowing). */
    public static final float MIST_TEA_CLEANSE = 0.01F;
    public static final int MIST_TEA_INTERVAL = 600;
    /** Vril crystals regrow a charge about once a day on a leyline, twice at a node. */
    public static final float CRYSTAL_REGROW_FIELD = 0.3F, CRYSTAL_REGROW_NODE_FIELD = 0.9F;
    /** A block gets a random tick about every 1,365 game ticks at the default rate: ~17.6 a day. */
    public static final float CRYSTAL_REGROW_CHANCE = 1F / 17.6F;
    /** Spirit Skiff diving: Vril a second, speed under water, and the shallowest water it dives in. */
    public static final float SKIFF_DIVE_VRIL_PER_SECOND = 2.0F;
    public static final double SKIFF_DIVE_SPEED = 1.4;
    public static final int SKIFF_DIVE_MIN_DEPTH = 3;

    /** The Vril a crystal regrows on a random tick, as a chance, by the field it stands in. */
    public static float crystalRegrowChance(float field, float corruptionField) {
        if (corruptionField >= 0.3F || field < CRYSTAL_REGROW_FIELD) return 0F;
        return field >= CRYSTAL_REGROW_NODE_FIELD ? CRYSTAL_REGROW_CHANCE * 2F : CRYSTAL_REGROW_CHANCE;
    }

    // ---- Rituals (Rituals.md) ----

    /** Cleansing: corruption removed. */
    public static final float CLEANSING_RITUAL = 0.25F;
    /** Vril Rain: how long, how far, Vril a second beneath it, and extra crop ticks per second. */
    public static final int RAIN_TICKS = 6000, RAIN_RADIUS = 64, RAIN_SPACING = 256;
    public static final float RAIN_VRIL_PER_SECOND = 0.3F;
    public static final int RAIN_GROWTH_TICKS = 48;
    /** Return: how long the Dream Door stays open. */
    public static final int DREAM_DOOR_TICKS = 1200;
    /** Rituals near a Maw: how close. */
    public static final int RETURN_MAW_RANGE = 64;
    /** Sigil-making: a leyline node within this many blocks of the bowl. */
    public static final int SIGIL_NODE_RANGE = 48;
    /** A Turning Sigil needs this many lit candles within {@link Ritual#RADIUS} of its user. */
    public static final int SIGIL_CANDLES = 4;
    /** The Return's second form, to the spawn point (Wayfarer or Seeker 4, a bed in the circle). */
    public static final float HOMEWARD_DOOR_COST = 80F;
    public static final int HOMEWARD_COOLDOWN = 24000;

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
    /** Each tier of an active Hollow Path past the first takes this share off a Hollow cast's corruption. */
    public static final float HOLLOW_TIER_CORRUPTION = 0.1F;

    /** The share of its corruption a Hollow cast leaves on a caster whose active Hollow tier is {@code tier} (0 for none). */
    public static float hollowTierCorruption(int tier) {
        return 1F - HOLLOW_TIER_CORRUPTION * Math.clamp(tier - 1, 0, 4);
    }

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
        return overdraw(missingVril, corruption, hollow, OVERDRAW_CORRUPTION_PER_VRIL);
    }

    /** As {@link #overdraw(float, float, boolean)}, at {@code perVrilCorruption} for each missing
     *  point (Hollow tolerance, Hollow tier 4: {@link #HOLLOW_TOLERANCE_OVERDRAW}). */
    public static Overdraw overdraw(float missingVril, float corruption, boolean hollow, float perVrilCorruption) {
        float missing = Math.max(0F, missingVril);
        float room = Math.max(0F, CORRUPTION_CAP - corruption);
        float absorbed = Math.min(missing, room / perVrilCorruption);
        float perVril = OVERDRAW_DAMAGE_PER_VRIL * (hollow ? HOLLOW_OVERDRAW_DAMAGE : 1F);
        return new Overdraw(absorbed * perVrilCorruption, (missing - absorbed) * perVril);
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
