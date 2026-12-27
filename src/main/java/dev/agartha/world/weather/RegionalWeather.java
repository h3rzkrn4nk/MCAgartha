package dev.agartha.world.weather;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Weather that belongs to some of Agartha's biomes: ash over the volcanic lands, fog banks in the
 * misty ones and auroras over the cold ones. When each comes is worked out from the game time alone,
 * so server and client agree without a packet; only {@code /agartha weather} needs one, to overrule it.
 */
public final class RegionalWeather {
    public enum Kind {
        /** Bare-headed under the open sky, the ash saps your strength. */
        ASH_FALL(18_000, 5_000, 0.5F, Set.of("volcano", "ember_basin", "volcanic_beach", "volcanic_cliffs")),
        /** Fog so thick that creatures notice you at little more than half the distance. */
        FOG_BANK(20_000, 6_000, 0.55F, Set.of("mistwood", "foggy_hills", "sadistic_swamp", "sadistic_swamp_hills")),
        /** Lights over the cold lands, at night only; Vril returns faster under them. */
        AURORA(24_000, 24_000, 0.5F, Set.of("frostspire_ranges", "auroral_den", "frost_heath", "jagged_peaks",
                "inland_jagged_peaks", "snowy_slopes", "snowy_taiga", "snowy_beach", "snowy_cliffs", "icy_seas", "grove"));

        /** One chance of this weather every {@code period} ticks, lasting {@code length}. */
        final int period, length;
        final float chance;
        public final Set<String> biomes;

        Kind(int period, int length, float chance, Set<String> biomes) {
            this.period = period;
            this.length = length;
            this.chance = chance;
            this.biomes = biomes;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Ticks over which a weather gathers and clears. */
    private static final int EDGE = 400;

    /** What the command asked for: on or off until a game time. */
    public record Forced(boolean on, long until) {}

    private static final Map<Kind, Forced> FORCED = new ConcurrentHashMap<>(new EnumMap<>(Kind.class));

    private RegionalWeather() {
    }

    public static void force(Kind kind, boolean on, long until) {
        FORCED.put(kind, new Forced(on, until));
    }

    /** Forgets the command's orders, which belong to the world being left. */
    public static void clearForced() {
        FORCED.clear();
    }

    /** How strong {@code kind} is right now in the biomes it belongs to, 0 to 1. */
    public static float strength(Kind kind, long gameTime, long dayTime) {
        Forced forced = FORCED.get(kind);
        if (forced != null && gameTime < forced.until()) return forced.on() ? 1 : 0;
        float strength = scheduled(kind, gameTime);
        return kind == Kind.AURORA ? strength * night(dayTime) : strength;
    }

    /** As {@link #strength(Kind, long, long)}, and 0 outside the kind's biomes. */
    public static float strengthIn(Kind kind, String biome, long gameTime, long dayTime) {
        return kind.biomes.contains(biome) ? strength(kind, gameTime, dayTime) : 0;
    }

    static float scheduled(Kind kind, long gameTime) {
        // Each kind starts its periods at its own hour.
        long time = gameTime + kind.ordinal() * 7_000L, turn = Math.floorDiv(time, kind.period);
        long hash = mix(turn * 31 + kind.ordinal());
        if ((hash & 0xFFFF) / 65536F >= kind.chance) return 0;
        if (kind.length >= kind.period) return 1;
        long start = Math.floorMod(hash >>> 20, (long) (kind.period - kind.length)), into = Math.floorMod(time, kind.period) - start;
        if (into < 0 || into >= kind.length) return 0;
        return Math.min(1F, Math.min(into, kind.length - into) / (float) EDGE);
    }

    /** 0 by day, 1 in the dark hours. */
    static float night(long dayTime) {
        long time = Math.floorMod(dayTime, 24_000L);
        return Math.clamp(Math.min(time - 15_000, 23_800 - time) / 1_500F, 0F, 1F);
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
