package dev.agartha.client.biome;

import dev.agartha.client.VisualStateCache;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Client-side palette and fog settings for Agartha biomes.
 *
 * The values are kept in Java so sky, fog and lightmap renderers use the
 * same visual identity as the data-driven biome files.
 */
public record AgarthaBiomeVisuals(
        String id,
        int sky,
        int fog,
        int water,
        int waterFog,
        int foliage,
        int grass,
        float fogNear,
        float fogFar,
        FogDensity density
) {
    /** A clear biome, with its own distances for the haze at the end of the view. */
    private AgarthaBiomeVisuals(String id, int sky, int fog, int water, int waterFog, int foliage, int grass, float fogNear, float fogFar) {
        this(id, sky, fog, water, waterFog, foliage, grass, fogNear, fogFar, FogDensity.CLEAR);
    }

    /** A biome with one of the three kinds of fog. */
    private AgarthaBiomeVisuals(String id, int sky, int fog, int water, int waterFog, int foliage, int grass, FogDensity density) {
        this(id, sky, fog, water, waterFog, foliage, grass, density.near(), density.far(), density);
    }

    private static final Map<String, AgarthaBiomeVisuals> BIOMES = Map.ofEntries(
            Map.entry("dreaming_ocean", new AgarthaBiomeVisuals("dreaming_ocean", 0x384766, 0x8B91B8, 0x174F59, 0x24364F, 0x9DABC0, 0xB9C9CF, FogDensity.MURK)),
            Map.entry("alpine_meadows", new AgarthaBiomeVisuals("alpine_meadows", 0x90B7CF, 0xCAD8D2, 0x62A8BF, 0x5F9EB8, 0x80A67C, 0x94B784, 0.60f, 0.92f)),
            Map.entry("jagged_peaks", new AgarthaBiomeVisuals("jagged_peaks", 0xA9C5E0, 0xD9E3EB, 0x62A8BF, 0x5F9EB8, 0x93B9B6, 0xBFD5CC, 0.55f, 0.90f)),
            Map.entry("razor_cliffs", new AgarthaBiomeVisuals("razor_cliffs", 0x7C8FA6, 0xB9C4CE, 0x5E8494, 0x3F5C6B, 0x6F8478, 0x86937C, 0.46f, 0.84f)),
            Map.entry("inland_jagged_peaks", new AgarthaBiomeVisuals("inland_jagged_peaks", 0xA9C5E0, 0xD9E3EB, 0x62A8BF, 0x5F9EB8, 0x93B9B6, 0xBFD5CC, 0.55f, 0.90f)),
            Map.entry("crystal_highlands", new AgarthaBiomeVisuals("crystal_highlands", 0x9F9BCA, 0xC8C0DE, 0x91A5D1, 0x626B99, 0x91A2A3, 0xA6B7B0, 0.48f, 0.85f)),
            Map.entry("auroral_den", new AgarthaBiomeVisuals("auroral_den", 0x5A7294, 0xBDD9E7, 0x4593AD, 0x5289A8, 0x8BBFAE, 0xBFD5CC, FogDensity.HAZE)),
            Map.entry("verdant_canopy", new AgarthaBiomeVisuals("verdant_canopy", 0x398B43, 0x75A94B, 0x2FB8AC, 0x28756C, 0x398B43, 0x75A94B, 0.70f, 0.95f)),
            Map.entry("sunlit_shallows", new AgarthaBiomeVisuals("sunlit_shallows", 0x2FB8AC, 0xE8D5A3, 0x2FB8AC, 0x247A84, 0xFF7F6E, 0xE8D5A3, 0.82f, 1.00f)),
            Map.entry("mistwood", new AgarthaBiomeVisuals("mistwood", 0x71877E, 0xA8BEB0, 0x71877E, 0x526C63, 0x71877E, 0xA8BEB0, FogDensity.MURK)),
            Map.entry("frostspire_ranges", new AgarthaBiomeVisuals("frostspire_ranges", 0xBFE3F5, 0xCCE8EC, 0x62A8BF, 0x5F9EB8, 0x8CF0C8, 0xBFE3F5, FogDensity.HAZE)),
            Map.entry("azure_caverns", new AgarthaBiomeVisuals("azure_caverns", 0x14243F, 0x234777, 0x2E9FD1, 0x14243F, 0x3E7FB4, 0x57A2C5, FogDensity.MURK)),
            Map.entry("canyon", new AgarthaBiomeVisuals("canyon", 0x8B4835, 0xC56E43, 0x935745, 0x5D352F, 0xA65F3E, 0xC47749, 0.44f, 0.76f)),
            Map.entry("deep_ocean", new AgarthaBiomeVisuals("deep_ocean", 0x19485A, 0x245C6A, 0x145D71, 0x103B52, 0x397A75, 0x4C8D83, 0.48f, 0.78f)),
            Map.entry("warm_ocean", new AgarthaBiomeVisuals("warm_ocean", 0x319B99, 0x83C8B9, 0x27A49C, 0x226D78, 0x55AE83, 0x80BF84, 0.66f, 0.92f)),
            Map.entry("windward_steppe", new AgarthaBiomeVisuals("windward_steppe", 0x7DA6AB, 0xB7BA9E, 0x5C9D9B, 0x4C7880, 0x9DA965, 0xB4B96C, 0.72f, 0.97f)),
            Map.entry("sunscorch_scrub", new AgarthaBiomeVisuals("sunscorch_scrub", 0xBD8064, 0xD4A47B, 0x9B7866, 0x66504B, 0x8C8854, 0xBA9A60, 0.68f, 0.94f)),
            Map.entry("frost_heath", new AgarthaBiomeVisuals("frost_heath", 0x829EB8, 0xC4D2D7, 0x6796A8, 0x4B7486, 0x889D90, 0xA8B7A5, 0.58f, 0.88f)),
            Map.entry("reefstrand", new AgarthaBiomeVisuals("reefstrand", 0x52B4AA, 0xC8DAC0, 0x46B7AE, 0x398A90, 0x73B98A, 0xB2C88A, 0.78f, 0.98f)),
            Map.entry("cloudbreak_highlands", new AgarthaBiomeVisuals("cloudbreak_highlands", 0x739CA4, 0xB9CED0, 0x65A2A3, 0x557B87, 0x699881, 0x83A88A, FogDensity.HAZE)),
            Map.entry("understory", new AgarthaBiomeVisuals("understory", 0x17131C, 0x3B2A2A, 0x4A3A55, 0x17131C, 0x493E50, 0x8E7BA8, FogDensity.MURK)),
            Map.entry("ember_basin", new AgarthaBiomeVisuals("ember_basin", 0x2A2224, 0xB8431F, 0xC86A45, 0x4A3028, 0x7A4A32, 0x9A5635, 0.80f, 1.00f)),
            Map.entry("lush_forest", new AgarthaBiomeVisuals("lush_forest", 0x4C7254, 0x829A68, 0x3F8778, 0x31564D, 0x5B8C4B, 0x79A85B, 0.70f, 0.94f)),
            Map.entry("dreaming_expanse", new AgarthaBiomeVisuals("dreaming_expanse", 0x625080, 0xB7A0D4, 0xA984C7, 0x735991, 0x9279AA, 0xA691C1, FogDensity.SHROUD)),
            Map.entry("dreaming_deep", new AgarthaBiomeVisuals("dreaming_deep", 0x382D4D, 0x625080, 0xA984C7, 0x735991, 0x9279AA, 0xA691C1, FogDensity.SHROUD)),
            Map.entry("hot_springs", new AgarthaBiomeVisuals("hot_springs", 0x789B88, 0xB2C7B3, 0x68B5A4, 0x5C998E, 0x78945E, 0x99AD71, FogDensity.HAZE)),
            Map.entry("mystic_grove", new AgarthaBiomeVisuals("mystic_grove", 0x9878A8, 0xD2A4C4, 0xB17FC0, 0x825F91, 0xA57AA2, 0x95829B, FogDensity.HAZE)),
            Map.entry("ominous_woods", new AgarthaBiomeVisuals("ominous_woods", 0x252733, 0x51445D, 0x493659, 0x30243D, 0x413746, 0x4C414C, FogDensity.MURK)),
            Map.entry("tropics", new AgarthaBiomeVisuals("tropics", 0x48A890, 0x8BC9AA, 0x35A99C, 0x2D8790, 0x45A750, 0x83C657, 0.76f, 0.97f)),
            Map.entry("tropics_beach", new AgarthaBiomeVisuals("tropics_beach", 0x48A890, 0xA7D2BD, 0x35A99C, 0x2D8790, 0x66AD70, 0xD2C17C, 0.78f, 0.98f)),
            Map.entry("kelp_forest", new AgarthaBiomeVisuals("kelp_forest", 0x2F6B70, 0x4F8A8C, 0x1C6670, 0x174C58, 0x4C8C77, 0x5E9B80, 0.42f, 0.74f)),
            Map.entry("ocean_shelf", new AgarthaBiomeVisuals("ocean_shelf", 0x3E8C9A, 0x86C4C3, 0x267E88, 0x246574, 0x60A28D, 0x73B79A, 0.68f, 0.94f)),
            Map.entry("coral_reef", new AgarthaBiomeVisuals("coral_reef", 0x43ADA7, 0xA6D8C2, 0x36B5A7, 0x288A88, 0xFF917C, 0xD6C986, 0.80f, 0.98f)),
            Map.entry("woodland_edge", new AgarthaBiomeVisuals("woodland_edge", 0x609C66, 0xA6BF88, 0x437F73, 0x38695B, 0x68A35B, 0x8EB562, 0.62f, 0.90f)),
            Map.entry("volcano", new AgarthaBiomeVisuals("volcano", 0x382C31, 0xA34B34, 0xA64F38, 0x522F2B, 0x75473D, 0x9D5037, 0.80f, 1.00f)),
            Map.entry("snowy_beach", new AgarthaBiomeVisuals("snowy_beach", 0x8FA8BD, 0xD5E1E9, 0x6A9EAE, 0x4C7586, 0x91A79C, 0xB7C7C4, 0.62f, 0.88f)),
            Map.entry("stony_shore", new AgarthaBiomeVisuals("stony_shore", 0x738B95, 0xB2C2C5, 0x426D78, 0x41616B, 0x72877C, 0x84978A, 0.56f, 0.88f)),
            Map.entry("foggy_hills", new AgarthaBiomeVisuals("foggy_hills", 0x617E81, 0xB2C7C1, 0x51797B, 0x425F64, 0x708779, 0x88998B, FogDensity.MIST)),
            Map.entry("cliffs", new AgarthaBiomeVisuals("cliffs", 0x8493A0, 0xC1C8C9, 0x677D88, 0x495E68, 0x748276, 0x929080, 0.55f, 0.92f)),
            Map.entry("volcanic_cliffs", new AgarthaBiomeVisuals("volcanic_cliffs", 0x463634, 0xD08C62, 0x86503F, 0x59352F, 0x8C5741, 0xA65D3C, 0.80f, 1.00f)),
            Map.entry("tropics_cliffs", new AgarthaBiomeVisuals("tropics_cliffs", 0x48A890, 0xA7D2BD, 0x35A99C, 0x2D8790, 0x5FAE5A, 0x8FBF5A, 0.70f, 0.96f)),
            Map.entry("volcanic_beach", new AgarthaBiomeVisuals("volcanic_beach", 0x513A38, 0xB56D50, 0x7F493B, 0x51372F, 0x87523F, 0x9B5B40, 0.80f, 1.00f)),
            Map.entry("snowy_cliffs", new AgarthaBiomeVisuals("snowy_cliffs", 0x718FAA, 0xD8E5EC, 0x5C8CA2, 0x476C82, 0xA3B7B4, 0xCFDADF, FogDensity.HAZE)),
            Map.entry("icy_seas", new AgarthaBiomeVisuals("icy_seas", 0x3E657A, 0xB9D2DB, 0x1E607A, 0x16445D, 0x6F9EA5, 0x8FB3B9, FogDensity.HAZE)),
            Map.entry("sadistic_swamp", new AgarthaBiomeVisuals("sadistic_swamp", 0x2C2733, 0x6B596F, 0x453B57, 0x292437, 0x514959, 0x696174, FogDensity.MURK))
    );

    public static AgarthaBiomeVisuals forBiomeId(String biomeId) {
        if (biomeId == null) {
            return defaultVisuals();
        }

        String key = biomeId;
        int separator = key.indexOf(':');
        if (separator >= 0) {
            key = key.substring(separator + 1);
        }
        key = key.toLowerCase(Locale.ROOT);
        AgarthaBiomeVisuals visuals = BIOMES.get(key);
        return visuals == null ? defaultVisuals() : visuals;
    }

    public static AgarthaBiomeVisuals forPosition(ClientLevel level, BlockPos position) {
        return forBiomeId(VisualStateCache.INSTANCE.biomeIdAt(level, position));
    }

    public static AgarthaBiomeVisuals defaultVisuals() {
        return BIOMES.get("verdant_canopy");
    }
}
