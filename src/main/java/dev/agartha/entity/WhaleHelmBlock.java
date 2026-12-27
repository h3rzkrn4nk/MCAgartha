package dev.agartha.entity;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The helmsman's seat of a whale's deck: whoever sits in it steers ({@link SkyWhale}). One per deck. Set
 * anywhere else it is only a chair-shaped ornament. Facing is the way its sitter looks.
 */
public final class WhaleHelmBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<WhaleHelmBlock> CODEC = simpleCodec(WhaleHelmBlock::new);
    /** Facing north: the seat, and its back behind the sitter (to the south). */
    private static final Map<Direction, VoxelShape> SHAPES = rotateHorizontal(Shapes.or(
            Block.box(2, 0, 2, 14, 7, 14), Block.box(2, 7, 12, 14, 16, 14)));

    public WhaleHelmBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<WhaleHelmBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** 1.21.1 has no Shapes.rotateHorizontal: the north-facing shape turned to each horizontal facing. */
    private static Map<Direction, VoxelShape> rotateHorizontal(VoxelShape north) {
        Map<Direction, VoxelShape> shapes = new java.util.EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape[] turned = {Shapes.empty()};
            int quarters = (facing.get2DDataValue() - Direction.NORTH.get2DDataValue() + 4) % 4;
            north.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
                double ax = x0, az = z0, bx = x1, bz = z1;
                for (int q = 0; q < quarters; q++) {
                    // Clockwise seen from above: (x, z) -> (1 - z, x).
                    double nax = 1 - bz, nbx = 1 - az, naz = ax, nbz = bx;
                    ax = nax; bx = nbx; az = naz; bz = nbz;
                }
                turned[0] = Shapes.or(turned[0], Shapes.box(ax, y0, az, bx, y1, bz));
            });
            shapes.put(facing, turned[0]);
        }
        return shapes;
    }
}
