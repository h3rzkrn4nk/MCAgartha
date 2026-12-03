package dev.agartha.world;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Weighted list of vanilla configured tree features. The background feature
 *  picks one entry and delegates to it at the exact origin, so the chosen tree
 *  uses its own trunk/foliage providers and placement rules.
 */
public record VanillaTreeBackgroundConfiguration(List<WeightedTree> trees) implements FeatureConfiguration {
    public record WeightedTree(ResourceKey<ConfiguredFeature<?, ?>> feature, int weight) {
        public static final Codec<WeightedTree> CODEC = RecordCodecBuilder.create(
            i -> i.group(
                ResourceKey.codec(Registries.CONFIGURED_FEATURE).fieldOf("feature").forGetter(WeightedTree::feature),
                Codec.intRange(1, 1000000).fieldOf("weight").forGetter(WeightedTree::weight)
            ).apply(i, WeightedTree::new));
    }

    public static final Codec<VanillaTreeBackgroundConfiguration> CODEC = RecordCodecBuilder.create(
        i -> i.group(
            net.minecraft.util.ExtraCodecs.nonEmptyList(WeightedTree.CODEC.listOf()).fieldOf("trees").forGetter(VanillaTreeBackgroundConfiguration::trees)
        ).apply(i, VanillaTreeBackgroundConfiguration::new));
}
