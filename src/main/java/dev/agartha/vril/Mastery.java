package dev.agartha.vril;

import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * Glyph Mastery: ranks I–III of a Form or Effect, bought with Insight at a kindled Wayshrine. Each
 * rank is one choice: {@link Choice#STRENGTH}, {@link Choice#COOLDOWN} or {@link Choice#COST}, and
 * the choices stack. The glyphs' special effects are not Mastery: they come with spell levels 5
 * and 10 ({@link SpellLevels}).
 *
 * <p>{@link Choice#SPECIAL} remains only so saves from 2.0.0–2.0.3 still read: those ranks are
 * refunded at load ({@link VrilData#refundLegacySpecials}).
 */
public final class Mastery {
    /** Glyphs whose ranks were Special perks before choices were stored (2.0.0–2.0.2). */
    static final java.util.Set<String> LEGACY_SPECIAL_GLYPHS = java.util.Set.of("self", "projectile", "touch", "ring",
            "light", "heal", "ward", "shadow", "drain", "dash", "glide", "satchel", "steed", "shadowstep");
    /** Effects whose strength changes nothing (Recall, Rift, Homeward and Hindsight carry the caster, whatever their magnitude). */
    static final java.util.Set<String> NO_STRENGTH = java.util.Set.of("recall", "rift", "homeward", "hindsight");

    public enum Choice implements StringRepresentable {
        STRENGTH("strength"), COOLDOWN("cooldown"), COST("cost"),
        /** Retired: read from old saves, then refunded. Never offered. */
        SPECIAL("special");

        public static final Codec<Choice> CODEC = StringRepresentable.fromEnum(Choice::values);

        private final String name;

        Choice(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** What each rank of a choice multiplies: strength up, cooldown and cost down. */
    public static final float GENERIC_STRENGTH = 1.2F, GENERIC_COOLDOWN = 0.7F, GENERIC_COST = 0.75F;

    private Mastery() {
    }

    public static ResourceLocation id(String glyph) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, glyph);
    }

    /** Choice schedule for ranks saved before choices were stored: Special for the glyphs that had
     *  their own perks (refunded at load), otherwise Strength, Cooldown, then Cost. */
    public static Choice legacyChoice(ResourceLocation glyph, int rank) {
        if (LEGACY_SPECIAL_GLYPHS.contains(glyph.getPath())) return Choice.SPECIAL;
        return switch (rank) {
            case 1 -> Choice.STRENGTH;
            case 2 -> Choice.COOLDOWN;
            default -> Choice.COST;
        };
    }

    /** Whether Strength does anything for this glyph: Forms strengthen the spell they carry; an
     *  Effect needs a magnitude that it uses. */
    public static boolean strengthens(ResourceLocation id, Glyph glyph) {
        if (glyph.kind() == Glyph.Kind.FORM) return true;
        return glyph.magnitude() > 0F && !NO_STRENGTH.contains(id.getPath());
    }

    /** Upgrade choices whose underlying value exists for this glyph. */
    public static java.util.List<Choice> eligibleChoices(VrilData data, ResourceLocation id, Glyph glyph) {
        if (data.mastery(id) >= VrilBalance.MAX_MASTERY || glyph.kind() == Glyph.Kind.MODIFIER) return java.util.List.of();
        java.util.List<Choice> choices = new java.util.ArrayList<>();
        if (strengthens(id, glyph)) choices.add(Choice.STRENGTH);
        if (glyph.kind() == Glyph.Kind.EFFECT) {
            int cooldown = Math.max(VrilBalance.MIN_CAST_COOLDOWN, baseCooldown(id, glyph));
            for (int i = 0; i < data.masteryCount(id, Choice.COOLDOWN); i++) {
                cooldown = Math.max(VrilBalance.MIN_CAST_COOLDOWN, Math.round(cooldown * GENERIC_COOLDOWN));
            }
            if (cooldown > VrilBalance.MIN_CAST_COOLDOWN) choices.add(Choice.COOLDOWN);
        }
        if (glyph.cost() > 0F) choices.add(Choice.COST);
        return java.util.List.copyOf(choices);
    }

    /** The Effect's own cooldown in ticks (Recall's runs from its return, the rest from the cast). */
    public static int baseCooldown(ResourceLocation id, Glyph glyph) {
        return id.getPath().equals("recall") ? VrilBalance.RECALL_COOLDOWN : glyph.cooldown();
    }

    /**
     * What {@code ranks} Strength ranks make of a spell. On {@code damage} each adds a fifth of the base; on anything
     * else (healing, how long a ward or a light lasts) they multiply.
     */
    public static float strength(int ranks, boolean damage) {
        return damage ? 1F + (GENERIC_STRENGTH - 1F) * ranks : (float) Math.pow(GENERIC_STRENGTH, ranks);
    }

    /**
     * What the caster's lasting bonuses make of a spell of {@code form} and {@code effect}: the Strength ranks and the
     * levels of both, and corruption's ({@code corruption}, 1 for none). On {@code damage} they add up, each a share of
     * the Effect's base. Multiplied by one another they made a fully raised attack nearly five times as strong before
     * any Modifier, and more than eight times at full corruption. Everything else still multiplies them.
     */
    public static float growth(VrilData data, ResourceLocation form, ResourceLocation effect, float corruption, boolean damage) {
        int ranks = data.masteryCount(form, Choice.STRENGTH) + data.masteryCount(effect, Choice.STRENGTH);
        float formLevel = SpellLevels.strength(data.spellLevel(form)), effectLevel = SpellLevels.strength(data.spellLevel(effect));
        if (!damage) return strength(ranks, false) * formLevel * effectLevel * corruption;
        return strength(ranks, true) + (formLevel - 1F) + (effectLevel - 1F) + (corruption - 1F);
    }

    public static float cooldown(VrilData data, ResourceLocation form, ResourceLocation effect) {
        return (float) Math.pow(GENERIC_COOLDOWN, data.masteryCount(form, Choice.COOLDOWN)
                + data.masteryCount(effect, Choice.COOLDOWN));
    }

    public static float cost(VrilData data, ResourceLocation form, ResourceLocation effect) {
        return (float) Math.pow(GENERIC_COST, data.masteryCount(form, Choice.COST)
                + data.masteryCount(effect, Choice.COST));
    }
}
