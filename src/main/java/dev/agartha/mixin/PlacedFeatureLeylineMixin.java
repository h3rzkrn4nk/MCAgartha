package dev.agartha.mixin;

import dev.agartha.world.LeylineGrowth;
import dev.agartha.world.VegetationGround;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Leyline vegetation density (see {@link LeylineGrowth}): in Agartha's vegetal step, surface
 * vegetation is thinned away from leylines and multiplied on them. Only biome decoration is
 * affected (not saplings or nested features). Trees also keep their distance from trunks
 * already standing: at biome edges each biome's tree features run in turn and would
 * otherwise grow into each other.
 */
@Mixin(PlacedFeature.class)
public abstract class PlacedFeatureLeylineMixin {
    @Shadow public abstract Holder<ConfiguredFeature<?, ?>> feature();
    @Shadow public abstract List<PlacementModifier> placement();

    @Inject(method = "placeWithContext", at = @At("HEAD"), cancellable = true)
    private void agartha$leylineDensity(PlacementContext context, RandomSource random, BlockPos origin,
            CallbackInfoReturnable<Boolean> cir) {
        if (context.topFeature().isEmpty() || !VegetationGround.agarthaVegetalStep(context.generator())
                || !LeylineGrowth.isVegetation(feature())) return;
        Stream<BlockPos> stream = Stream.of(origin);
        for (PlacementModifier modifier : placement()) {
            stream = stream.flatMap(p -> modifier.getPositions(context, random, p));
        }
        var level = context.getLevel();
        List<BlockPos> positions = new ArrayList<>();
        boolean tree = LeylineGrowth.isTree(feature());
        List<BlockPos> base = stream.toList();
        for (BlockPos p : base) {
            int from = positions.size();
            LeylineGrowth.positions(level, random, p, positions, tree);
            // Extra positions on a line still pass the feature's own filters (block predicates,
            // biome, surface checks), so they never overwrite crystals, stones or other blocks.
            for (int i = positions.size() - 1; i >= from; i--) {
                if (positions.get(i) == p) continue;
                if (!passesFilters(context, random, positions.get(i))) positions.remove(i);
            }
        }
        ConfiguredFeature<?, ?> configured = feature().value();
        boolean placed = false;
        for (BlockPos p : positions) {
            if (tree && trunkNearby(level, p)) continue;
            placed |= configured.place(level, context.generator(), random, p);
        }
        cir.setReturnValue(placed);
    }

    /** Minimum gap, in blocks either way, between a new tree's origin and an existing trunk. */
    private static final int TRUNK_GAP = 3;

    /** Whether a log stands within {@link #TRUNK_GAP} blocks of {@code pos}, from its ground up
     *  to four blocks above: another tree's trunk. */
    private static boolean trunkNearby(net.minecraft.world.level.WorldGenLevel level, BlockPos pos) {
        var at = new BlockPos.MutableBlockPos();
        for (int dx = -TRUNK_GAP; dx <= TRUNK_GAP; dx++) for (int dz = -TRUNK_GAP; dz <= TRUNK_GAP; dz++) {
            for (int dy = 0; dy <= 4; dy++) {
                if (level.getBlockState(at.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz))
                        .is(net.minecraft.tags.BlockTags.LOGS)) return true;
            }
        }
        return false;
    }

    private boolean passesFilters(PlacementContext context, RandomSource random, BlockPos pos) {
        for (PlacementModifier modifier : placement()) {
            if (modifier instanceof PlacementFilter && modifier.getPositions(context, random, pos).findAny().isEmpty()) return false;
        }
        return true;
    }
}
