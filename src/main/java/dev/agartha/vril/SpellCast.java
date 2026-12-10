package dev.agartha.vril;

import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import javax.annotation.Nullable;

/**
 * One cast spell as its Form, Effect and Modifiers deliver it: who cast it, its strength and the
 * Modifiers that change how it lands ({@link #mods}, a bitmask of the {@code MOD_} constants).
 * Bolts, runes and zones carry the Form, Effect, strength and mods, and rebuild it when they act.
 */
public record SpellCast(ServerLevel level, @Nullable ServerPlayer caster, UUID casterId, String form, String effect,
        float magnitude, int mods) {
    public static final int MOD_POWER = 1, MOD_FOCUS = 1 << 1, MOD_DURATION = 1 << 2, MOD_RADIUS = 1 << 3,
            MOD_RANGE = 1 << 4, MOD_LINGER = 1 << 5, MOD_SPLIT = 1 << 6, MOD_INVERT = 1 << 7, MOD_LEYLINE = 1 << 8,
            MOD_ECHO = 1 << 9, MOD_DELAY = 1 << 10, MOD_QUICKEN = 1 << 11;
    private static final String[] NAMES = {"power", "focus", "duration", "radius", "range", "linger", "split",
            "invert", "leyline", "echo", "delay", "quicken"};

    /** The mods bitmask of a spell's Modifier glyphs (by id path); other ids count for nothing. */
    public static int modsOf(List<ResourceLocation> ids) {
        int mods = 0;
        for (ResourceLocation id : ids) mods |= modBit(id.getPath());
        return mods;
    }

    public static int modBit(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return 1 << i;
        return 0;
    }

    public boolean has(int mod) {
        return (mods & mod) != 0;
    }

    public boolean inverted() {
        return has(MOD_INVERT);
    }

    /** Lasting Effects: Duration doubles them. */
    public float durationFactor() {
        return has(MOD_DURATION) ? 2F : 1F;
    }

    /** Area reach: Radius ×1.75, Focus halves it. */
    public double radiusFactor() {
        return (has(MOD_RADIUS) ? 1.75 : 1.0) * (has(MOD_FOCUS) ? 0.5 : 1.0);
    }

    public SpellCast withMagnitude(float m) {
        return new SpellCast(level, caster, casterId, form, effect, m, mods);
    }

    public SpellCast withForm(String f) {
        return new SpellCast(level, caster, casterId, f, effect, magnitude, mods);
    }

    public SpellCast without(int mod) {
        return new SpellCast(level, caster, casterId, form, effect, magnitude, mods & ~mod);
    }

    /** The caster, looked up again (a bolt or rune may act after its caster left). */
    public @Nullable ServerPlayer liveCaster() {
        if (caster != null && !caster.isRemoved()) return caster;
        return level.getServer().getPlayerList().getPlayer(casterId);
    }
}
