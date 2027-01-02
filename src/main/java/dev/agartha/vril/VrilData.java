package dev.agartha.vril;

import com.mojang.serialization.Codec;
import dev.agartha.item.VrilFocusItem.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

/**
 * A player's Vril state (design §15.6): Vril, attunement, awakened Paths, corruption, known
 * glyphs, the prepared spell and progress markers. Server-authoritative, kept on death, synced to
 * its own player only ({@link #STREAM_CODEC} carries what the HUD and glyph wheel need).
 */
public final class VrilData implements ValueIOSerializable {
    private float vril = VrilBalance.BASE_MAX_VRIL;
    private int attunement;
    private long creatureRewardDay = -1;
    private int creatureRewards;
    /** Attunement spent at Wayshrines on Path tiers; never above {@link #attunement}. */
    private int attunementSpent;
    /** Path tiers: 0 until awakened, then 1 to {@link VrilBalance#MAX_TIER}. */
    private int keeperTier;
    private int hollowTier;
    private int wayfarerTier;
    private int seekerTier;
    /** No Wayshrine marked for the player (see {@link #shrineMark}). */
    public static final long NO_SHRINE_MARK = Long.MIN_VALUE;
    /** The Wayshrine Elder Ilsa pointed the player to, outlined until they kindle a shrine; its Y
     *  is a guess until {@link #shrineMarkFound} (the shrine block was found in a loaded chunk). */
    private long shrineMark = NO_SHRINE_MARK;
    private boolean shrineMarkFound;
    /** Mark waypoints: block position and the game time they fade, oldest first. */
    private final List<long[]> waypoints = new ArrayList<>();
    /** Recall's anchor: dimension, position and the game day it was set; null when none. */
    private @org.jspecify.annotations.Nullable String recallDimension;
    private long recallPos;
    private long recallDay;
    /** Structures (by start chunk) whose Remembrance vision has already paid attunement. */
    private final Set<Long> remembered = new LinkedHashSet<>();
    /** Game time a Void Collapse scar fades (maximum Vril is lower until then). */
    private long voidScarUntil;
    /** Whether the scar is on now (refreshed each second on the server, synced for the HUD). */
    private boolean scarred;
    private float corruption;
    /** The Hollowed burn-out: game time it ends, or 0. While it lasts Vril stays at 0. */
    private long burnoutUntil;
    /** Max Vril the Seeker's discoveries have added (new biomes); kept for good, like attunement. */
    private float discoveryVril;
    private final Set<Identifier> glyphs = new LinkedHashSet<>();
    /** The original global spell, retained as a fallback for staff profiles in older saves. */
    private final List<Identifier> prepared = new ArrayList<>();
    /** Prepared spell for each focus kind and set of active Paths, keyed as the slot profiles. */
    private final Map<String, List<Identifier>> preparedProfiles = new LinkedHashMap<>();
    /** Legacy/default saved spells, used to seed configurations in saves predating profiles. */
    private final List<List<Identifier>> slots = emptySlots();
    /** Saved quick-cast slots for each canonical set of active Paths. */
    private final Map<String, List<List<Identifier>>> spellSlotProfiles = new LinkedHashMap<>();
    /** Game time each Effect glyph is ready again. Only Effects have cooldowns, so spells with
     *  different Effects can be cast back to back. Not saved (cooldowns are seconds long). */
    private final java.util.Map<Identifier, Long> cooldowns = new java.util.HashMap<>();
    private final Set<Long> visitedNodes = new LinkedHashSet<>();
    private long lastMeditationAttunement = Long.MIN_VALUE / 2;
    private long meditationReadyAt;
    private int kindlings;
    /** The Wayshrines this player has kindled, as "dimension@position" keys: the chapter 3 quest
     *  counts distinct shrines, not Kindlings. */
    private final Set<String> kindledShrines = new LinkedHashSet<>();
    /** What the player calls some of them, by the same keys. */
    private final Map<String, String> shrineNames = new java.util.HashMap<>();
    /** Max Vril widenings bought at shrines ({@link VrilBalance#maxVril(int, int)}). */
    private int widenings;
    /** The node count as synced to the client, which does not receive the node set itself. */
    private int syncedNodeCount;
    /** Awakened Paths that are sealed: they keep their tier, glyphs and mastery, but nothing of
     *  theirs works. At most {@link VrilBalance#MAX_ACTIVE_PATHS} Paths are active. */
    private final Set<VrilPath> quieted = java.util.EnumSet.noneOf(VrilPath.class);
    /** The primary Path, the one the dreams answer to; {@link VrilPath#NONE} before any awakening. */
    private VrilPath primary = VrilPath.NONE;
    /** Insight earned and spent on glyph mastery. */
    private int insight;
    private int insightSpent;
    /** Mastery rank (1 to {@link VrilBalance#MAX_MASTERY}) per Form or Effect; absent is rank 0. */
    private final java.util.Map<Identifier, Integer> mastery = new java.util.LinkedHashMap<>();
    /** The choice made at each mastery rank, oldest first; empty for ranks from pre-choice saves. */
    private final java.util.Map<Identifier, List<Mastery.Choice>> masteryChoices = new java.util.LinkedHashMap<>();
    /** Overworld day numbers on which a meditation completed, the latest few only. */
    private final java.util.TreeSet<Long> meditationDays = new java.util.TreeSet<>();
    /** Older saves counted elapsed tick days, which do not advance when a player sleeps. */
    private boolean legacyMeditationDays;
    /** Spell level (2 to {@link SpellLevels#MAX_LEVEL}) per Form or Effect; absent is level 1. */
    private final java.util.Map<Identifier, Integer> spellLevels = new java.util.LinkedHashMap<>();
    /** The Seeker's explored ground: chunks entered (newest last, capped), biomes and structures
     *  found while the Seeker was the primary Path. Server only, never synced. */
    private final LinkedHashSet<Long> exploredChunks = new LinkedHashSet<>();
    private final Set<String> exploredBiomes = new LinkedHashSet<>();
    private final Set<Long> exploredStructures = new LinkedHashSet<>();
    /** Standing with each {@link Faction}, by ordinal, {@link Faction#MIN} to {@link Faction#MAX}. */
    private final int[] standing = new int[Faction.values().length];
    /** Blocks travelled in Agartha since the last Waymarking, and whether there has been one. */
    private float travelled;
    private boolean waymarked;
    /** Game time each ritual (by id) is ready again for this player. */
    private final Map<String, Long> ritualCooldowns = new LinkedHashMap<>();
    /** Hollow Calm (Communion at a fed altar): game time it ends. */
    private long hollowCalmUntil;
    /** The held focus's signature (FocusSignatures): live state, synced for the HUD, never saved. */
    private final FocusSignatures.State signature = new FocusSignatures.State();
    /** Vril foods and the Vril tonic: game time the next one gives Vril. */
    private long vrilFoodReadyAt;
    /** The Vril Gauntlet's loadout: {@link VrilBalance#GAUNTLET_LOADOUT} spells, set at a shrine. */
    private final List<List<Identifier>> gauntlet = new ArrayList<>(List.of(List.of(), List.of(), List.of()));
    /** Elder Ilsa's The Unbinding done: the Cleansing ritual works from Hollowing on. */
    private boolean unbound;
    /** The form the Steed glyph calls (Binding ritual): 0 stag, 1 cat, 2 serpent. */
    private int steedForm;
    /** Whether a wisp is bound to this player (Binding ritual). */
    private boolean wisp;
    /** Vael sites whose carvings a Seeker (tier 2, Lore-reader) has read, by start chunk. */
    private final Set<Long> loreSites = new LinkedHashSet<>();
    /** Deed counters ({@link Deeds}): ores mined by kind ("ore/coal"), world chests opened ("chests"). */
    private final Map<String, Integer> deeds = new LinkedHashMap<>();
    /** Server-only, never saved: ticks spent crouching for Line-sense, and held with the Hollowbone Charm. */
    private transient int lineSenseTicks;
    private transient int charmTicks;

    /** Server-only, never saved: Insight refunded at load for retired Special mastery ranks, to
     *  tell the player once they log in. */
    private transient int refundedInsight;

    /** Server-only, never saved: a meditation in progress. */
    private transient long meditationShrine = Long.MIN_VALUE;
    private transient int meditationTicks;
    /** Server-only, never saved: the meditation was begun from the Wayshrine dialog, which
     *  holds the player in place instead of crouching. */
    private transient boolean meditationSeated;
    /** Server-only, never saved: Vril drawn from crystals since one last lost a charge. */
    private transient float crystalDraw;

    // ---- Vril ----

    /** Adds Vril drawn from a crystal; returns how many charges that costs the crystal. */
    public int drawFromCrystal(float amount) {
        crystalDraw += Math.max(0F, amount);
        int charges = (int) (crystalDraw / VrilBalance.CRYSTAL_VRIL_PER_CHARGE);
        crystalDraw -= charges * VrilBalance.CRYSTAL_VRIL_PER_CHARGE;
        return charges;
    }

    public float vril() {
        return vril;
    }

    public float maxVril() {
        float max = VrilBalance.maxVril(attunement, widenings) + discoveryVril;
        return scarred ? Math.max(VrilBalance.VOID_SCAR_FLOOR, max - VrilBalance.VOID_SCAR) : max;
    }

    // ---- Phase 6 glyph state: waypoints, Recall, Remembrance, Void scar ----

    public long shrineMark() {
        return shrineMark;
    }

    public boolean shrineMarkFound() {
        return shrineMarkFound;
    }

    /** Marks the Wayshrine at {@code pos} ({@link #NO_SHRINE_MARK} clears it); {@code found} when its Y is exact. */
    public void setShrineMark(long pos, boolean found) {
        shrineMark = pos;
        shrineMarkFound = found && pos != NO_SHRINE_MARK;
    }

    /** Live Mark waypoints as {pos, expiresAt}, oldest first. */
    public List<long[]> waypoints() {
        return waypoints;
    }

    /** Adds a waypoint, dropping the oldest beyond {@code max}. */
    public void addWaypoint(long pos, long expiresAt, int max) {
        waypoints.removeIf(w -> w[0] == pos);
        waypoints.add(new long[] {pos, expiresAt});
        while (waypoints.size() > Math.max(1, max)) waypoints.remove(0);
    }

    /** Drops waypoints that have faded by {@code now}. */
    public void pruneWaypoints(long now) {
        waypoints.removeIf(w -> w[1] <= now);
    }

    public @org.jspecify.annotations.Nullable String recallDimension() {
        return recallDimension;
    }

    public long recallPos() {
        return recallPos;
    }

    public long recallDay() {
        return recallDay;
    }

    public void setRecall(@org.jspecify.annotations.Nullable String dimension, long pos, long day) {
        recallDimension = dimension;
        recallPos = pos;
        recallDay = day;
    }

    /** Records a Remembrance at {@code structure}; returns whether it is the first there. */
    public boolean remember(long structure) {
        return remembered.add(structure);
    }

    public void setVoidScarUntil(long gameTime) {
        voidScarUntil = Math.max(voidScarUntil, gameTime);
    }

    /** Refreshes the scar's on/off state; returns whether it changed. */
    public boolean updateScar(long now) {
        boolean on = now < voidScarUntil;
        if (on == scarred) return false;
        scarred = on;
        if (vril > maxVril()) vril = maxVril();
        return true;
    }

    /** The shrines this player has kindled, as "dimension@x,y,z"-style keys, oldest first. */
    public List<String> kindledShrineKeys() {
        return List.copyOf(kindledShrines);
    }

    public int widenings() {
        return widenings;
    }

    public float discoveryVril() {
        return discoveryVril;
    }

    /** Raises max Vril by {@code amount} for good (a Seeker's new biome). */
    public void addDiscoveryVril(float amount) {
        discoveryVril = Math.max(0F, discoveryVril + amount);
    }

    public void setWidenings(int value) {
        widenings = Math.max(0, value);
        vril = Math.min(vril, maxVril());
    }

    public void setVril(float value) {
        vril = burnoutUntil > 0L ? 0F : Math.clamp(value, 0F, maxVril());
    }

    /** Takes {@code amount} Vril if the caster has it. */
    public boolean spend(float amount) {
        if (vril + 1.0E-4F < amount) return false;
        vril = Math.max(0F, vril - amount);
        return true;
    }

    // ---- Attunement and Paths ----

    public int attunement() {
        return attunement;
    }

    public void addAttunement(int amount) {
        attunement = Math.max(0, attunement + amount);
    }

    public void setAttunement(int value) {
        attunement = Math.max(0, value);
        attunementSpent = Math.min(attunementSpent, attunement);
        vril = Math.min(vril, maxVril());
    }

    /** Attunement earned but not yet spent on Path tiers. Max Vril follows the earned total. */
    public int availableAttunement() {
        return attunement - attunementSpent;
    }

    /** Sets the attunement there is to spend to {@code value} (a debug command). The earned total
     *  follows, so maximum Vril never drops below what was already earned and spent. */
    public void setAvailableAttunement(int value) {
        setAttunement(attunementSpent + Math.clamp(value, 0, Integer.MAX_VALUE - attunementSpent));
    }

    /** Spends {@code amount} available attunement if there is that much. */
    public boolean spendAttunement(int amount) {
        if (availableAttunement() < amount) return false;
        attunementSpent += amount;
        return true;
    }

    // ---- Active and quieted Paths ----

    /** Whether {@code path} is awakened and not quieted. For {@link VrilPath#NONE}: whether any
     *  Path is active, which is what Forms, Modifiers and Pathless Effects need. */
    public boolean active(VrilPath path) {
        if (path == VrilPath.NONE) return VrilPath.AWAKENABLE.stream().anyMatch(this::active);
        return awakened(path) && !quieted.contains(path);
    }

    public boolean quieted(VrilPath path) {
        return path != VrilPath.NONE && awakened(path) && quieted.contains(path);
    }

    /** The active Paths, in {@link VrilPath#AWAKENABLE} order. */
    public List<VrilPath> activePaths() {
        return VrilPath.AWAKENABLE.stream().filter(this::active).toList();
    }

    /** Whether a Path can be awakened or reopened without quieting another. */
    public boolean roomForPath() {
        return activePaths().size() < VrilBalance.MAX_ACTIVE_PATHS;
    }

    /** Seals an active Path. The primary moves to the other active Path, if any. */
    public void quiet(VrilPath path) {
        if (!active(path)) return;
        quieted.add(path);
        if (primary == path) primary = activePaths().isEmpty() ? VrilPath.NONE : activePaths().getFirst();
    }

    /** Unseals a quieted Path. The caller makes room first. */
    public void reopen(VrilPath path) {
        quieted.remove(path);
        if (primary == VrilPath.NONE && active(path)) primary = path;
    }

    /** The tier that counts for {@code path} now: its tier while active, 0 while quieted. */
    public int activeTier(VrilPath path) {
        if (path == VrilPath.NONE) return active(VrilPath.NONE) ? VrilBalance.MAX_TIER : 0;
        return quieted.contains(path) ? 0 : tier(path);
    }

    public VrilPath primary() {
        return active(primary) ? primary : VrilPath.NONE;
    }

    /** Makes an active Path the primary one. */
    public boolean setPrimary(VrilPath path) {
        if (path == VrilPath.NONE || !active(path)) return false;
        primary = path;
        return true;
    }

    /** Older saves could hold three active Paths: keep the two highest (earlier Paths win ties)
     *  and quiet the rest, and pick a primary if there is none. */
    private void enforcePathLimit() {
        quieted.removeIf(path -> path == VrilPath.NONE || !awakened(path));
        while (activePaths().size() > VrilBalance.MAX_ACTIVE_PATHS) {
            VrilPath lowest = null;
            for (VrilPath path : activePaths()) if (lowest == null || tier(path) <= tier(lowest)) lowest = path;
            quieted.add(lowest);
        }
        if (!active(primary)) {
            primary = VrilPath.NONE;
            for (VrilPath path : activePaths()) if (primary == VrilPath.NONE || tier(path) > tier(primary)) primary = path;
        }
    }

    // ---- Insight and mastery ----

    public int insight() {
        return insight;
    }

    /** Insight earned but not yet spent on mastery. */
    public int availableInsight() {
        return insight - insightSpent;
    }

    public void addInsight(int amount) {
        insight = Math.max(0, insight + amount);
        insightSpent = Math.min(insightSpent, insight);
    }

    /** Sets the Insight there is to spend (a debug command); the earned total follows. */
    public void setAvailableInsight(int value) {
        insight = insightSpent + Math.max(0, value);
    }

    public boolean spendInsight(int amount) {
        if (availableInsight() < amount) return false;
        insightSpent += amount;
        return true;
    }

    /** The mastery rank of a Form or Effect, 0 to {@link VrilBalance#MAX_MASTERY}. */
    public int mastery(Identifier glyph) {
        return mastery.getOrDefault(glyph, 0);
    }

    public void setMastery(Identifier glyph, int rank) {
        int r = Math.clamp(rank, 0, VrilBalance.MAX_MASTERY);
        if (r == 0) {
            mastery.remove(glyph);
            masteryChoices.remove(glyph);
        }
        else mastery.put(glyph, r);
        if (r == 0) return;
        // Ranks set this way get stored choices (Strength, Cooldown, Cost in turn) past the ones
        // already bought, so they never fall back to the retired Special schedule.
        List<Mastery.Choice> choices = new ArrayList<>(masteryChoices.getOrDefault(glyph, List.of()));
        while (choices.size() > r) choices.removeLast();
        Mastery.Choice[] fill = {Mastery.Choice.STRENGTH, Mastery.Choice.COOLDOWN, Mastery.Choice.COST};
        while (choices.size() < r) choices.add(fill[choices.size() % fill.length]);
        masteryChoices.put(glyph, List.copyOf(choices));
    }

    public Mastery.Choice masteryChoice(Identifier glyph, int rank) {
        if (rank < 1 || rank > mastery(glyph)) return null;
        List<Mastery.Choice> choices = masteryChoices.get(glyph);
        return choices != null && rank <= choices.size() ? choices.get(rank - 1) : Mastery.legacyChoice(glyph, rank);
    }

    public int masteryCount(Identifier glyph, Mastery.Choice choice) {
        int count = 0;
        for (int rank = 1; rank <= mastery(glyph); rank++) {
            if (masteryChoice(glyph, rank) == choice) count++;
        }
        return count;
    }

    /** Adds the choice for the next rank. The caller validates glyph eligibility, Insight and tier gates. */
    public boolean addMasteryChoice(Identifier glyph, Mastery.Choice choice) {
        int rank = mastery(glyph);
        if (rank >= VrilBalance.MAX_MASTERY) return false;
        List<Mastery.Choice> choices = new java.util.ArrayList<>(masteryChoices.getOrDefault(glyph, List.of()));
        while (choices.size() < rank) choices.add(Mastery.legacyChoice(glyph, choices.size() + 1));
        choices.add(choice);
        masteryChoices.put(glyph, List.copyOf(choices));
        mastery.put(glyph, rank + 1);
        return true;
    }

    public java.util.Map<Identifier, Integer> masteryRanks() {
        return Collections.unmodifiableMap(mastery);
    }

    /**
     * Mastery Specials were retired in 2.0.4 (the specials moved to spell levels 5 and 10): every
     * glyph with a Special rank loses all its ranks, and the Insight they cost comes back. Returns
     * the Insight refunded.
     */
    public int refundLegacySpecials() {
        int refund = 0;
        for (Identifier glyph : List.copyOf(mastery.keySet())) {
            if (masteryCount(glyph, Mastery.Choice.SPECIAL) == 0) continue;
            for (int rank = 1; rank <= mastery(glyph); rank++) refund += VrilBalance.masteryInsight(rank);
            mastery.remove(glyph);
            masteryChoices.remove(glyph);
        }
        insightSpent = Math.max(0, insightSpent - refund);
        return refund;
    }

    /** Insight refunded at load (see {@link #refundLegacySpecials}); reading it clears it. */
    public int takeRefundedInsight() {
        int refund = refundedInsight;
        refundedInsight = 0;
        return refund;
    }

    // ---- Spell levels ----

    /** The level of a Form or Effect, 1 to {@link SpellLevels#MAX_LEVEL}. */
    public int spellLevel(Identifier glyph) {
        return spellLevels.getOrDefault(glyph, 1);
    }

    public void setSpellLevel(Identifier glyph, int level) {
        int l = Math.clamp(level, 1, SpellLevels.MAX_LEVEL);
        if (l <= 1) spellLevels.remove(glyph);
        else spellLevels.put(glyph, l);
    }

    public java.util.Map<Identifier, Integer> spellLevels() {
        return Collections.unmodifiableMap(spellLevels);
    }

    // ---- Seeker: explored ground ----

    /** Records a chunk entered; returns whether it is new. Only the newest
     *  {@link VrilBalance#SEEKER_CHUNKS_KEPT} are remembered. */
    public boolean exploreChunk(long key) {
        if (exploredChunks.contains(key)) return false;
        exploredChunks.add(key);
        while (exploredChunks.size() > VrilBalance.SEEKER_CHUNKS_KEPT) {
            exploredChunks.remove(exploredChunks.iterator().next());
        }
        return true;
    }

    public boolean exploreBiome(String biome) {
        return exploredBiomes.add(biome);
    }

    public boolean exploreStructure(long key) {
        return exploredStructures.add(key);
    }

    public int exploredChunkCount() {
        return exploredChunks.size();
    }

    /** Returns every spent Insight point and clears all ranks (the Unlearning). */
    public void unlearnMastery() {
        mastery.clear();
        masteryChoices.clear();
        insightSpent = 0;
    }

    // ---- Meditation days ----

    /** The Overworld day containing the supplied day time, including nights skipped by sleep. */
    public static long meditationDay(long dayTime) {
        return Math.floorDiv(dayTime, 24000L);
    }

    /**
     * Translate old elapsed-time day numbers onto the Overworld day clock once on load.
     * Their ages are approximate because skipped nights were not recorded in old saves.
     */
    public void useOverworldMeditationClock(long dayTime, long gameTime) {
        if (!legacyMeditationDays) return;
        long offset = meditationDay(dayTime) - meditationDay(gameTime);
        var migrated = new java.util.TreeSet<Long>();
        for (long day : meditationDays) migrated.add(day + offset);
        meditationDays.clear();
        meditationDays.addAll(migrated);
        legacyMeditationDays = false;
    }

    /** Records that a meditation completed on game day {@code day}. */
    public void recordMeditationDay(long day) {
        meditationDays.add(day);
        while (meditationDays.size() > VrilBalance.MEDITATION_DAYS_KEPT) meditationDays.pollFirst();
    }

    /** How many of the {@code window} game days ending with {@code today} had a meditation. */
    public int meditationDaysWithin(long today, int window) {
        return meditationDays.subSet(today - window + 1, true, today, true).size();
    }

    public boolean awakened(VrilPath path) {
        return switch (path) {
            case KEEPER -> keeperTier > 0;
            case HOLLOW -> hollowTier > 0;
            case WAYFARER -> wayfarerTier > 0;
            case SEEKER -> seekerTier > 0;
            case NONE -> keeperTier > 0 || hollowTier > 0 || wayfarerTier > 0 || seekerTier > 0;
        };
    }

    /** Awakens a Path at tier 1 (no change if already awakened). The first Path is primary. */
    public void awaken(VrilPath path) {
        if (path == VrilPath.NONE || tier(path) > 0) return;
        setTier(path, 1);
        if (primary() == VrilPath.NONE) primary = path;
    }

    public int tier(VrilPath path) {
        return switch (path) {
            case KEEPER -> keeperTier;
            case HOLLOW -> hollowTier;
            case WAYFARER -> wayfarerTier;
            case SEEKER -> seekerTier;
            case NONE -> awakened(VrilPath.NONE) ? VrilBalance.MAX_TIER : 0;
        };
    }

    public void setTier(VrilPath path, int tier) {
        int t = Math.clamp(tier, 0, VrilBalance.MAX_TIER);
        switch (path) {
            case KEEPER -> keeperTier = t;
            case HOLLOW -> hollowTier = t;
            case WAYFARER -> wayfarerTier = t;
            case SEEKER -> seekerTier = t;
            case NONE -> { }
        }
    }

    // ---- Corruption ----

    /** Kills and cures share a daily allowance, including when a Path is quieted or the player dies. */
    public boolean claimCreatureReward(long day) {
        if (day != creatureRewardDay) {
            creatureRewardDay = day;
            creatureRewards = 0;
        }
        if (creatureRewards >= 5) return false;
        creatureRewards++;
        return true;
    }

    public float corruption() {
        return corruption;
    }

    public void setCorruption(float value) {
        corruption = Math.clamp(value, 0F, VrilBalance.CORRUPTION_CAP);
    }

    public void addCorruption(float amount) {
        corruption = VrilBalance.addCorruption(corruption, amount);
    }

    public int stage() {
        return VrilBalance.stage(corruption);
    }

    /** Whether the Hollowed burn-out is on: Vril held at 0, no casting, no rituals. */
    public boolean burntOut() {
        return burnoutUntil > 0L;
    }

    /** Game time the burn-out ends, or 0. */
    public long burnoutUntil() {
        return burnoutUntil;
    }

    /** Starts the burn-out: Vril to 0 until {@code until}, corruption back to {@link VrilBalance#BURNOUT_CORRUPTION}. */
    public void burnOut(long until) {
        burnoutUntil = Math.max(1L, until);
        vril = 0F;
        corruption = VrilBalance.BURNOUT_CORRUPTION;
    }

    public void endBurnout() {
        burnoutUntil = 0L;
    }

    // ---- Glyphs and the prepared spell ----

    public Set<Identifier> glyphs() {
        return Collections.unmodifiableSet(glyphs);
    }

    public boolean learn(Identifier glyph) {
        return glyphs.add(glyph);
    }

    /** Forgets one glyph (a lesson dream's borrowed glyphs); clears every prepared spell that used it. */
    public boolean forget(Identifier glyph) {
        if (!glyphs.remove(glyph)) return false;
        if (prepared.contains(glyph)) prepared.clear();
        preparedProfiles.replaceAll((key, spell) -> spell.contains(glyph) ? List.of() : spell);
        return true;
    }

    /** A deed counter ({@link Deeds}); 0 when never counted. */
    public int deed(String key) {
        return deeds.getOrDefault(key, 0);
    }

    /** Adds one to a deed counter and returns the new count. */
    public int countDeed(String key) {
        return deeds.merge(key, 1, Integer::sum);
    }

    public void setDeed(String key, int value) {
        if (value <= 0) deeds.remove(key);
        else deeds.put(key, value);
    }

    public void forgetAll() {
        glyphs.clear();
        prepared.clear();
        preparedProfiles.clear();
    }

    /** The prepared spell a Spiritwood Staff right-clicks (saves predating profiles). */
    public List<Identifier> prepared() {
        return prepared(dev.agartha.item.VrilFocusItem.Kind.STAFF);
    }

    /**
     * The spell {@code focus} right-clicks. Each focus kind keeps its own, and within a kind each
     * set of active Paths its own, like the saved slots; the Spiritwood Staff's fall back to the
     * legacy spell from saves predating profiles.
     */
    public List<Identifier> prepared(dev.agartha.item.VrilFocusItem.Kind focus) {
        String key = spellSlotProfileKey(focus);
        if (focus != dev.agartha.item.VrilFocusItem.Kind.STAFF) {
            return preparedProfiles.getOrDefault(key, List.of());
        }
        return preparedProfiles.getOrDefault(key, Collections.unmodifiableList(prepared));
    }

    public void prepare(List<Identifier> spell) {
        prepare(dev.agartha.item.VrilFocusItem.Kind.STAFF, spell);
    }

    public void prepare(dev.agartha.item.VrilFocusItem.Kind focus, List<Identifier> spell) {
        preparedProfiles.put(spellSlotProfileKey(focus), List.copyOf(spell));
    }

    /** Game time the Effect {@code effect} is ready again; 0 if it never cooled down. */
    public long cooldownUntil(Identifier effect) {
        return cooldowns.getOrDefault(effect, 0L);
    }

    public void setCooldownUntil(Identifier effect, long gameTime) {
        cooldowns.put(effect, gameTime);
    }

    /** A copy of every Effect's ready-again time (Hindsight keeps these). */
    public java.util.Map<Identifier, Long> cooldownsCopy() {
        return java.util.Map.copyOf(cooldowns);
    }

    public void clearCooldowns() {
        cooldowns.clear();
    }

    // ---- Progress markers ----

    /** Records a first visit to the leyline node of grid cell (cx, cz); false if already visited. */
    public boolean visitNode(int cx, int cz) {
        return visitedNodes.add(((long) cx << 32) | (cz & 0xFFFFFFFFL));
    }

    /** Whether the leyline node of grid cell (cx, cz) has been visited (server side). */
    public boolean visitedNode(int cx, int cz) {
        return visitedNodes.contains(((long) cx << 32) | (cz & 0xFFFFFFFFL));
    }

    public int visitedNodeCount() {
        return Math.max(visitedNodes.size(), syncedNodeCount);
    }

    public int kindlings() {
        return kindlings;
    }

    public void recordKindling() {
        kindlings++;
    }

    /** Records a Kindling of the Wayshrine at {@code pos} in {@code dimension}; returns whether
     *  this player had not kindled that shrine before. */
    public boolean recordKindledShrine(net.minecraft.resources.Identifier dimension, long pos) {
        return kindledShrines.add(dimension + "@" + pos);
    }

    /** The player's own name for a shrine they have kindled, or "" (server side only; not synced). */
    public String shrineName(net.minecraft.resources.Identifier dimension, long pos) {
        return shrineNames.getOrDefault(dimension + "@" + pos, "");
    }

    /** Names a shrine this player has kindled; an empty name forgets it. False when they never kindled it. */
    public boolean nameShrine(net.minecraft.resources.Identifier dimension, long pos, String name) {
        String key = dimension + "@" + pos;
        if (!kindledShrines.contains(key)) return false;
        if (name.isEmpty()) shrineNames.remove(key);
        else shrineNames.put(key, name);
        return true;
    }

    /** How many different Wayshrines this player has kindled (server side only; not synced). */
    public int kindledShrineCount() {
        return kindledShrines.size();
    }

    public boolean meditationAttunementDue(long gameTime) {
        return gameTime - lastMeditationAttunement >= VrilBalance.MEDITATION_ATTUNEMENT_INTERVAL;
    }

    public void markMeditationAttunement(long gameTime) {
        lastMeditationAttunement = gameTime;
    }

    public long meditationReadyAt() {
        return meditationReadyAt;
    }

    public void setMeditationReadyAt(long gameTime) {
        meditationReadyAt = gameTime;
    }

    // ---- Transient meditation state ----

    public boolean meditating() {
        return meditationShrine != Long.MIN_VALUE;
    }

    public long meditationShrine() {
        return meditationShrine;
    }

    public void startMeditation(long shrinePos, boolean seated) {
        meditationShrine = shrinePos;
        meditationTicks = 0;
        meditationSeated = seated;
    }

    public boolean meditationSeated() {
        return meditationSeated;
    }

    public int meditationTicks() {
        return meditationTicks;
    }

    /** Advances the meditation by one tick and returns the ticks done so far. */
    public int tickMeditation() {
        return ++meditationTicks;
    }

    public void stopMeditation() {
        meditationShrine = Long.MIN_VALUE;
        meditationTicks = 0;
        meditationSeated = false;
    }

    /** Resets everything to a fresh, unawakened player. */
    public void reset() {
        vril = VrilBalance.BASE_MAX_VRIL;
        burnoutUntil = 0L;
        attunement = 0;
        attunementSpent = 0;
        creatureRewardDay = -1;
        creatureRewards = 0;
        keeperTier = 0;
        hollowTier = 0;
        wayfarerTier = 0;
        seekerTier = 0;
        waypoints.clear();
        recallDimension = null;
        shrineMark = NO_SHRINE_MARK;
        shrineMarkFound = false;
        remembered.clear();
        voidScarUntil = 0L;
        scarred = false;
        corruption = 0F;
        glyphs.clear();
        prepared.clear();
        preparedProfiles.clear();
        cooldowns.clear();
        visitedNodes.clear();
        lastMeditationAttunement = Long.MIN_VALUE / 2;
        meditationReadyAt = 0L;
        kindlings = 0;
        kindledShrines.clear();
        shrineNames.clear();
        widenings = 0;
        discoveryVril = 0F;
        quieted.clear();
        primary = VrilPath.NONE;
        insight = 0;
        insightSpent = 0;
        mastery.clear();
        masteryChoices.clear();
        meditationDays.clear();
        legacyMeditationDays = false;
        spellLevels.clear();
        exploredChunks.clear();
        exploredBiomes.clear();
        exploredStructures.clear();
        for (int i = 0; i < SPELL_SLOTS; i++) slots.set(i, List.of());
        spellSlotProfiles.clear();
        java.util.Arrays.fill(standing, 0);
        travelled = 0F;
        waymarked = false;
        ritualCooldowns.clear();
        hollowCalmUntil = 0L;
        vrilFoodReadyAt = 0L;
        for (int i = 0; i < gauntlet.size(); i++) gauntlet.set(i, List.of());
        unbound = false;
        steedForm = 0;
        wisp = false;
        loreSites.clear();
        deeds.clear();
        stopMeditation();
    }

    // ---- Factions, rituals and items ----

    public int standing(Faction faction) {
        return standing[faction.ordinal()];
    }

    public void setStanding(Faction faction, int value) {
        standing[faction.ordinal()] = Math.clamp(value, Faction.MIN, Faction.MAX);
    }

    /** Standing with the faction {@code path} answers to; 0 for {@link VrilPath#NONE}. */
    public int standing(VrilPath path) {
        Faction f = Faction.of(path);
        return f == null ? 0 : standing(f);
    }

    public float travelled() {
        return travelled;
    }

    public void travel(float blocks) {
        travelled = Math.min(1_000_000F, travelled + Math.max(0F, blocks));
    }

    public boolean waymarked() {
        return waymarked;
    }

    /** A Waymarking completed: it uses up {@code spent} blocks of the road, and any more banked
     *  stays for the next one (so a long journey can light several shrines in a row). */
    public void markWay(float spent) {
        waymarked = true;
        travelled = Math.max(0F, travelled - Math.max(0F, spent));
    }

    public long ritualReadyAt(String ritual) {
        return ritualCooldowns.getOrDefault(ritual, 0L);
    }

    public void setRitualReadyAt(String ritual, long gameTime) {
        ritualCooldowns.put(ritual, gameTime);
    }

    /** The focus signatures' live state (FocusSignatures). */
    public FocusSignatures.State signature() {
        return signature;
    }

    public long hollowCalmUntil() {
        return hollowCalmUntil;
    }

    public void setHollowCalmUntil(long gameTime) {
        hollowCalmUntil = gameTime;
    }

    public long vrilFoodReadyAt() {
        return vrilFoodReadyAt;
    }

    public void setVrilFoodReadyAt(long gameTime) {
        vrilFoodReadyAt = gameTime;
    }

    public List<Identifier> gauntletSpell(int slot) {
        return slot >= 0 && slot < gauntlet.size() ? gauntlet.get(slot) : List.of();
    }

    public void setGauntletSpell(int slot, List<Identifier> spell) {
        if (slot >= 0 && slot < gauntlet.size()) gauntlet.set(slot, List.copyOf(spell));
    }

    public boolean unbound() {
        return unbound;
    }

    public void setUnbound(boolean value) {
        unbound = value;
    }

    public int steedForm() {
        return steedForm;
    }

    public void setSteedForm(int form) {
        steedForm = Math.clamp(form, 0, 2);
    }

    public boolean wisp() {
        return wisp;
    }

    public void setWisp(boolean value) {
        wisp = value;
    }

    /** Records a Vael site read by a Lore-reader; returns whether it is new. */
    public boolean readLore(long site) {
        return loreSites.add(site);
    }

    /** One more interval spent crouching for Line-sense; returns the total, or resets it to 0. */
    public int lineSense(boolean crouching) {
        lineSenseTicks = crouching ? lineSenseTicks + 1 : 0;
        return lineSenseTicks;
    }

    /** One more second holding the Hollowbone Charm; returns the total, or resets it to 0. */
    public int charmHeld(boolean held) {
        charmTicks = held ? charmTicks + 1 : 0;
        return charmTicks;
    }

    // ---- Saved spells ----

    /** How many spells the glyph wheel can save (keys 1 to 5). */
    public static final int SPELL_SLOTS = 6;

    private static List<List<Identifier>> emptySlots() {
        List<List<Identifier>> list = new ArrayList<>(SPELL_SLOTS);
        for (int i = 0; i < SPELL_SLOTS; i++) list.add(List.of());
        return list;
    }

    private static List<List<Identifier>> copySlots(List<List<Identifier>> source) {
        List<List<Identifier>> copy = emptySlots();
        for (int i = 0; i < Math.min(SPELL_SLOTS, source.size()); i++) {
            copy.set(i, List.copyOf(source.get(i)));
        }
        return copy;
    }

    /**
     * Each focus kind keeps its own saved spells, and within a kind each set of active Paths its
     * own loadout (ordering does not create a second profile). The Spiritwood Staff's profiles
     * are keyed by the Paths alone, as all saved spells were before focuses had their own; the
     * other kinds are prefixed ("rod@keeper+seeker") and start empty.
     */
    private String spellSlotProfileKey(dev.agartha.item.VrilFocusItem.Kind focus) {
        String paths = String.join("+", activePaths().stream().map(VrilPath::getSerializedName).sorted().toList());
        return focus == dev.agartha.item.VrilFocusItem.Kind.STAFF ? paths
                : focus.name().toLowerCase(java.util.Locale.ROOT) + "@" + paths;
    }

    private static final List<List<Identifier>> NO_SLOTS = emptySlots();

    private List<List<Identifier>> selectedSpellSlots(dev.agartha.item.VrilFocusItem.Kind focus) {
        String key = spellSlotProfileKey(focus);
        if (focus != dev.agartha.item.VrilFocusItem.Kind.STAFF) return spellSlotProfiles.getOrDefault(key, NO_SLOTS);
        return key.isEmpty() ? slots : spellSlotProfiles.getOrDefault(key, slots);
    }

    /** The spell {@code focus} has saved in {@code slot} (0-based); empty when none. */
    public List<Identifier> slot(dev.agartha.item.VrilFocusItem.Kind focus, int slot) {
        List<List<Identifier>> selected = selectedSpellSlots(focus);
        return slot >= 0 && slot < SPELL_SLOTS ? selected.get(slot) : List.of();
    }

    public void setSlot(dev.agartha.item.VrilFocusItem.Kind focus, int slot, List<Identifier> glyphs) {
        if (slot < 0 || slot >= SPELL_SLOTS) return;
        String key = spellSlotProfileKey(focus);
        List<List<Identifier>> selected;
        if (focus != dev.agartha.item.VrilFocusItem.Kind.STAFF) selected = spellSlotProfiles.computeIfAbsent(key, ignored -> emptySlots());
        else selected = key.isEmpty() ? slots : spellSlotProfiles.computeIfAbsent(key, ignored -> copySlots(slots));
        selected.set(slot, List.copyOf(glyphs));
    }

    public boolean hasSavedSpells(Kind focus) {
        return selectedSpellSlots(focus).stream().anyMatch(spell -> !spell.isEmpty());
    }

    /** Matching slots in the active Path profile that the destination can cast. */
    public List<Integer> copyableSlots(Kind source, Kind target) {
        if (source == target || source == Kind.GAUNTLET) return List.of();
        int limit = target == Kind.GAUNTLET ? VrilBalance.GAUNTLET_LOADOUT : SPELL_SLOTS;
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            List<Identifier> spell = slot(source, i);
            if (spell.size() < 2 || spell.size() > target.maxLength()) continue;
            if (!target.supportsForm(spell.getFirst().getPath())) continue;
            result.add(i);
        }
        return result;
    }

    /** Copy only eligible spells, leaving gaps and incompatible slots alone. */
    void copySavedSpells(Kind source, Kind target, List<Integer> slotsToCopy) {
        for (int i : slotsToCopy) {
            if (target == Kind.GAUNTLET) setGauntletSpell(i, slot(source, i));
            else setSlot(target, i, slot(source, i));
        }
    }

    // ---- Persistence ----

    @Override
    public void serialize(ValueOutput output) {
        output.putFloat("vril", vril);
        output.putInt("attunement", attunement);
        output.putLong("creature_reward_day", creatureRewardDay);
        output.putInt("creature_rewards", creatureRewards);
        output.putInt("attunement_spent", attunementSpent);
        output.putInt("keeper_tier", keeperTier);
        output.putInt("hollow_tier", hollowTier);
        output.putInt("wayfarer_tier", wayfarerTier);
        output.putInt("seeker_tier", seekerTier);
        ValueOutput.TypedOutputList<List<Long>> waypointList = output.list("waypoints", Codec.LONG.listOf());
        waypoints.forEach(w -> waypointList.add(List.of(w[0], w[1])));
        if (shrineMark != NO_SHRINE_MARK) {
            output.putLong("shrine_mark", shrineMark);
            output.putBoolean("shrine_mark_found", shrineMarkFound);
        }
        if (recallDimension != null) {
            output.putString("recall_dimension", recallDimension);
            output.putLong("recall_pos", recallPos);
            output.putLong("recall_day", recallDay);
        }
        ValueOutput.TypedOutputList<Long> rememberedList = output.list("remembered", Codec.LONG);
        remembered.forEach(rememberedList::add);
        output.putLong("void_scar_until", voidScarUntil);
        output.putFloat("corruption", corruption);
        output.putLong("burnout_until", burnoutUntil);
        output.putFloat("discovery_vril", discoveryVril);
        ValueOutput.TypedOutputList<Identifier> glyphList = output.list("glyphs", Identifier.CODEC);
        glyphs.forEach(glyphList::add);
        ValueOutput.TypedOutputList<Identifier> preparedList = output.list("prepared", Identifier.CODEC);
        prepared.forEach(preparedList::add);
        output.store("prepared_profiles", PREPARED_PROFILES_CODEC, Map.copyOf(preparedProfiles));
        ValueOutput.TypedOutputList<Long> nodeList = output.list("visited_nodes", Codec.LONG);
        visitedNodes.forEach(nodeList::add);
        output.putLong("last_meditation_attunement", lastMeditationAttunement);
        output.putLong("meditation_ready_at", meditationReadyAt);
        output.putBoolean("meditation_days_overworld_clock", !legacyMeditationDays);
        output.putInt("kindlings", kindlings);
        ValueOutput.TypedOutputList<String> shrineList = output.list("kindled_shrines", Codec.STRING);
        kindledShrines.forEach(shrineList::add);
        output.store("shrine_names", SHRINE_NAMES_CODEC, Map.copyOf(shrineNames));
        output.putInt("widenings", widenings);
        ValueOutput.TypedOutputList<List<Identifier>> slotList = output.list("spell_slots", Identifier.CODEC.listOf());
        slots.forEach(slotList::add);
        output.store("spell_slot_profiles", SPELL_SLOT_PROFILES_CODEC, Map.copyOf(spellSlotProfiles));
        ValueOutput.TypedOutputList<VrilPath> quietList = output.list("quieted_paths", VrilPath.CODEC);
        quieted.forEach(quietList::add);
        output.store("primary_path", VrilPath.CODEC, primary);
        output.putInt("insight", insight);
        output.putInt("insight_spent", insightSpent);
        output.store("mastery", MASTERY_CODEC, java.util.Map.copyOf(mastery));
        output.store("mastery_choices", MASTERY_CHOICES_CODEC, java.util.Map.copyOf(masteryChoices));
        ValueOutput.TypedOutputList<Long> dayList = output.list("meditation_days", Codec.LONG);
        meditationDays.forEach(dayList::add);
        output.store("spell_levels", SPELL_LEVELS_CODEC, java.util.Map.copyOf(spellLevels));
        output.store("explored_chunks", Codec.LONG_STREAM, exploredChunks.stream().mapToLong(Long::longValue));
        ValueOutput.TypedOutputList<String> biomeList = output.list("explored_biomes", Codec.STRING);
        exploredBiomes.forEach(biomeList::add);
        output.store("explored_structures", Codec.LONG_STREAM, exploredStructures.stream().mapToLong(Long::longValue));
        output.store("standing", STANDING_CODEC, standingMap());
        output.putFloat("travelled", travelled);
        output.putBoolean("waymarked", waymarked);
        output.store("ritual_cooldowns", RITUAL_COOLDOWNS_CODEC, Map.copyOf(ritualCooldowns));
        output.putLong("hollow_calm_until", hollowCalmUntil);
        output.putLong("vril_food_ready_at", vrilFoodReadyAt);
        ValueOutput.TypedOutputList<List<Identifier>> gauntletList = output.list("gauntlet", Identifier.CODEC.listOf());
        gauntlet.forEach(gauntletList::add);
        output.putBoolean("unbound", unbound);
        output.putInt("steed_form", steedForm);
        output.putBoolean("wisp", wisp);
        output.store("lore_sites", Codec.LONG_STREAM, loreSites.stream().mapToLong(Long::longValue));
        output.store("deeds", DEEDS_CODEC, Map.copyOf(deeds));
    }

    private static final Codec<Map<String, String>> SHRINE_NAMES_CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING);
    private static final Codec<Map<String, Integer>> DEEDS_CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT);

    private static final Codec<Map<Faction, Integer>> STANDING_CODEC =
            Codec.unboundedMap(Faction.CODEC, Codec.intRange(Faction.MIN, Faction.MAX));
    private static final Codec<Map<String, Long>> RITUAL_COOLDOWNS_CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG);

    private Map<Faction, Integer> standingMap() {
        Map<Faction, Integer> map = new java.util.EnumMap<>(Faction.class);
        for (Faction f : Faction.values()) if (standing[f.ordinal()] != 0) map.put(f, standing[f.ordinal()]);
        return map;
    }

    private static final Codec<java.util.Map<Identifier, Integer>> SPELL_LEVELS_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.intRange(1, SpellLevels.MAX_LEVEL));

    private static final Codec<java.util.Map<Identifier, Integer>> MASTERY_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.intRange(0, VrilBalance.MAX_MASTERY));
    private static final Codec<java.util.Map<Identifier, List<Mastery.Choice>>> MASTERY_CHOICES_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Mastery.Choice.CODEC.listOf());
    // Five focus kinds, each with a profile for zero, one or two of the four Paths.
    private static final int MAX_SPELL_PROFILES = 55;
    private static final Codec<Map<String, List<List<Identifier>>>> SPELL_SLOT_PROFILES_CODEC =
            Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf().listOf());
    private static final Codec<Map<String, List<Identifier>>> PREPARED_PROFILES_CODEC =
            Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf());

    @Override
    public void deserialize(ValueInput input) {
        attunement = Math.max(0, input.getIntOr("attunement", 0));
        creatureRewardDay = input.getLongOr("creature_reward_day", -1L);
        creatureRewards = Math.max(0, input.getIntOr("creature_rewards", 0));
        attunementSpent = Math.clamp(input.getIntOr("attunement_spent", 0), 0, attunement);
        // Paths are awakened only at a shrine. Development saves from when the Kindling awakened
        // the Keeper by itself (keeper_awakened / hollow_awakened, no tier) start dormant.
        keeperTier = Math.clamp(input.getIntOr("keeper_tier", 0), 0, VrilBalance.MAX_TIER);
        hollowTier = Math.clamp(input.getIntOr("hollow_tier", 0), 0, VrilBalance.MAX_TIER);
        wayfarerTier = Math.clamp(input.getIntOr("wayfarer_tier", 0), 0, VrilBalance.MAX_TIER);
        corruption = Math.clamp(input.getFloatOr("corruption", 0F), 0F, VrilBalance.CORRUPTION_CAP);
        widenings = Math.max(0, input.getIntOr("widenings", 0));
        burnoutUntil = Math.max(0L, input.getLongOr("burnout_until", 0L));
        discoveryVril = Math.max(0F, input.getFloatOr("discovery_vril", 0F));
        vril = burnoutUntil > 0L ? 0F : Math.clamp(input.getFloatOr("vril", VrilBalance.BASE_MAX_VRIL), 0F, maxVril());
        glyphs.clear();
        input.listOrEmpty("glyphs", Identifier.CODEC).stream().forEach(glyphs::add);
        prepared.clear();
        input.listOrEmpty("prepared", Identifier.CODEC).stream().forEach(prepared::add);
        preparedProfiles.clear();
        input.read("prepared_profiles", PREPARED_PROFILES_CODEC).ifPresent(profiles ->
            profiles.forEach((key, spell) -> preparedProfiles.put(key, List.copyOf(spell))));
        cooldowns.clear();
        visitedNodes.clear();
        input.listOrEmpty("visited_nodes", Codec.LONG).stream().forEach(visitedNodes::add);
        lastMeditationAttunement = input.getLongOr("last_meditation_attunement", Long.MIN_VALUE / 2);
        meditationReadyAt = input.getLongOr("meditation_ready_at", 0L);
        kindlings = Math.max(0, input.getIntOr("kindlings", 0));
        kindledShrines.clear();
        input.listOrEmpty("kindled_shrines", Codec.STRING).stream().forEach(kindledShrines::add);
        shrineNames.clear();
        input.read("shrine_names", SHRINE_NAMES_CODEC).ifPresent(shrineNames::putAll);
        List<List<Identifier>> saved = input.listOrEmpty("spell_slots", Identifier.CODEC.listOf()).stream().toList();
        for (int i = 0; i < SPELL_SLOTS; i++) slots.set(i, i < saved.size() ? List.copyOf(saved.get(i)) : List.of());
        spellSlotProfiles.clear();
        input.read("spell_slot_profiles", SPELL_SLOT_PROFILES_CODEC).ifPresent(profiles ->
            profiles.forEach((key, profile) -> spellSlotProfiles.put(key, copySlots(profile))));
        quieted.clear();
        input.listOrEmpty("quieted_paths", VrilPath.CODEC).stream().forEach(quieted::add);
        primary = input.read("primary_path", VrilPath.CODEC).orElse(VrilPath.NONE);
        insight = Math.max(0, input.getIntOr("insight", 0));
        insightSpent = Math.clamp(input.getIntOr("insight_spent", 0), 0, insight);
        mastery.clear();
        input.read("mastery", MASTERY_CODEC).ifPresent(m -> m.forEach(this::setMastery));
        masteryChoices.clear();
        input.read("mastery_choices", MASTERY_CHOICES_CODEC).ifPresent(savedChoices -> savedChoices.forEach((glyph, choices) -> {
            int rank = Math.min(mastery(glyph), Math.min(VrilBalance.MAX_MASTERY, choices.size()));
            if (rank > 0) masteryChoices.put(glyph, List.copyOf(choices.subList(0, rank)));
        }));
        meditationDays.clear();
        input.listOrEmpty("meditation_days", Codec.LONG).stream().forEach(this::recordMeditationDay);
        legacyMeditationDays = !meditationDays.isEmpty()
                && !input.getBooleanOr("meditation_days_overworld_clock", false);
        refundedInsight = refundLegacySpecials();
        spellLevels.clear();
        input.read("spell_levels", SPELL_LEVELS_CODEC).ifPresent(m -> m.forEach(this::setSpellLevel));
        exploredChunks.clear();
        input.read("explored_chunks", Codec.LONG_STREAM).ifPresent(a -> a.forEach(this::exploreChunk));
        exploredBiomes.clear();
        input.listOrEmpty("explored_biomes", Codec.STRING).stream().forEach(exploredBiomes::add);
        exploredStructures.clear();
        input.read("explored_structures", Codec.LONG_STREAM).ifPresent(a -> a.forEach(exploredStructures::add));
        seekerTier = Math.clamp(input.getIntOr("seeker_tier", 0), 0, VrilBalance.MAX_TIER);
        waypoints.clear();
        input.listOrEmpty("waypoints", Codec.LONG.listOf()).stream()
                .filter(w -> w.size() == 2).forEach(w -> waypoints.add(new long[] {w.get(0), w.get(1)}));
        recallDimension = input.getString("recall_dimension").orElse(null);
        shrineMark = input.getLongOr("shrine_mark", NO_SHRINE_MARK);
        shrineMarkFound = shrineMark != NO_SHRINE_MARK && input.getBooleanOr("shrine_mark_found", false);
        recallPos = input.getLongOr("recall_pos", 0L);
        recallDay = input.getLongOr("recall_day", 0L);
        remembered.clear();
        input.listOrEmpty("remembered", Codec.LONG).stream().forEach(remembered::add);
        voidScarUntil = input.getLongOr("void_scar_until", 0L);
        java.util.Arrays.fill(standing, 0);
        input.read("standing", STANDING_CODEC).ifPresent(m -> m.forEach(this::setStanding));
        travelled = Math.max(0F, input.getFloatOr("travelled", 0F));
        waymarked = input.getBooleanOr("waymarked", false);
        ritualCooldowns.clear();
        input.read("ritual_cooldowns", RITUAL_COOLDOWNS_CODEC).ifPresent(ritualCooldowns::putAll);
        hollowCalmUntil = input.getLongOr("hollow_calm_until", 0L);
        vrilFoodReadyAt = input.getLongOr("vril_food_ready_at", 0L);
        List<List<Identifier>> savedGauntlet = input.listOrEmpty("gauntlet", Identifier.CODEC.listOf()).stream().toList();
        for (int i = 0; i < gauntlet.size(); i++) {
            gauntlet.set(i, i < savedGauntlet.size() && savedGauntlet.get(i).size() <= SpellGrammar.MAX_LENGTH
                    ? List.copyOf(savedGauntlet.get(i)) : List.of());
        }
        unbound = input.getBooleanOr("unbound", false);
        steedForm = Math.clamp(input.getIntOr("steed_form", 0), 0, 2);
        wisp = input.getBooleanOr("wisp", false);
        loreSites.clear();
        input.read("lore_sites", Codec.LONG_STREAM).ifPresent(a -> a.forEach(loreSites::add));
        deeds.clear();
        input.read("deeds", DEEDS_CODEC).ifPresent(m -> m.forEach(this::setDeed));
        enforcePathLimit();
        stopMeditation();
    }

    // ---- Client sync (own player only) ----

    public static final StreamCodec<RegistryFriendlyByteBuf, VrilData> STREAM_CODEC =
            StreamCodec.of(VrilData::write, VrilData::read);

    private static void write(RegistryFriendlyByteBuf buf, VrilData d) {
        buf.writeFloat(d.vril);
        buf.writeVarInt(d.attunement);
        buf.writeVarInt(d.attunementSpent);
        buf.writeVarInt(d.keeperTier);
        buf.writeVarInt(d.hollowTier);
        buf.writeVarInt(d.wayfarerTier);
        buf.writeVarInt(d.seekerTier);
        buf.writeBoolean(d.scarred);
        buf.writeFloat(d.corruption);
        buf.writeVarInt(d.glyphs.size());
        d.glyphs.forEach(buf::writeIdentifier);
        buf.writeVarInt(d.prepared.size());
        d.prepared.forEach(buf::writeIdentifier);
        buf.writeVarInt(d.preparedProfiles.size());
        d.preparedProfiles.forEach((key, spell) -> {
            buf.writeUtf(key, 128);
            buf.writeVarInt(spell.size());
            spell.forEach(buf::writeIdentifier);
        });
        buf.writeVarInt(d.cooldowns.size());
        d.cooldowns.forEach((id, until) -> {
            buf.writeIdentifier(id);
            buf.writeLong(until);
        });
        buf.writeVarInt(d.kindlings);
        buf.writeVarInt(d.widenings);
        buf.writeVarInt(d.visitedNodes.size());
        for (List<Identifier> slot : d.slots) {
            buf.writeVarInt(slot.size());
            slot.forEach(buf::writeIdentifier);
        }
        buf.writeVarInt(d.spellSlotProfiles.size());
        d.spellSlotProfiles.forEach((key, profile) -> {
            buf.writeUtf(key, 128);
            for (List<Identifier> slot : profile) {
                buf.writeVarInt(slot.size());
                slot.forEach(buf::writeIdentifier);
            }
        });
        int quietMask = 0;
        for (VrilPath path : d.quieted) quietMask |= 1 << path.ordinal();
        buf.writeVarInt(quietMask);
        buf.writeVarInt(d.primary.ordinal());
        buf.writeVarInt(d.insight);
        buf.writeVarInt(d.insightSpent);
        buf.writeVarInt(d.mastery.size());
        d.mastery.forEach((id, rank) -> {
            buf.writeIdentifier(id);
            buf.writeVarInt(rank);
        });
        buf.writeVarInt(d.masteryChoices.size());
        d.masteryChoices.forEach((id, choices) -> {
            buf.writeIdentifier(id);
            buf.writeVarInt(choices.size());
            choices.forEach(choice -> buf.writeByte(choice.ordinal()));
        });
        buf.writeVarInt(d.meditationDays.size());
        d.meditationDays.forEach(buf::writeVarLong);
        buf.writeVarInt(d.spellLevels.size());
        d.spellLevels.forEach((id, level) -> {
            buf.writeIdentifier(id);
            buf.writeVarInt(level);
        });
        buf.writeVarLong(d.burnoutUntil);
        buf.writeFloat(d.discoveryVril);
        for (int v : d.standing) buf.writeVarInt(v - Faction.MIN);
        for (List<Identifier> spell : d.gauntlet) {
            buf.writeVarInt(spell.size());
            spell.forEach(buf::writeIdentifier);
        }
        buf.writeVarInt(d.steedForm);
        buf.writeVarLong(d.hollowCalmUntil);
        d.signature.write(buf);
        buf.writeFloat(d.travelled);
        buf.writeBoolean(d.waymarked);
        // Elder Ilsa's marked Wayshrine: the client draws its glow from any distance.
        buf.writeLong(d.shrineMark);
        buf.writeBoolean(d.shrineMarkFound);
    }

    private static VrilData read(RegistryFriendlyByteBuf buf) {
        VrilData d = new VrilData();
        d.vril = buf.readFloat();
        d.attunement = buf.readVarInt();
        d.attunementSpent = buf.readVarInt();
        d.keeperTier = buf.readVarInt();
        d.hollowTier = buf.readVarInt();
        d.wayfarerTier = buf.readVarInt();
        d.seekerTier = buf.readVarInt();
        d.scarred = buf.readBoolean();
        d.corruption = buf.readFloat();
        int glyphCount = buf.readVarInt();
        for (int i = 0; i < glyphCount; i++) d.glyphs.add(buf.readIdentifier());
        int preparedCount = buf.readVarInt();
        for (int i = 0; i < preparedCount; i++) d.prepared.add(buf.readIdentifier());
        int preparedProfileCount = buf.readVarInt();
        if (preparedProfileCount < 0 || preparedProfileCount > MAX_SPELL_PROFILES) {
            throw new IllegalArgumentException("Invalid number of prepared-spell profiles: " + preparedProfileCount);
        }
        for (int i = 0; i < preparedProfileCount; i++) {
            String key = buf.readUtf(128);
            int size = buf.readVarInt();
            if (size > SpellGrammar.MAX_LENGTH) throw new IllegalArgumentException("Prepared spell too long: " + size);
            List<Identifier> spell = new ArrayList<>(size);
            for (int j = 0; j < size; j++) spell.add(buf.readIdentifier());
            d.preparedProfiles.put(key, List.copyOf(spell));
        }
        int cooldownCount = buf.readVarInt();
        if (cooldownCount > 64) throw new IllegalArgumentException("Too many cooldowns: " + cooldownCount);
        for (int i = 0; i < cooldownCount; i++) d.cooldowns.put(buf.readIdentifier(), buf.readLong());
        d.kindlings = buf.readVarInt();
        d.widenings = Math.max(0, buf.readVarInt());
        d.syncedNodeCount = buf.readVarInt();
        for (int i = 0; i < SPELL_SLOTS; i++) {
            int size = buf.readVarInt();
            if (size > SpellGrammar.MAX_LENGTH) throw new IllegalArgumentException("Saved spell too long: " + size);
            List<Identifier> slot = new ArrayList<>(size);
            for (int j = 0; j < size; j++) slot.add(buf.readIdentifier());
            d.slots.set(i, List.copyOf(slot));
        }
        int profileCount = buf.readVarInt();
        // Four focus kinds can each store six pairs, four single Paths and a pathless profile.
        // The pathless staff uses the legacy slots array, so up to 43 entries can be sent.
        if (profileCount < 0 || profileCount > MAX_SPELL_PROFILES) {
            throw new IllegalArgumentException("Invalid number of spell-slot profiles: " + profileCount);
        }
        for (int i = 0; i < profileCount; i++) {
            String key = buf.readUtf(128);
            List<List<Identifier>> profile = emptySlots();
            for (int j = 0; j < SPELL_SLOTS; j++) {
                int size = buf.readVarInt();
                if (size > SpellGrammar.MAX_LENGTH) throw new IllegalArgumentException("Saved spell too long: " + size);
                List<Identifier> slot = new ArrayList<>(size);
                for (int k = 0; k < size; k++) slot.add(buf.readIdentifier());
                profile.set(j, List.copyOf(slot));
            }
            d.spellSlotProfiles.put(key, profile);
        }
        int quietMask = buf.readVarInt();
        for (VrilPath path : VrilPath.values()) if ((quietMask & (1 << path.ordinal())) != 0) d.quieted.add(path);
        int primary = buf.readVarInt();
        d.primary = primary >= 0 && primary < VrilPath.values().length ? VrilPath.values()[primary] : VrilPath.NONE;
        d.insight = buf.readVarInt();
        d.insightSpent = buf.readVarInt();
        int masteryCount = buf.readVarInt();
        if (masteryCount > 256) throw new IllegalArgumentException("Too many mastery ranks: " + masteryCount);
        for (int i = 0; i < masteryCount; i++) d.setMastery(buf.readIdentifier(), buf.readVarInt());
        int choiceCount = buf.readVarInt();
        if (choiceCount > 256) throw new IllegalArgumentException("Too many mastery choices: " + choiceCount);
        for (int i = 0; i < choiceCount; i++) {
            Identifier glyph = buf.readIdentifier();
            int count = buf.readVarInt();
            if (count > VrilBalance.MAX_MASTERY) throw new IllegalArgumentException("Too many mastery choices: " + count);
            List<Mastery.Choice> choices = new java.util.ArrayList<>(count);
            for (int j = 0; j < count; j++) {
                int choice = buf.readUnsignedByte();
                if (choice >= Mastery.Choice.values().length) {
                    throw new IllegalArgumentException("Unknown mastery choice: " + choice);
                }
                choices.add(Mastery.Choice.values()[choice]);
            }
            int rank = Math.min(d.mastery(glyph), count);
            if (rank > 0) d.masteryChoices.put(glyph, List.copyOf(choices.subList(0, rank)));
        }
        int days = Math.min(buf.readVarInt(), VrilBalance.MEDITATION_DAYS_KEPT);
        for (int i = 0; i < days; i++) d.meditationDays.add(buf.readVarLong());
        int levelCount = buf.readVarInt();
        if (levelCount > 256) throw new IllegalArgumentException("Too many spell levels: " + levelCount);
        for (int i = 0; i < levelCount; i++) d.setSpellLevel(buf.readIdentifier(), buf.readVarInt());
        d.burnoutUntil = Math.max(0L, buf.readVarLong());
        d.discoveryVril = Math.max(0F, buf.readFloat());
        for (int i = 0; i < d.standing.length; i++) {
            d.standing[i] = Math.clamp(buf.readVarInt() + Faction.MIN, Faction.MIN, Faction.MAX);
        }
        for (int i = 0; i < d.gauntlet.size(); i++) {
            int size = buf.readVarInt();
            if (size > SpellGrammar.MAX_LENGTH) throw new IllegalArgumentException("Gauntlet spell too long: " + size);
            List<Identifier> spell = new ArrayList<>(size);
            for (int j = 0; j < size; j++) spell.add(buf.readIdentifier());
            d.gauntlet.set(i, List.copyOf(spell));
        }
        d.steedForm = Math.clamp(buf.readVarInt(), 0, 2);
        d.hollowCalmUntil = buf.readVarLong();
        d.signature.read(buf);
        d.travelled = Math.max(0F, buf.readFloat());
        d.waymarked = buf.readBoolean();
        d.setShrineMark(buf.readLong(), buf.readBoolean());
        return d;
    }
}
