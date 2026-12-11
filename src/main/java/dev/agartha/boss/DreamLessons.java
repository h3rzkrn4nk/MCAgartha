package dev.agartha.boss;

import dev.agartha.Agartha;
import dev.agartha.item.VrilFocusItem;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import dev.agartha.vril.VrilRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lesson dreams: the only way to learn the dream glyphs ({@link Glyph.Source#DREAM}). Each Path
 * has a dream that lends the sleeper the lesson's Effects (and the Forms they need) for its
 * length, free of Vril; reaching the end teaches the Effects for good. Failing costs nothing and
 * the dream comes again on a later sleep. The only condition is an active Path at the glyph's tier.
 *
 * <p>The table here is shared with the client, which filters the glyph wheel to the lesson.
 */
public final class DreamLessons {
    /** A lesson: its stage, its Path, the Effects it teaches, and the Forms it lends. */
    public record Lesson(String stage, VrilPath path, List<String> effects, List<String> forms) {
        public boolean lends(String id) {
            return effects.contains(id) || forms.contains(id);
        }
    }

    public static final Lesson HOLLOW = new Lesson("lesson_hollow", VrilPath.HOLLOW,
            List.of("shadowsight"), List.of("self"));
    /** The Hollow dream once Hollow Step is in reach (tier 4): the way out is through a wall. */
    public static final Lesson HOLLOW_STEP = new Lesson("lesson_hollow_step", VrilPath.HOLLOW,
            List.of("shadowsight", "hollow_step"), List.of("self"));
    public static final Lesson KEEPER = new Lesson("lesson_keeper", VrilPath.KEEPER,
            List.of("light"), List.of("self", "projectile"));
    public static final Lesson WAYFARER = new Lesson("lesson_wayfarer", VrilPath.WAYFARER,
            List.of("dash", "glide"), List.of("self"));
    public static final Lesson SEEKER = new Lesson("lesson_seeker", VrilPath.SEEKER,
            List.of("far_eye"), List.of("self"));
    public static final List<Lesson> ALL = List.of(HOLLOW, HOLLOW_STEP, KEEPER, WAYFARER, SEEKER);

    /** A lesson's time limit: ten minutes, then the dream fades (without cost). */
    public static final int TIME_LIMIT = 20 * 600;
    /** Keeper lesson: Light lasts this long, and cools down this long cast on oneself and otherwise. */
    public static final float KEEPER_LIGHT_SECONDS = 10F;
    public static final int KEEPER_SELF_COOLDOWN = 20 * 20, KEEPER_COOLDOWN = 10 * 20;

    private DreamLessons() {
    }

    public static boolean isLesson(String stage) {
        return stage != null && stage.startsWith("lesson_");
    }

    public static Optional<Lesson> of(String stage) {
        return ALL.stream().filter(l -> l.stage().equals(stage)).findFirst();
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    private static Optional<Registry<Glyph>> registry(ServerPlayer p) {
        return p.serverLevel().registryAccess().registry(VrilRegistries.GLYPH);
    }

    /** The Effects of {@code lesson} the player has yet to learn and could use now (Path active, tier reached). */
    static List<String> teachable(ServerPlayer p, Lesson lesson) {
        VrilData data = Spells.data(p);
        List<String> out = new ArrayList<>();
        var registry = registry(p);
        if (registry.isEmpty() || !data.active(lesson.path())) return out;
        for (String effect : lesson.effects()) {
            ResourceLocation id = id(effect);
            Glyph g = registry.get().get(id);
            if (g != null && !data.glyphs().contains(id) && Spells.usable(data, g)) out.add(effect);
        }
        return out;
    }

    /** Whether {@code lesson} still has something to teach the player. */
    static boolean open(ServerPlayer p, Lesson lesson) {
        if (lesson == HOLLOW_STEP) return teachable(p, lesson).contains("hollow_step");
        if (lesson == HOLLOW && !teachable(p, HOLLOW_STEP).isEmpty() && teachable(p, HOLLOW_STEP).contains("hollow_step")) {
            return false; // the step's dream teaches Shadowsight as well
        }
        return !teachable(p, lesson).isEmpty();
    }

    /** A lesson dream the player could have tonight, at random among those open; null when none. */
    static Lesson pick(ServerPlayer p, boolean enforceConditions) {
        if (enforceConditions && !VrilFocusItem.inHotbar(p)) return null;
        List<Lesson> open = enforceConditions ? ALL.stream().filter(l -> open(p, l)).toList() : ALL;
        return open.isEmpty() ? null : open.get(p.getRandom().nextInt(open.size()));
    }

    /** Lends the lesson's glyphs and puts the player's spells aside, all recorded for {@link #end}. */
    static void begin(ServerPlayer p, Lesson lesson) {
        VrilData data = Spells.data(p);
        DreamProgress d = DreamEncounterManager.progress(p);
        if (!d.lessonSaved) {
            d.lessonPrepared = new java.util.HashMap<>();
            d.lessonSlots = new java.util.HashMap<>();
            for (VrilFocusItem.Kind focus : VrilFocusItem.SAVING) {
                d.lessonPrepared.put(focus.name(), new ArrayList<>(data.prepared(focus)));
                List<List<ResourceLocation>> slots = new ArrayList<>();
                for (int i = 0; i < VrilData.SPELL_SLOTS; i++) slots.add(List.copyOf(data.slot(focus, i)));
                d.lessonSlots.put(focus.name(), slots);
            }
            d.lessonSaved = true;
        }
        for (String glyph : lesson.effects()) lend(data, d, glyph);
        for (String glyph : lesson.forms()) lend(data, d, glyph);
        // The right-click prepared spell is also bound to a quick-cast slot (quick-cast 2) so it
        // is easy to re-cast without reaching for
        // the mouse. Whichever focus is held; a focus anywhere in the hotbar is enough.
        List<ResourceLocation> preparedSpell;
        if (lesson == WAYFARER) {
            // Glide is on left click and quick-cast 3; Dash is prepared and on quick-cast 2.
            preparedSpell = List.of(id("self"), id("dash"));
            for (VrilFocusItem.Kind focus : VrilFocusItem.SAVING) {
                data.setSlot(focus, 0, List.of(id("self"), id("glide")));
                data.setSlot(focus, 1, preparedSpell);
                data.setSlot(focus, 2, List.of(id("self"), id("glide")));
            }
        } else if (lesson == HOLLOW_STEP) {
            preparedSpell = List.of(id("self"), id("hollow_step"));
            for (VrilFocusItem.Kind focus : VrilFocusItem.SAVING) {
                data.setSlot(focus, 0, List.of(id("self"), id("shadowsight")));
                data.setSlot(focus, 1, preparedSpell);
                data.setSlot(focus, 2, List.of(id("self"), id("shadowsight")));
            }
        } else {
            preparedSpell = List.of(id(lesson.forms().getFirst()), id(lesson.effects().getLast()));
            for (VrilFocusItem.Kind focus : VrilFocusItem.SAVING) {
                data.setSlot(focus, 1, preparedSpell);
            }
        }
        // Each focus the player holds right-clicks the lesson spell, like its quick-cast slot 2.
        for (VrilFocusItem.Kind focus : VrilFocusItem.SAVING) {
            data.prepare(focus, preparedSpell);
        }
        Spells.sync(p);
    }

    private static void lend(VrilData data, DreamProgress d, String glyph) {
        ResourceLocation id = id(glyph);
        if (data.learn(id)) d.lessonGranted.add(id);
    }

    /** The lesson passed: its Effects are kept. Returns the glyphs learned. */
    static List<ResourceLocation> teach(ServerPlayer p, Lesson lesson) {
        DreamProgress d = DreamEncounterManager.progress(p);
        List<ResourceLocation> learned = new ArrayList<>();
        for (String effect : lesson.effects()) {
            ResourceLocation id = id(effect);
            if (d.lessonGranted.remove(id)) learned.add(id);
        }
        for (ResourceLocation id : learned) {
            p.sendSystemMessage(Component.translatable("message.agartha.glyph.learned",
                    Component.translatable(Spells.glyphKey(id))));
        }
        return learned;
    }

    /** Takes back what the lesson lent and gives back the player's spells. Safe to call twice. */
    static void end(ServerPlayer p) {
        DreamProgress d = DreamEncounterManager.progress(p);
        if (d.lessonGranted.isEmpty() && !d.lessonSaved) return;
        VrilData data = Spells.data(p);
        for (ResourceLocation id : d.lessonGranted) data.forget(id);
        d.lessonGranted.clear();
        if (d.lessonSaved) {
            for (VrilFocusItem.Kind focus : VrilFocusItem.SAVING) {
                List<List<ResourceLocation>> slots = d.lessonSlots.getOrDefault(focus.name(), List.of());
                for (int i = 0; i < Math.min(VrilData.SPELL_SLOTS, slots.size()); i++) data.setSlot(focus, i, slots.get(i));
                List<ResourceLocation> prepared = d.lessonPrepared.getOrDefault(focus.name(), List.of());
                data.prepare(focus, prepared.stream().filter(data.glyphs()::contains).count() == prepared.size()
                        ? prepared : List.of());
            }
            d.lessonSaved = false;
            d.lessonPrepared = new java.util.HashMap<>();
            d.lessonSlots = new java.util.HashMap<>();
        }
        Spells.sync(p);
    }

    /** Whether the lesson running for its player allows casting Form {@code form} with Effect {@code effect}. */
    static boolean allows(String stage, List<ResourceLocation> ids) {
        Optional<Lesson> lesson = of(stage);
        if (lesson.isEmpty() || ids.size() != 2) return false;
        String form = ids.get(0).getPath(), effect = ids.get(1).getPath();
        return lesson.get().forms().contains(form) && lesson.get().effects().contains(effect);
    }

    // ---- Spell overrides while a lesson runs ----

    /** Whether {@code p} is in the running Keeper lesson. */
    public static boolean keeperLesson(ServerPlayer p) {
        return KEEPER.stage().equals(DreamEncounterManager.runningStage(p));
    }

    /** Whether {@code p} is in the running Hollow Step lesson. */
    public static boolean stepLesson(ServerPlayer p) {
        return HOLLOW_STEP.stage().equals(DreamEncounterManager.runningStage(p));
    }

    /** Whether {@code p} is in the running Wayfarer lesson. */
    public static boolean wayfarerLesson(ServerPlayer p) {
        return WAYFARER.stage().equals(DreamEncounterManager.runningStage(p));
    }

    /** The spell's strength, overridden in a lesson (the Keeper's Light lasts ten seconds). */
    public static float magnitude(ServerPlayer p, String effect, float magnitude) {
        return effect.equals("light") && keeperLesson(p) ? KEEPER_LIGHT_SECONDS : magnitude;
    }

    /** The spell's cooldown in ticks, overridden in a lesson (the Keeper's Light cools down slowly). */
    public static float cooldown(ServerPlayer p, String form, String effect, float cooldown) {
        if (!effect.equals("light") || !keeperLesson(p)) return cooldown;
        return form.equals("self") ? KEEPER_SELF_COOLDOWN : KEEPER_COOLDOWN;
    }

    /** In the Seeker lesson, Far Eye looks straight down on the labyrinth from here; null elsewhere. */
    public static net.minecraft.world.phys.Vec3 visionPoint(ServerPlayer p) {
        if (!SEEKER.stage().equals(DreamEncounterManager.runningStage(p))) return null;
        return LessonArenas.seekerView(DreamEncounterManager.progress(p).slot);
    }

    /** Whether the running lesson lets {@code p} cast without a focus in hand: it needs one
     *  somewhere in the hotbar instead. */
    public static boolean castsWithoutFocus(ServerPlayer p) {
        return isLesson(DreamEncounterManager.runningStage(p)) && VrilFocusItem.inHotbar(p);
    }
}
