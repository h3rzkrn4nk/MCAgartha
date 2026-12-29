package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import javax.annotation.Nullable;

/**
 * Hindsight, the Seeker's faction glyph: the caster steps back to where they stood a moment ago,
 * as they were then. A server-side record keeps each knower's last {@link #MAX_SECONDS} seconds
 * (place, facing, health, fire, fall, the effects on them, Vril and cooldowns); nothing is saved.
 *
 * <p>The rewind is one second at level 1 and one more per level, up to nine at level 9. Level 5
 * makes the Effects cast in between ready again; level 10 also gives back the Vril they cost.
 * The record is dropped on a change of dimension, a death and a logout, and the Astral keeps none.
 *
 * <p>At level 10 the caster can also choose the moment: casting while sneaking marks it (free, no
 * cooldown), and a cast within {@link #MARK_SECONDS} seconds goes back to the mark however long ago
 * it was. Without a mark, or once it has faded, Hindsight reaches back as at level 9.
 */
public final class Hindsight {
    public static final String GLYPH = "hindsight";
    /** The longest rewind, in seconds (level 9 and up). */
    public static final int MAX_SECONDS = 9;
    /** Hindsight 10: how long a marked moment can be returned to, in seconds. */
    public static final int MARK_SECONDS = 30;

    /** One tick of the caster's past. */
    record Moment(ResourceKey<Level> dimension, Vec3 pos, float yRot, float xRot, float health, int fire,
            double fall, Set<Holder<MobEffect>> effects, float vril, Map<ResourceLocation, Long> cooldowns) {
    }

    private static final Map<UUID, ArrayDeque<Moment>> PAST = new ConcurrentHashMap<>();
    /** Hindsight 10: a marked moment and the game time it fades. */
    record Mark(Moment moment, long until) {
    }

    private static final Map<UUID, Mark> MARKS = new ConcurrentHashMap<>();

    private Hindsight() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, Hindsight::onTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> forget(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> forget(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> forget(e.getEntity().getUUID()));
    }

    private static void forget(UUID player) {
        PAST.remove(player);
        MARKS.remove(player);
    }

    /** How far back Hindsight reaches at {@code level}, in seconds: the level itself, at most nine. */
    public static int seconds(int level) {
        return Math.clamp(level, 1, MAX_SECONDS);
    }

    private static ResourceLocation id() {
        return SpellLevels.id(GLYPH);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) record(p);
    }

    /** Keeps this tick of {@code p}'s past, if they know Hindsight and are not dreaming. */
    public static void record(ServerPlayer p) {
        VrilData data = Spells.data(p);
        if (!p.isAlive() || p.isSpectator() || !data.glyphs().contains(id())
                || dev.agartha.boss.DreamEncounterManager.inDream(p)) {
            forget(p.getUUID());
            return;
        }
        ArrayDeque<Moment> past = PAST.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        past.addLast(now(p, data));
        while (past.size() > MAX_SECONDS * 20 + 1) past.removeFirst();
        Mark mark = MARKS.get(p.getUUID());
        if (mark != null) {
            long time = p.serverLevel().getGameTime();
            if (time >= mark.until()) {
                MARKS.remove(p.getUUID());
                p.displayClientMessage(Component.translatable("message.agartha.hindsight.mark_faded"), true);
            } else if (time % 10 == 0) {
                // The marked spot shimmers while it can be returned to.
                Vec3 at = mark.moment().pos();
                p.serverLevel().sendParticles(Spells.particleFor(GLYPH), at.x, at.y + 1, at.z, 3, 0.2, 0.5, 0.2, 0.0);
            }
        }
    }

    private static Moment now(ServerPlayer p, VrilData data) {
        Set<Holder<MobEffect>> effects = new java.util.HashSet<>();
        for (MobEffectInstance i : p.getActiveEffects()) effects.add(i.getEffect());
        return new Moment(p.serverLevel().dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth(),
                p.getRemainingFireTicks(), p.fallDistance, effects, data.vril(), data.cooldownsCopy());
    }

    /** Hindsight 10: whether this cast marks the moment (sneaking) rather than going back. */
    public static boolean marks(ServerPlayer p) {
        return p.isShiftKeyDown() && SpellLevels.has(p, GLYPH, SpellLevels.SECOND_SPECIAL)
                && !dev.agartha.boss.DreamEncounterManager.inDream(p);
    }

    /** Hindsight 10: marks this moment to return to within {@link #MARK_SECONDS} seconds. Free, no cooldown. */
    public static void mark(ServerPlayer p) {
        MARKS.put(p.getUUID(), new Mark(now(p, Spells.data(p)), p.serverLevel().getGameTime() + MARK_SECONDS * 20L));
        p.serverLevel().sendParticles(Spells.particleFor(GLYPH), p.getX(), p.getY() + 1, p.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
        p.serverLevel().playSound(null, p.blockPosition(), AgarthaSounds.cue("spell.mark"), SoundSource.PLAYERS, 0.8F, 1F);
        p.displayClientMessage(Component.translatable("message.agartha.hindsight.marked", MARK_SECONDS), true);
    }

    /** The live mark to go back to, or null (none, faded, or in another world). */
    private static @Nullable Moment marked(ServerPlayer p) {
        Mark mark = MARKS.get(p.getUUID());
        if (mark == null || p.serverLevel().getGameTime() >= mark.until()
                || !mark.moment().dimension().equals(p.serverLevel().dimension())
                || !SpellLevels.has(p, GLYPH, SpellLevels.SECOND_SPECIAL)) return null;
        return mark.moment();
    }

    /** Where this cast goes back to: the mark (level 10) if there is one, else {@code seconds} back. */
    private static @Nullable Moment target(ServerPlayer p) {
        Moment mark = marked(p);
        return mark != null ? mark : back(p, seconds(SpellLevels.level(p, GLYPH)));
    }

    /** The moment {@code seconds} back (or the oldest kept), or null if there is none here. */
    private static @Nullable Moment back(ServerPlayer p, int seconds) {
        ArrayDeque<Moment> past = PAST.get(p.getUUID());
        if (past == null || past.size() < 2) return null;
        int ticks = seconds * 20, skip = Math.max(0, past.size() - 1 - ticks), i = 0;
        for (Moment m : past) {
            if (i++ < skip) continue;
            return m.dimension().equals(p.serverLevel().dimension()) ? m : null;
        }
        return null;
    }

    /** Why Hindsight can't be cast now (a message key), or null if it can. */
    public static @Nullable String refusal(ServerPlayer p) {
        if (dev.agartha.boss.DreamEncounterManager.inDream(p)) return "message.agartha.hindsight.dream";
        Moment then = target(p);
        if (then == null) return "message.agartha.hindsight.nothing";
        if (!p.serverLevel().noCollision(p, p.getBoundingBox().move(then.pos().subtract(p.position())))) {
            return "message.agartha.hindsight.blocked";
        }
        return null;
    }

    /** The cast: back to the moment, as the caster was then. */
    public static void cast(ServerPlayer p) {
        if (refusal(p) != null) return;
        int level = SpellLevels.level(p, GLYPH);
        boolean toMark = marked(p) != null;
        Moment then = target(p);
        ArrayDeque<Moment> past = PAST.get(p.getUUID());
        if (then == null) return;
        Moment last = past == null ? null : past.peekLast();
        ServerLevel world = p.serverLevel();
        VrilData data = Spells.data(p);

        world.sendParticles(Spells.particleFor(GLYPH), p.getX(), p.getY() + 1, p.getZ(), 24, 0.4, 0.8, 0.4, 0.02);
        p.stopRiding();
        p.teleportTo(world, then.pos().x, then.pos().y, then.pos().z, Set.of(), then.yRot(), then.xRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.resetFallDistance();
        p.fallDistance = (float) then.fall();
        p.setRemainingFireTicks(then.fire());
        p.setHealth(Math.min(p.getMaxHealth(), then.health()));
        for (MobEffectInstance i : java.util.List.copyOf(p.getActiveEffects())) {
            if (!then.effects().contains(i.getEffect())) p.removeEffect(i.getEffect());
        }
        // Hindsight 5: the Effects cast since are ready again (Hindsight's own cooldown stands).
        if (level >= SpellLevels.FIRST_SPECIAL) {
            Map<ResourceLocation, Long> now = data.cooldownsCopy();
            for (Map.Entry<ResourceLocation, Long> e : now.entrySet()) {
                if (e.getKey().equals(id())) continue;
                data.setCooldownUntil(e.getKey(), then.cooldowns().getOrDefault(e.getKey(), 0L));
            }
        }
        // Hindsight 10: and the Vril spent in between comes back (not Hindsight's own cost).
        if (level >= SpellLevels.SECOND_SPECIAL && last != null) {
            data.setVril(data.vril() + Math.max(0F, then.vril() - last.vril()));
        }
        // What happened in between is no longer the past to go back to.
        if (past != null) past.clear();
        MARKS.remove(p.getUUID());
        Spells.sync(p);
        world.sendParticles(Spells.particleFor(GLYPH), p.getX(), p.getY() + 1, p.getZ(), 24, 0.4, 0.8, 0.4, 0.02);
        world.playSound(null, p.blockPosition(), AgarthaSounds.cue("spell.hindsight"), SoundSource.PLAYERS, 0.7F, 1F);
        p.displayClientMessage(toMark ? Component.translatable("message.agartha.hindsight.back_to_mark")
                : Component.translatable("message.agartha.hindsight.back", seconds(level)), true);
    }
}
