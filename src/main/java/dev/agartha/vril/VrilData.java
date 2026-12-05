package dev.agartha.vril;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import dev.agartha.compat.ValueIOSerializable;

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
    private float corruption;
    private final Set<ResourceLocation> glyphs = new LinkedHashSet<>();
    private final List<ResourceLocation> prepared = new ArrayList<>();
    /** Saved spells, {@link #SPELL_SLOTS} of them; an empty list is an empty slot. */
    private final List<List<ResourceLocation>> slots = emptySlots();
    /** Game time each Effect glyph is ready again. Only Effects have cooldowns, so spells with
     *  different Effects can be cast back to back. Not saved (cooldowns are seconds long). */
    private final java.util.Map<ResourceLocation, Long> cooldowns = new java.util.HashMap<>();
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
        return VrilBalance.maxVril(attunement, widenings);
    }

    public int widenings() {
        return widenings;
    }

    public void setWidenings(int value) {
        widenings = Math.max(0, value);
        vril = Math.min(vril, maxVril());
    }

    public void setVril(float value) {
        vril = Math.clamp(value, 0F, maxVril());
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

    public boolean awakened(VrilPath path) {
        return switch (path) {
            case KEEPER -> keeperTier > 0;
            case HOLLOW -> hollowTier > 0;
            case WAYFARER -> wayfarerTier > 0;
            case NONE -> keeperTier > 0 || hollowTier > 0 || wayfarerTier > 0;
        };
    }

    /** Awakens a Path at tier 1 (no change if already awakened). */
    public void awaken(VrilPath path) {
        if (tier(path) == 0) setTier(path, 1);
    }

    public int tier(VrilPath path) {
        return switch (path) {
            case KEEPER -> keeperTier;
            case HOLLOW -> hollowTier;
            case WAYFARER -> wayfarerTier;
            case NONE -> awakened(VrilPath.NONE) ? VrilBalance.MAX_TIER : 0;
        };
    }

    public void setTier(VrilPath path, int tier) {
        int t = Math.clamp(tier, 0, VrilBalance.MAX_TIER);
        switch (path) {
            case KEEPER -> keeperTier = t;
            case HOLLOW -> hollowTier = t;
            case WAYFARER -> wayfarerTier = t;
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

    // ---- Glyphs and the prepared spell ----

    public Set<ResourceLocation> glyphs() {
        return Collections.unmodifiableSet(glyphs);
    }

    public boolean learn(ResourceLocation glyph) {
        return glyphs.add(glyph);
    }

    public void forgetAll() {
        glyphs.clear();
        prepared.clear();
    }

    public List<ResourceLocation> prepared() {
        return Collections.unmodifiableList(prepared);
    }

    public void prepare(List<ResourceLocation> spell) {
        prepared.clear();
        prepared.addAll(spell);
    }

    /** Game time the Effect {@code effect} is ready again; 0 if it never cooled down. */
    public long cooldownUntil(ResourceLocation effect) {
        return cooldowns.getOrDefault(effect, 0L);
    }

    public void setCooldownUntil(ResourceLocation effect, long gameTime) {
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
    public boolean recordKindledShrine(net.minecraft.resources.ResourceLocation dimension, long pos) {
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
        attunement = 0;
        attunementSpent = 0;
        keeperTier = 0;
        hollowTier = 0;
        wayfarerTier = 0;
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
        for (int i = 0; i < SPELL_SLOTS; i++) slots.set(i, List.of());
        stopMeditation();
    }

    // ---- Saved spells ----

    /** How many spells the glyph wheel can save (keys 1 to 5). */
    public static final int SPELL_SLOTS = 5;

    private static List<List<ResourceLocation>> emptySlots() {
        List<List<ResourceLocation>> list = new ArrayList<>(SPELL_SLOTS);
        for (int i = 0; i < SPELL_SLOTS; i++) list.add(List.of());
        return list;
    }

    /** The spell saved in {@code slot} (0-based); empty when none. */
    public List<ResourceLocation> slot(int slot) {
        return slot >= 0 && slot < SPELL_SLOTS ? slots.get(slot) : List.of();
    }

    public void setSlot(int slot, List<ResourceLocation> glyphs) {
        if (slot >= 0 && slot < SPELL_SLOTS) slots.set(slot, List.copyOf(glyphs));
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
        output.putFloat("corruption", corruption);
        ValueOutput.TypedOutputList<ResourceLocation> glyphList = output.list("glyphs", ResourceLocation.CODEC);
        glyphs.forEach(glyphList::add);
        ValueOutput.TypedOutputList<ResourceLocation> preparedList = output.list("prepared", ResourceLocation.CODEC);
        prepared.forEach(preparedList::add);
        ValueOutput.TypedOutputList<Long> nodeList = output.list("visited_nodes", Codec.LONG);
        visitedNodes.forEach(nodeList::add);
        output.putLong("last_meditation_attunement", lastMeditationAttunement);
        output.putLong("meditation_ready_at", meditationReadyAt);
        output.putInt("kindlings", kindlings);
        ValueOutput.TypedOutputList<String> shrineList = output.list("kindled_shrines", Codec.STRING);
        kindledShrines.forEach(shrineList::add);
        output.putInt("widenings", widenings);
        ValueOutput.TypedOutputList<List<ResourceLocation>> slotList = output.list("spell_slots", ResourceLocation.CODEC.listOf());
        slots.forEach(slotList::add);
    }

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
        vril = Math.clamp(input.getFloatOr("vril", VrilBalance.BASE_MAX_VRIL), 0F, maxVril());
        glyphs.clear();
        input.listOrEmpty("glyphs", ResourceLocation.CODEC).stream().forEach(glyphs::add);
        prepared.clear();
        input.listOrEmpty("prepared", ResourceLocation.CODEC).stream().forEach(prepared::add);
        cooldowns.clear();
        visitedNodes.clear();
        input.listOrEmpty("visited_nodes", Codec.LONG).stream().forEach(visitedNodes::add);
        lastMeditationAttunement = input.getLongOr("last_meditation_attunement", Long.MIN_VALUE / 2);
        meditationReadyAt = input.getLongOr("meditation_ready_at", 0L);
        kindlings = Math.max(0, input.getIntOr("kindlings", 0));
        kindledShrines.clear();
        input.listOrEmpty("kindled_shrines", Codec.STRING).stream().forEach(kindledShrines::add);
        List<List<ResourceLocation>> saved = input.listOrEmpty("spell_slots", ResourceLocation.CODEC.listOf()).stream().toList();
        for (int i = 0; i < SPELL_SLOTS; i++) slots.set(i, i < saved.size() ? List.copyOf(saved.get(i)) : List.of());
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
        buf.writeFloat(d.corruption);
        buf.writeVarInt(d.glyphs.size());
        d.glyphs.forEach(buf::writeResourceLocation);
        buf.writeVarInt(d.prepared.size());
        d.prepared.forEach(buf::writeResourceLocation);
        buf.writeVarInt(d.cooldowns.size());
        d.cooldowns.forEach((id, until) -> {
            buf.writeResourceLocation(id);
            buf.writeLong(until);
        });
        buf.writeVarInt(d.kindlings);
        buf.writeVarInt(d.widenings);
        buf.writeVarInt(d.visitedNodes.size());
        for (List<ResourceLocation> slot : d.slots) {
            buf.writeVarInt(slot.size());
            slot.forEach(buf::writeResourceLocation);
        }
    }

    private static VrilData read(RegistryFriendlyByteBuf buf) {
        VrilData d = new VrilData();
        d.vril = buf.readFloat();
        d.attunement = buf.readVarInt();
        d.attunementSpent = buf.readVarInt();
        d.keeperTier = buf.readVarInt();
        d.hollowTier = buf.readVarInt();
        d.wayfarerTier = buf.readVarInt();
        d.corruption = buf.readFloat();
        int glyphCount = buf.readVarInt();
        for (int i = 0; i < glyphCount; i++) d.glyphs.add(buf.readResourceLocation());
        int preparedCount = buf.readVarInt();
        for (int i = 0; i < preparedCount; i++) d.prepared.add(buf.readResourceLocation());
        int cooldownCount = buf.readVarInt();
        if (cooldownCount > 64) throw new IllegalArgumentException("Too many cooldowns: " + cooldownCount);
        for (int i = 0; i < cooldownCount; i++) d.cooldowns.put(buf.readResourceLocation(), buf.readLong());
        d.kindlings = buf.readVarInt();
        d.widenings = Math.max(0, buf.readVarInt());
        d.syncedNodeCount = buf.readVarInt();
        for (int i = 0; i < SPELL_SLOTS; i++) {
            int size = buf.readVarInt();
            if (size > SpellGrammar.MAX_LENGTH) throw new IllegalArgumentException("Saved spell too long: " + size);
            List<ResourceLocation> slot = new ArrayList<>(size);
            for (int j = 0; j < size; j++) slot.add(buf.readResourceLocation());
            d.slots.set(i, List.copyOf(slot));
        }
        return d;
    }
}
