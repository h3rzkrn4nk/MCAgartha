package dev.agartha.world;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/** Sparse vanilla tree background for custom-tree biomes. Mirrors
 *  {@link LacedTreeFeature}'s delegation: the origin is the air block above the
 *  surface (the WORLD_SURFACE_WG heightmap adds one), so the validity check
 *  matches and the selected vanilla configured tree places at the exact origin.
 */
public final class VanillaTreeBackgroundFeature extends Feature<VanillaTreeBackgroundConfiguration> {
    public VanillaTreeBackgroundFeature() { super(VanillaTreeBackgroundConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<VanillaTreeBackgroundConfiguration> context) {
        return WorldgenProfiler.isEnabled()?WorldgenProfiler.measure("vanilla_tree_background",()->placeBackground(context)):placeBackground(context);
    }
    private boolean placeBackground(FeaturePlaceContext<VanillaTreeBackgroundConfiguration> context) {
        var level = context.level();
        var origin = context.origin();
        var ground = level.getBlockState(origin.below());
        // Natural ground only: never root a tree on another tree's canopy or trunk.
        var at = level.getBlockState(origin);
        if (!level.getFluidState(origin.below()).isEmpty() || !at.getFluidState().isEmpty()
                || !(at.isAir() || at.canBeReplaced())
                || ground.is(net.minecraft.tags.BlockTags.LEAVES) || ground.is(net.minecraft.tags.BlockTags.LOGS)
                || !ground.isFaceSturdy(level, origin.below(), net.minecraft.core.Direction.UP)) {
            return false;
        }
        var config = context.config();
        int total = 0;
        for (var entry : config.trees()) total += entry.weight();
        if (total <= 0) return false;
        int roll = context.random().nextInt(total);
        ResourceKey<ConfiguredFeature<?, ?>> selected = config.trees().get(0).feature();
        for (var entry : config.trees()) {
            roll -= entry.weight();
            if (roll < 0) { selected = entry.feature(); break; }
        }
        // 2 in 5 vanilla trees grow as their Violet or Amber laced form.
        // Laced, and in a larger shape, more often the nearer a leyline; on and near one, always.
        boolean big = LeylineGrowth.big(level, origin, context.random());
        selected = LacedVariants.vanillaTree(selected, level.getBiome(origin).unwrapKey().orElseThrow().identifier().getPath(),
                context.random(), big, LeylineGrowth.lacedChance(level, origin));
        if (big) selected = LeylineGrowth.large(level, selected);
        boolean result = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(selected).value()
            .place(level, context.chunkGenerator(), context.random(), origin);
        dev.agartha.validation.FeatureEvidence.record("vanilla_tree_background/"+level.getBiome(origin).unwrapKey().orElseThrow().identifier().getPath(),result);
        return result;
    }

}
