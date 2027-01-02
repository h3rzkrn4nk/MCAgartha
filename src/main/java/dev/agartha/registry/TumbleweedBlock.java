package dev.agartha.registry;

import dev.agartha.entity.Tumbleweed;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gamerules.GameRules;

/** Lies under its galewood until the wind takes it ({@link Tumbleweed}). One that a player has set down stays where it is. */
public final class TumbleweedBlock extends BushBlock {
    public static final BooleanProperty ANCHORED = BooleanProperty.create("anchored");
    /** More than this many rolling nearby, and the rest wait. */
    private static final int CROWD = 10;

    public TumbleweedBlock(BlockBehaviour.Properties properties) {
        super(properties.randomTicks().offsetType(BlockBehaviour.OffsetType.NONE));
        registerDefaultState(stateDefinition.any().setValue(ANCHORED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ANCHORED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(ANCHORED, true);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(ANCHORED);
    }

    /** A settled weed can catch another gust before its next random tick. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!isRandomlyTicking(state) || !level.isPositionEntityTicking(pos)) return;
        if (level.getGameRules().get(GameRules.RANDOM_TICK_SPEED) == 0) return;
        if (!level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 128)) return;
        randomTick(state, level, pos, random);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getEntitiesOfClass(Tumbleweed.class, new net.minecraft.world.phys.AABB(pos).inflate(48)).size() >= CROWD) return;
        Tumbleweed.loose(level, pos, state);
    }
}
