package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaFlora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Last decoration pass on leylines (see {@link LeylineGrowth}): after vegetation has grown,
 * plants on and near a line grow into their larger forms (grass and ferns into tall grass
 * and large ferns, small flowers into tall flowers), Vril crystal breaks through natural ground
 * (never on vegetation, trees or mushrooms), and every Dead Vael Root in the column,
 * down into the Understory, becomes its laced form. Writes only inside its own chunk.
 */
public final class LeylineOvergrowthFeature extends Feature<NoneFeatureConfiguration> {
    private static final Block[] TALL_FLOWERS = {Blocks.ROSE_BUSH, Blocks.LILAC, Blocks.PEONY, Blocks.SUNFLOWER};

    public LeylineOvergrowthFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        if (!LeylineGrowth.mayHaveStrength(level, context.origin())) return false;
        Leylines lines = Leylines.forSeed(level.getSeed());
        RandomSource random = context.random();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        BlockState lacedRoots = AgarthaFlora.block("vael_laced_dead_vael_roots").defaultBlockState();
        boolean changed = LeylineFeature.restoreShrine(level, lines, x0, z0);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz;
                double s = lines.strength(x + 0.5, z + 0.5);
                if (s < LeylineGrowth.NEAR) continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                for (int y = level.getMinBuildHeight() + 1; y < top; y++) {
                    if (level.getBlockState(p.set(x, y, z)).is(AgarthaBlocks.DEAD_VAEL_ROOTS.get())
                            && lacedRoots.canSurvive(level, p)) {
                        level.setBlock(p, lacedRoots, 2);
                        changed = true;
                    }
                }
                if (s >= 0.3 && random.nextDouble() < 0.0006 * s && !LeylineGrowth.inRingClearing(level, x, z) && crystal(level, random, x, z)) changed = true;
                else changed |= grow(level, random, new BlockPos(x, top - 1, z));
            }
        }
        return changed;
    }

    /** A 1–2 block Vril crystal on natural ground (soil, stone, sand, gravel) under open air or
     *  a small plant it replaces. Ground below trees' canopies counts; logs, leaves, mushroom
     *  blocks, custom tree blocks and plants never carry a crystal. */
    private static boolean crystal(WorldGenLevel level, RandomSource random, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        // The heightmap can stand on small plants here: step down through them to the ground.
        for (int i = 0; i < 3; i++) {
            BlockState under = level.getBlockState(new BlockPos(x, y - 1, z));
            if (!under.canBeReplaced() || !under.getFluidState().isEmpty() || under.getBlock() instanceof DoublePlantBlock) break;
            y--;
        }
        BlockPos at = new BlockPos(x, y, z), below = at.below();
        BlockState ground = level.getBlockState(below);
        boolean natural = ground.is(BlockTags.DIRT) || ground.is(BlockTags.MOSS_REPLACEABLE)
            || ground.is(BlockTags.BASE_STONE_OVERWORLD)
                || ground.is(BlockTags.SAND) || ground.is(Blocks.GRAVEL) || ground.is(Blocks.CALCITE);
        if (!natural || ground.is(VegetationGround.CUSTOM_TREE_BLOCKS) || !ground.getFluidState().isEmpty()
                || !ground.isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) return false;
        int h = 1 + random.nextInt(2);
        for (int i = 0; i < h; i++) {
            BlockState there = level.getBlockState(at.above(i));
            // Single plants make way; double plants, leaves and anything solid stop the crystal.
            boolean clear = there.isAir() || (there.canBeReplaced() && there.getFluidState().isEmpty()
                    && !(there.getBlock() instanceof DoublePlantBlock) && !there.is(BlockTags.LEAVES));
            if (!clear) { if (i == 0) return false; break; }
            level.setBlock(at.above(i), AgarthaBlocks.VRIL_CRYSTAL.get().defaultBlockState(), 2);
        }
        return true;
    }

    /** Grows the plant at {@code pos} into its larger form, where there is room above. */
    private static boolean grow(WorldGenLevel level, RandomSource random, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block tall;
        if (state.is(Blocks.SHORT_GRASS)) tall = Blocks.TALL_GRASS;
        else if (state.is(Blocks.FERN)) tall = Blocks.LARGE_FERN;
        // Vanilla small flowers only: Agartha's own flora keeps its look.
        else if (state.is(BlockTags.SMALL_FLOWERS) && !state.is(Blocks.WITHER_ROSE)
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("minecraft"))
            tall = TALL_FLOWERS[random.nextInt(TALL_FLOWERS.length)];
        else return false;
        if (!level.isEmptyBlock(pos.above())) return false;
        BlockState lower = tall.defaultBlockState();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        if (!lower.canSurvive(level, pos)) {
            level.setBlock(pos, state, 2);
            return false;
        }
        DoublePlantBlock.placeAt(level, lower, pos, 2);
        return true;
    }
}
