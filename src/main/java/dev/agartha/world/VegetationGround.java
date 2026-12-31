package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/** Keeps Agartha vegetation off and out from under custom trees and giant mushrooms. */
public final class VegetationGround {
    /** Logs, leaves, caps and stems of Agartha's own trees and mushrooms (incl. bone/froglight mushrooms). */
    public static final TagKey<Block> CUSTOM_TREE_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("agartha", "custom_tree_blocks"));
    private static final int VEGETAL = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
    /** Decoration step currently running on this thread (-1 outside applyBiomeDecoration). */
    private static final ThreadLocal<int[]> STEP = ThreadLocal.withInitial(() -> new int[]{-1});

    private VegetationGround() {}

    public static void setStep(int step) { STEP.get()[0] = step; }

    /** The decoration step running on this thread, or -1 outside decoration. */
    public static int step() { return STEP.get()[0]; }

    /** True while the vegetal decoration step runs for an Agartha chunk. */
    public static boolean agarthaVegetalStep(ChunkGenerator generator) {
        return STEP.get()[0] == VEGETAL && generator.getBiomeSource() instanceof AgarthaBiomeSource;
    }

    /** True when a vegetal-step feature in the Agartha dimension would start on top of a custom
     *  tree or mushroom. Checked for every configured feature, so scattered patch members
     *  (flowers, grass) are covered as well as the patch or tree origin itself. */
    public static boolean onCustomTree(WorldGenLevel level, ChunkGenerator generator, BlockPos origin) {
        return agarthaVegetalStep(generator)
                && level.getBlockState(origin.below()).is(CUSTOM_TREE_BLOCKS);
    }

    /** Removes blocks in the column, bottom up, that can no longer stand (plants whose ground
     *  was cut away or replaced; a tall plant's top goes with its bottom). Every feature that
     *  changes the ground must call this: worldgen writes send no neighbour updates, so a plant
     *  placed earlier, by this chunk or a neighbour, would stay floating. */
    public static void clearUnsupported(WorldGenLevel level, int x, int z, int fromY, int toY) {
        var pos = new BlockPos.MutableBlockPos();
        for (int y = fromY; y <= toY; y++) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (state.isAir() || !state.getFluidState().isEmpty() || state.isSolidRender(level, pos)) continue;
            // Mushrooms fail their light check before lighting exists: judge them by their footing.
            boolean stands = state.getBlock() instanceof MushroomBlock
                    ? level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    : state.canSurvive(level, pos);
            if (!stands) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    static boolean isCanopy(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(CUSTOM_TREE_BLOCKS);
    }

    /** Rejects positions with any tree or giant-mushroom block overhead within a box
     *  ({@code radius} blocks out, {@code height} blocks up). */
    public static final class OpenCanopyFilter extends PlacementFilter {
        public static final MapCodec<OpenCanopyFilter> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(0, 16).fieldOf("radius").forGetter(f -> f.radius),
                Codec.intRange(1, 64).fieldOf("height").forGetter(f -> f.height)
        ).apply(i, OpenCanopyFilter::new));
        private final int radius, height;

        public OpenCanopyFilter(int radius, int height) { this.radius = radius; this.height = height; }

        @Override protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos origin) {
            var level = context.getLevel();
            var p = new BlockPos.MutableBlockPos();
            int top = Math.min(origin.getY() + height, level.getMaxBuildHeight());
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++)
                for (int y = origin.getY() + 1; y <= top; y++)
                    if (isCanopy(level.getBlockState(p.set(origin.getX() + x, y, origin.getZ() + z)))) return false;
            return true;
        }

        @Override public PlacementModifierType<?> type() { return AgarthaPlacements.OPEN_CANOPY.get(); }
    }
}
