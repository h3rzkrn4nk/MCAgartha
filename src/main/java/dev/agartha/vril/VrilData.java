package dev.agartha.vril;

import com.mojang.serialization.Codec;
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
    private final List<Identifier> prepared = new ArrayList<>();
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
    /** Game days (game time / 24000) on which a meditation completed, the latest few only. */
    private final java.util.TreeSet<Long> meditationDays = new java.util.TreeSet<>();
    /** Spell level (2 to {@link SpellLevels#MAX_LEVEL}) per Form or Effect; absent is level 1. */
    private final java.util.Map<Identifier, Integer> spellLevels = new java.util.LinkedHashMap<>();
    /** The Seeker's explored ground: chunks entered (newest last, capped), biomes and structures
     *  found while the Seeker was the primary Path. Server only, never synced. */
    private final LinkedHashSet<Long> exploredChunks = new LinkedHashSet<>();
    private final Set<String> exploredBiomes = new LinkedHashSet<>();
    private final Set<Long> exploredStructures = new LinkedHashSet<>();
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

    public void forgetAll() {
        glyphs.clear();
        prepared.clear();
    }

    public List<Identifier> prepared() {
        return Collections.unmodifiableList(prepared);
    }

    public void prepare(List<Identifier> spell) {
        prepared.clear();
        prepared.addAll(spell);
    }

    /** Game time the Effect {@code effect} is ready again; 0 if it never cooled down. */
    public long cooldownUntil(Identifier effect) {
        return cooldowns.getOrDefault(effect, 0L);
    }

    public void setCooldownUntil(Identifier effect, long gameTime) {
        cooldowns.put(effect, gameTime);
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
        cooldowns.clear();
        visitedNodes.clear();
        lastMeditationAttunement = Long.MIN_VALUE / 2;
        meditationReadyAt = 0L;
        kindlings = 0;
        kindledShrines.clear();
        widenings = 0;
        discoveryVril = 0F;
        quieted.clear();
        primary = VrilPath.NONE;
        insight = 0;
        insightSpent = 0;
        mastery.clear();
        masteryChoices.clear();
        meditationDays.clear();
        spellLevels.clear();
        exploredChunks.clear();
        exploredBiomes.clear();
        exploredStructures.clear();
        for (int i = 0; i < SPELL_SLOTS; i++) slots.set(i, List.of());
        spellSlotProfiles.clear();
        stopMeditation();
    }

    // ---- Saved spells ----

    /** How many spells the glyph wheel can save (keys 1 to 5). */
    public static final int SPELL_SLOTS = 5;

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

    /** Active Paths define a dual-wield loadout; ordering does not create a second profile. */
    private String spellSlotProfileKey() {
        return String.join("+", activePaths().stream().map(VrilPath::getSerializedName).sorted().toList());
    }

    private List<List<Identifier>> selectedSpellSlots() {
        String key = spellSlotProfileKey();
        return key.isEmpty() ? slots : spellSlotProfiles.getOrDefault(key, slots);
    }

    /** The spell saved in {@code slot} (0-based); empty when none. */
    public List<Identifier> slot(int slot) {
        List<List<Identifier>> selected = selectedSpellSlots();
        return slot >= 0 && slot < SPELL_SLOTS ? selected.get(slot) : List.of();
    }

    public void setSlot(int slot, List<Identifier> glyphs) {
        if (slot < 0 || slot >= SPELL_SLOTS) return;
        String key = spellSlotProfileKey();
        List<List<Identifier>> selected = key.isEmpty() ? slots
                : spellSlotProfiles.computeIfAbsent(key, ignored -> copySlots(slots));
        selected.set(slot, List.copyOf(glyphs));
    }

    // ---- Persistence ----

    @Override
    public void serialize(ValueOutput output) {
        output.putFloat("vril", vril);
        output.putInt("attunement", attunement);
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
        ValueOutput.TypedOutputList<Long> nodeList = output.list("visited_nodes", Codec.LONG);
        visitedNodes.forEach(nodeList::add);
        output.putLong("last_meditation_attunement", lastMeditationAttunement);
        output.putLong("meditation_ready_at", meditationReadyAt);
        output.putInt("kindlings", kindlings);
        ValueOutput.TypedOutputList<String> shrineList = output.list("kindled_shrines", Codec.STRING);
        kindledShrines.forEach(shrineList::add);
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
    }

    private static final Codec<java.util.Map<Identifier, Integer>> SPELL_LEVELS_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.intRange(1, SpellLevels.MAX_LEVEL));

    private static final Codec<java.util.Map<Identifier, Integer>> MASTERY_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.intRange(0, VrilBalance.MAX_MASTERY));
    private static final Codec<java.util.Map<Identifier, List<Mastery.Choice>>> MASTERY_CHOICES_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Mastery.Choice.CODEC.listOf());
    private static final Codec<Map<String, List<List<Identifier>>>> SPELL_SLOT_PROFILES_CODEC =
            Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf().listOf());

    @Override
    public void deserialize(ValueInput input) {
        attunement = Math.max(0, input.getIntOr("attunement", 0));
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
        cooldowns.clear();
        visitedNodes.clear();
        input.listOrEmpty("visited_nodes", Codec.LONG).stream().forEach(visitedNodes::add);
        lastMeditationAttunement = input.getLongOr("last_meditation_attunement", Long.MIN_VALUE / 2);
        meditationReadyAt = input.getLongOr("meditation_ready_at", 0L);
        kindlings = Math.max(0, input.getIntOr("kindlings", 0));
        kindledShrines.clear();
        input.listOrEmpty("kindled_shrines", Codec.STRING).stream().forEach(kindledShrines::add);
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
        if (profileCount > 32) throw new IllegalArgumentException("Too many spell-slot profiles: " + profileCount);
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
        return d;
    }
}
