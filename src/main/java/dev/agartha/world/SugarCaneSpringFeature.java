package dev.agartha.world;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A one-block spring set into flat ground with sugar cane on its banks. Agartha's shorelines
 *  rarely leave bare soil beside still water, so vanilla's shoreline cane patch almost never
 *  places; this gives cane its own water. The spring is only cut where all four sides and the
 *  floor are solid, so the water stays a source and never spills. Nothing is written unless at
 *  least one cane can stand.
 */
public final class SugarCaneSpringFeature extends Feature<NoneFeatureConfiguration> {
    public SugarCaneSpringFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        var level = c.level(); var random = c.random(); var o = c.origin();
        BlockPos spring = new BlockPos(o.getX(), level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, o.getX(), o.getZ()) - 1, o.getZ());
        if (!sealed(level, spring) || !open(level, spring.above())) return false;
        var below = spring.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
        var banks = new ArrayList<BlockPos>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = spring.relative(d);
            // A bank must be level with the spring, solid, and open above.
            if (!sealed(level, side)) return false;
            if (!open(level, side.above())) continue;
            banks.add(side);
        }
        BlockState before = level.getBlockState(spring), aboveBefore = level.getBlockState(spring.above());
        level.setBlock(spring, Blocks.WATER.defaultBlockState(), 2);
        if (!aboveBefore.isAir()) level.setBlock(spring.above(), Blocks.AIR.defaultBlockState(), 2);
        BlockState cane = Blocks.SUGAR_CANE.defaultBlockState();
        int placed = 0;
        for (BlockPos bank : banks) {
            BlockPos base = bank.above();
            if (random.nextInt(4) == 0 || !cane.canSurvive(level, base)) continue;
            int height = 1 + random.nextInt(3);
            for (int h = 0; h < height && open(level, base.above(h)); h++)
                level.setBlock(base.above(h), cane, 2);
            placed++;
        }
        if (placed == 0) {
            level.setBlock(spring, before, 2);
            if (!aboveBefore.isAir()) level.setBlock(spring.above(), aboveBefore, 2);
            return false;
        }
        return true;
    }

    /** Solid, fluid-free, not a block entity: safe to hold or contain water. */
    private static boolean sealed(net.minecraft.world.level.WorldGenLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return !s.isAir() && s.getFluidState().isEmpty() && !s.hasBlockEntity() && !s.canBeReplaced()
                && s.isFaceSturdy(level, p, Direction.UP);
    }

    /** Air, or a plant that can be cleared, with no fluid. */
    private static boolean open(net.minecraft.world.level.WorldGenLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getFluidState().isEmpty() && (s.isAir() || s.canBeReplaced());
    }
}
