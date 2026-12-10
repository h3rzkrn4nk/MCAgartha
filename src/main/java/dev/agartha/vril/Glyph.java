package dev.agartha.vril;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * One spell glyph, loaded from the {@code agartha:glyph} datapack registry
 * ({@code data/<namespace>/agartha/glyph/<name>.json}) and synced to clients for the glyph wheel.
 *
 * <p>A spell is one Form, one Effect, then Modifiers (see {@link SpellGrammar}). The glyph's id
 * path names its behaviour: Java implements each form and effect ({@link Spells}); data sets the
 * numbers and who may learn it.
 *
 * @param kind form, effect or modifier
 * @param path the Path whose tier unlocks it; {@link VrilPath#NONE} for forms and modifiers
 * @param tier the Path tier that grants it (0 for glyphs learned another way)
 * @param cost Vril added to the spell's cost
 * @param costMultiplier modifiers: multiplies the whole spell's cost
 * @param magnitude effects: base strength (damage, healing or seconds, per effect)
 * @param magnitudeMultiplier modifiers: multiplies the effect's magnitude
 * @param corruption corruption (0..1 scale) added per cast
 * @param cooldown ticks before the caster may cast again
 * @param forms effects: the forms it binds with; empty binds with every form
 * @param minField Vril field strength (0..1) for full effect at the base cost; below it the glyph
 *                 still works but costs {@link VrilBalance#WEAK_FIELD_COST_MULTIPLIER} times more
 * @param learnedFrom how a caster learns it
 * @param icon GUI sprite id (under {@code textures/gui/sprites})
 */
public record Glyph(
        Kind kind,
        VrilPath path,
        int tier,
        float cost,
        float costMultiplier,
        float magnitude,
        float magnitudeMultiplier,
        float corruption,
        int cooldown,
        List<ResourceLocation> forms,
        float minField,
        Source learnedFrom,
        ResourceLocation icon,
        String shrine
) {
    /** {@link #shrine} default: taught at the shrine of the glyph's own Path, any shrine if Pathless. */
    public static final String DEFAULT_SHRINE = "";
    /** {@link #shrine}: taught at every shrine (the core Forms and Power). */
    public static final String ANY_SHRINE = "any";
    /** {@link #shrine}: taught at no shrine (scrolls, fragments, NPCs and quests only). */
    public static final String NO_SHRINE = "none";

    public Glyph(Kind kind, VrilPath path, int tier, float cost, float costMultiplier, float magnitude,
            float magnitudeMultiplier, float corruption, int cooldown, List<ResourceLocation> forms, float minField,
            Source learnedFrom, ResourceLocation icon) {
        this(kind, path, tier, cost, costMultiplier, magnitude, magnitudeMultiplier, corruption, cooldown, forms,
                minField, learnedFrom, icon, DEFAULT_SHRINE);
    }

    /** Whether a lit shrine of {@code type} teaches this glyph as a lesson (Shrines.md, "What each
     *  shrine teaches"). Only shrine-sourced glyphs are lessons at all. */
    public boolean taughtAt(ShrineType type) {
        if (learnedFrom != Source.SHRINE || NO_SHRINE.equals(shrine)) return false;
        if (ANY_SHRINE.equals(shrine)) return true;
        if (!shrine.isEmpty()) return type.getSerializedName().equals(shrine);
        return path == VrilPath.NONE || ShrineType.of(path) == type;
    }

    public static final Codec<Glyph> CODEC = RecordCodecBuilder.create(i -> i.group(
            Kind.CODEC.fieldOf("kind").forGetter(Glyph::kind),
            VrilPath.CODEC.optionalFieldOf("path", VrilPath.NONE).forGetter(Glyph::path),
            Codec.intRange(0, VrilBalance.MAX_TIER).optionalFieldOf("tier", 0).forGetter(Glyph::tier),
            Codec.floatRange(0, 1000).optionalFieldOf("cost", 0F).forGetter(Glyph::cost),
            Codec.floatRange(0, 10).optionalFieldOf("cost_multiplier", 1F).forGetter(Glyph::costMultiplier),
            Codec.floatRange(0, 1000).optionalFieldOf("magnitude", 0F).forGetter(Glyph::magnitude),
            Codec.floatRange(0, 10).optionalFieldOf("magnitude_multiplier", 1F).forGetter(Glyph::magnitudeMultiplier),
            Codec.floatRange(0, 1).optionalFieldOf("corruption", 0F).forGetter(Glyph::corruption),
            Codec.intRange(0, 72000).optionalFieldOf("cooldown", 0).forGetter(Glyph::cooldown),
            ResourceLocation.CODEC.listOf().optionalFieldOf("forms", List.of()).forGetter(Glyph::forms),
            Codec.floatRange(0, 1).optionalFieldOf("min_field", 0F).forGetter(Glyph::minField),
            Source.CODEC.fieldOf("learned_from").forGetter(Glyph::learnedFrom),
            ResourceLocation.CODEC.fieldOf("icon").forGetter(Glyph::icon),
            Codec.STRING.optionalFieldOf("shrine", DEFAULT_SHRINE).forGetter(Glyph::shrine)
    ).apply(i, Glyph::new));

    /** How a caster learns a glyph. */
    public enum Source implements StringRepresentable {
        /** On awakening any Path. */
        AWAKENING("awakening"),
        /** At a kindled Wayshrine, at random among the unlearned glyphs of the caster's active Paths
         *  that their tiers already allow ({@link Glyph#tier}). Learning one puts the shrine to sleep. */
        SHRINE("shrine"),
        /** On the first visit to a leyline node. */
        LEYLINE_NODE("leyline_node"),
        /** From a Relic Tablet, found in ruins: one unlearned relic glyph at random. */
        RELIC("relic"),
        /** The faction choice after the Guardian of the Threshold: the chosen Path's tier 5 glyph. */
        FACTION("faction"),
        /** A lesson dream of the glyph's Path, never a shrine ({@code DreamLessons}). */
        DREAM("dream"),
        /** A deed done after awakening the glyph's Path ({@link Deeds}). */
        DEED("deed");

        public static final Codec<Source> CODEC = StringRepresentable.fromEnum(Source::values);

        private final String name;

        Source(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public enum Kind implements StringRepresentable {
        FORM("form"),
        EFFECT("effect"),
        MODIFIER("modifier");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
