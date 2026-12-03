package dev.agartha.registry;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class MawSkyViewBlock extends Block {
    public static final IntegerProperty TILE_X = IntegerProperty.create("tile_x", 0, 18);
    public static final IntegerProperty TILE_Z = IntegerProperty.create("tile_z", 0, 18);

    public MawSkyViewBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TILE_X, 0).setValue(TILE_Z, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TILE_X, TILE_Z);
    }
}
