package dev.agartha.world.fruit;

import com.mojang.serialization.MapCodec;
import dev.agartha.registry.AgarthaFlora;
import dev.agartha.registry.FloraFireBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The great leaves on top of a {@link FruitStemBlock}. As long as they are there, new fruit sprouts on the stem below
 * them, wherever there is room.
 */
public final class FruitCrownBlock extends BushBlock implements FloraFireBlocks.FireValues {
    /** One random tick in this many tries to sprout a fruit. */
    public static final int PATIENCE = 6;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 14, 14);

    private final String fruit, block;
    private final int most, reach;

    /** Bears at most {@code most} of {@code block} on the topmost {@code reach} blocks of its stem. */
    public FruitCrownBlock(String fruit, String block, int most, int reach, Properties properties) {
        super(properties);
        this.fruit = fruit;
        this.block = block;
        this.most = most;
        this.reach = reach;
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return MapCodec.unit(this);
    }

    private Block stem() {
        return AgarthaFlora.block(fruit + "_stem");
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(stem());
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(PATIENCE) == 0) sprout(level, pos, random, 0);
    }

    /** Puts a fruit of the given stage on the stem under a crown at {@code pos}, if it has room for one. */
    public boolean sprout(LevelAccessor level, BlockPos pos, RandomSource random, int age) {
        TrunkFruitBlock bearing = (TrunkFruitBlock) AgarthaFlora.block(block);
        int borne = 0;
        for (int down = 1; down <= reach; down++) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(pos.below(down).relative(way)).is(bearing)) borne++;
            }
        }
        if (borne >= most) return false;
        BlockPos on = pos.below(1 + random.nextInt(reach));
        Direction way = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        if (!level.getBlockState(on).is(stem()) || !level.isEmptyBlock(on.relative(way))) return false;
        level.setBlock(on.relative(way), bearing.defaultBlockState().setValue(TrunkFruitBlock.FACING, way.getOpposite())
                .setValue(bearing.age(), age), Block.UPDATE_CLIENTS);
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return 60;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return 30;
    }
}
