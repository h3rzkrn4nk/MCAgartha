package dev.agartha.world;

import dev.agartha.Agartha;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AgarthaWorldgenFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(BuiltInRegistries.FEATURE, Agartha.MOD_ID);

    static {
        FEATURES.register("dreaming_ocean_landmarks", () -> profiled("dreaming_ocean_landmarks", new DreamingOceanFeature()));
        FEATURES.register("dreaming_ocean_karst", () -> profiled("dreaming_ocean_karst", new DreamingOceanKarstFeature()));
        FEATURES.register("polar_maw", () -> profiled("polar_maw", new PolarMawFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("crustglass_floor", () -> profiled("crustglass_floor", new CrustglassFloorFeature()));
        FEATURES.register("cave_glow_fungi", () -> profiled("cave_glow_fungi", new CaveGlowFungiFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("dreaming_deep_cave", () -> profiled("dreaming_deep_cave", new DreamingDeepFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("dreaming_expanse_islands", () -> profiled("dreaming_expanse_islands", new DreamingExpanseFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("giant_fern", () -> profiled("giant_fern", new GiantFernFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("ember_surface_vents", () -> profiled("ember_surface_vents", new EmberSurfaceVentFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("shallow_ocean_fill", () -> profiled("shallow_ocean_fill", new ShallowOceanFillFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("tropical_palm", () -> profiled("tropical_palm", new TropicalPalmFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("shore_palm", () -> profiled("shore_palm", new TropicalPalmFeature(NoneFeatureConfiguration.CODEC, false)));
        FEATURES.register("inland_palm", () -> profiled("inland_palm", new TropicalPalmFeature(NoneFeatureConfiguration.CODEC, true)));
        for (String palm : new String[]{"palm", "amber_laced_palm", "vael_laced_palm"})
            FEATURES.register(palm+"_growth", () -> profiled(palm+"_growth", TropicalPalmFeature.fromSapling(palm)));
        for (var shape : dev.agartha.world.fruit.FruitTreeFeature.Shape.values()) {
            String fruit = shape.name().toLowerCase(java.util.Locale.ROOT);
            FEATURES.register(fruit, () -> profiled(fruit, new dev.agartha.world.fruit.FruitTreeFeature(shape)));
        }
        FEATURES.register("volcano_caldera", () -> profiled("volcano_caldera", new VolcanoCalderaFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("hot_spring_pools", () -> profiled("hot_spring_pools", new HotSpringPoolFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("geyser", () -> profiled("geyser", new GeyserFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("crystal_outcrop", () -> profiled("crystal_outcrop", new CrystalOutcropFeature(NoneFeatureConfiguration.CODEC)));
        FEATURES.register("lowland_water", () -> profiled("lowland_water", new LowlandWaterFeature()));
        FEATURES.register("pearlcap", () -> profiled("pearlcap", new PearlcapFeature()));
        FEATURES.register("laced_roots", () -> profiled("laced_roots", new LacedRootsFeature()));
        FEATURES.register("vanilla_tree_background", VanillaTreeBackgroundFeature::new);
        FEATURES.register("crystal_deposit", () -> profiled("crystal_deposit",new CrystalDepositFeature()));
        FEATURES.register("surface_obsidian", () -> profiled("surface_obsidian",new VolcanicObsidianOutcropFeature(false)));
        FEATURES.register("surface_crying_obsidian", () -> profiled("surface_crying_obsidian",new VolcanicObsidianOutcropFeature(true)));
        FEATURES.register("leylines",() -> profiled("leylines", new LeylineFeature()));
        FEATURES.register("leyline_overgrowth", () -> profiled("leyline_overgrowth", new LeylineOvergrowthFeature()));
        FEATURES.register("habitat_tree", HabitatTreeFeature::new);
        FEATURES.register("giant_mushroom", GiantMushroomFeature::new);
        for (String family : new String[]{"spiritwood","great_tree","pale","dreambloom","duskwood","mire"})
            FEATURES.register(family+"_growth", () -> profiled(family+"_growth",new LacedTreeFeature(family)));
    }

    private static Feature<?> profiled(String name, Feature<NoneFeatureConfiguration> feature) {
        return new ProfiledWorldgenFeature(name, feature);
    }

    private AgarthaWorldgenFeatures() {
    }
}
