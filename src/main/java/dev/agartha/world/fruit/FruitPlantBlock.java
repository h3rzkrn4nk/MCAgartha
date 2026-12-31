package dev.agartha.world.fruit;

import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A fruit that grows on a plant of its own, on the ground of the tag {@code <fruit>_ground}: pineapple and dragonfruit. */
public final class FruitPlantBlock extends FruitBlock {
    private static final VoxelShape YOUNG = Block.box(4, 0, 4, 12, 7, 12), GROWN = Block.box(2, 0, 2, 14, 15, 14);

    private final TagKey<Block> ground;

    public FruitPlantBlock(String fruit, Properties properties) {
        super(fruit, properties);
        ground = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, fruit + "_ground"));
    }

    @Override
    public IntegerProperty age() {
        return BlockStateProperties.AGE_3;
    }

    /** A grown plant needs no second youth. */
    @Override
    protected int picked() {
        return 1;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(ground);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(age()) == 0 ? YOUNG : GROWN;
    }
}
