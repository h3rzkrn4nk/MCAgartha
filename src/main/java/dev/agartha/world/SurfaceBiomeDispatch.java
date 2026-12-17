package dev.agartha.world;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.placement.CaveSurface;
import org.jspecify.annotations.Nullable;

/**
 * Same surface, fewer tests. Agartha's surface rule holds long runs of
 * {@code condition(biome is X) → rule}: vanilla tests every one of them in turn for each block,
 * forty or more set lookups before the right biome is reached. Here each such run is planned
 * once (for every biome, which of its rules can apply, in order) and a block looks up its biome
 * once. The rules that are tried keep their order, and a rule whose biome test would fail is
 * exactly a rule vanilla would skip, so every block is the same.
 */
public final class SurfaceBiomeDispatch {
    /** Shorter runs gain nothing over the plain tests. */
    private static final int MIN_RUN = 4;
    private static final Map<List<SurfaceRules.RuleSource>, Plan> PLANS =
            java.util.Collections.synchronizedMap(new IdentityHashMap<>());

    /** {@code -Dagartha.surface_dispatch.off=true} restores vanilla's tests, for before/after comparisons. */
    private static final boolean DISABLED = Boolean.getBoolean("agartha.surface_dispatch.off");

    private SurfaceBiomeDispatch() {}

    /** The applied rule for {@code sequence}, or null to let vanilla apply it (nothing to gain). */
    public static SurfaceRules.@Nullable SurfaceRule apply(List<SurfaceRules.RuleSource> sequence,
            SurfaceRules.Context context) {
        if (DISABLED) return null;
        Plan plan = PLANS.computeIfAbsent(sequence, source -> {
            Plan made = Plan.of(source);
            if (!made.segments.isEmpty()) com.mojang.logging.LogUtils.getLogger().debug(
                    "Surface dispatch reduced {} rules to {} groups", source.size(), made.segments.size());
            return made;
        });
        if (plan.segments.isEmpty()) return null;
        SurfaceRules.SurfaceRule[] rules = new SurfaceRules.SurfaceRule[plan.segments.size()];
        for (int i = 0; i < rules.length; i++) rules[i] = plan.segments.get(i).apply(context);
        return rules.length == 1 ? rules[0] : new Sequence(rules);
    }

    private sealed interface Segment permits Plain, Run, FloorLayers {
        SurfaceRules.SurfaceRule apply(SurfaceRules.Context context);
    }

    private record Plain(SurfaceRules.RuleSource source) implements Segment {
        @Override public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) { return source.apply(context); }
    }

    /**
     * Agartha's outer sequence is a bottom gradient followed by fixed-depth floor rules.
     * Most stone is too deep for every floor and too high for the gradient. Keep the
     * original gradient (including its randomness) and run eligible layers in order.
     */
    private record FloorLayers(SurfaceRules.TestRuleSource bottom, int deepest, int[] depths,
            SurfaceRules.RuleSource[] layers) implements Segment {
        static @Nullable FloorLayers match(List<SurfaceRules.RuleSource> sequence) {
            if (sequence.size() < 2 || !(sequence.getFirst() instanceof SurfaceRules.TestRuleSource bottom)
                    || !(bottom.ifTrue() instanceof SurfaceRules.VerticalGradientConditionSource)) return null;
            int[] depths = new int[sequence.size() - 1];
            var layers = new SurfaceRules.RuleSource[depths.length];
            int deepest = Integer.MIN_VALUE;
            for (int i = 0; i < depths.length; i++) {
                if (!(sequence.get(i + 1) instanceof SurfaceRules.TestRuleSource test)
                        || !(test.ifTrue() instanceof SurfaceRules.StoneDepthCheck depth)
                        || depth.surfaceType() != CaveSurface.FLOOR || depth.addSurfaceDepth()
                        || depth.secondaryDepthRange() != 0) return null;
                depths[i] = 1 + depth.offset();
                deepest = Math.max(deepest, depths[i]);
                layers[i] = test.thenRun();
            }
            return new FloorLayers(bottom, deepest, depths, layers);
        }

        @Override public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
            var gradient = (SurfaceRules.VerticalGradientConditionSource) bottom.ifTrue();
            int lastY = Math.max(gradient.trueAtAndBelow().resolveY(context.context),
                    gradient.falseAtAndAbove().resolveY(context.context) - 1);
            var base = bottom.apply(context);
            var rules = new SurfaceRules.SurfaceRule[layers.length];
            for (int i = 0; i < layers.length; i++) rules[i] = layers[i].apply(context);
            return (x, y, z) -> {
                if (y <= lastY) {
                    BlockState state = base.tryApply(x, y, z);
                    if (state != null) return state;
                }
                int depth = context.stoneDepthAbove;
                if (depth > deepest) return null;
                for (int i = 0; i < rules.length; i++) {
                    if (depth > depths[i]) continue;
                    BlockState state = rules[i].tryApply(x, y, z);
                    if (state != null) return state;
                }
                return null;
            };
        }
    }

    /** A run of biome-tested rules: per biome, the indices of the rules that test true for it. */
    private record Run(List<Set<ResourceKey<Biome>>> biomes, List<SurfaceRules.RuleSource> followups,
            Map<ResourceKey<Biome>, int[]> byBiome) implements Segment {
        int[] indices(ResourceKey<Biome> biome) {
            return byBiome.computeIfAbsent(biome, key -> {
                List<Integer> hits = new ArrayList<>();
                for (int i = 0; i < biomes.size(); i++) if (biomes.get(i).contains(key)) hits.add(i);
                return hits.stream().mapToInt(Integer::intValue).toArray();
            });
        }

        @Override public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
            SurfaceRules.SurfaceRule[] applied = new SurfaceRules.SurfaceRule[followups.size()];
            for (int i = 0; i < applied.length; i++) applied[i] = followups.get(i).apply(context);
            return new Dispatch(this, context, applied);
        }
    }

    private record Plan(List<Segment> segments) {
        static Plan of(List<SurfaceRules.RuleSource> sequence) {
            FloorLayers floors = FloorLayers.match(sequence);
            if (floors != null) return new Plan(List.of(floors));
            List<Segment> segments = new ArrayList<>();
            boolean grouped = false;
            int i = 0;
            while (i < sequence.size()) {
                int j = i;
                while (j < sequence.size() && sequence.get(j) instanceof SurfaceRules.TestRuleSource test
                        && test.ifTrue() instanceof SurfaceRules.BiomeConditionSource) j++;
                if (j - i >= MIN_RUN) {
                    List<Set<ResourceKey<Biome>>> biomes = new ArrayList<>();
                    List<SurfaceRules.RuleSource> followups = new ArrayList<>();
                    for (SurfaceRules.RuleSource source : sequence.subList(i, j)) {
                        SurfaceRules.TestRuleSource test = (SurfaceRules.TestRuleSource) source;
                        biomes.add(Set.copyOf(((SurfaceRules.BiomeConditionSource) test.ifTrue()).biomes));
                        followups.add(test.thenRun());
                    }
                    segments.add(new Run(biomes, followups, new ConcurrentHashMap<>()));
                    grouped = true;
                    i = j;
                } else {
                    segments.add(new Plain(sequence.get(i)));
                    i++;
                }
            }
            return new Plan(grouped ? List.copyOf(segments) : List.of());
        }
    }

    /** One chunk's run: the biome is read once per block, then only its own rules are tried. */
    private static final class Dispatch implements SurfaceRules.SurfaceRule {
        private final Run run;
        private final SurfaceRules.Context context;
        private final SurfaceRules.SurfaceRule[] rules;
        private @Nullable Holder<Biome> lastBiome;
        private int[] lastIndices = new int[0];

        Dispatch(Run run, SurfaceRules.Context context, SurfaceRules.SurfaceRule[] rules) {
            this.run = run;
            this.context = context;
            this.rules = rules;
        }

        @Override public @Nullable BlockState tryApply(int x, int y, int z) {
            Holder<Biome> biome = context.biome.get();
            int[] indices;
            if (biome == lastBiome) {
                indices = lastIndices;
            } else {
                ResourceKey<Biome> key = biome.unwrapKey().orElse(null);
                indices = key == null ? new int[0] : run.indices(key);
                lastBiome = biome;
                lastIndices = indices;
            }
            for (int i : indices) {
                BlockState state = rules[i].tryApply(x, y, z);
                if (state != null) return state;
            }
            return null;
        }
    }

    private record Sequence(SurfaceRules.SurfaceRule[] rules) implements SurfaceRules.SurfaceRule {
        @Override public @Nullable BlockState tryApply(int x, int y, int z) {
            for (SurfaceRules.SurfaceRule rule : rules) {
                BlockState state = rule.tryApply(x, y, z);
                if (state != null) return state;
            }
            return null;
        }
    }
}
