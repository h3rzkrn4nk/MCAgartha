package dev.agartha.world.puzzle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Sun Temple's floor-standing mirror (a diagonal pane, see PuzzleDoors#reflect) or fixed dawn lens. */
public final class SunOpticBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<SunOpticBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            propertiesCodec(),
            Codec.BOOL.fieldOf("mirror").forGetter(block -> block.mirror)
    ).apply(instance, SunOpticBlock::new));

    /** The mirror's pane stands on the diagonal, so its outline is the square it turns in. */
    private static final Map<Direction, VoxelShape> MIRROR_SHAPES = rotateHorizontal(new double[][] {
            {4, 0, 4, 12, 2, 12}, {7, 2, 7, 9, 4, 9}, {3, 4, 3, 13, 15.5, 13}});
    private static final Map<Direction, VoxelShape> LENS_SHAPES = rotateHorizontal(new double[][] {
            {3, 0, 3, 13, 2, 13}, {5, 2, 5, 11, 5, 11}, {2, 5, 2, 14, 15, 13}});

    /** The north-facing boxes turned to each horizontal direction. */
    private static Map<Direction, VoxelShape> rotateHorizontal(double[][] boxes) {
        Map<Direction, VoxelShape> shapes = new java.util.EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                shape = Shapes.or(shape, switch (facing) {
                    case EAST -> Block.box(16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]);
                    case SOUTH -> Block.box(16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]);
                    case WEST -> Block.box(b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]);
                    default -> Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
                });
            }
            shapes.put(facing, shape);
        }
        return shapes;
    }

    /** A mirror's pane on the diagonal (turns light a right angle) or square to its facing (throws
     *  light back or lets it pass by its edge); see {@link MirrorOptics}. Lenses ignore it. */
    public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");

    private final boolean mirror;

    public SunOpticBlock(Properties properties, boolean mirror) {
        super(properties);
        this.mirror = mirror;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DIAGONAL, true));
    }

    @Override
    protected MapCodec<SunOpticBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DIAGONAL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (mirror ? MIRROR_SHAPES : LENS_SHAPES).get(state.getValue(FACING));
    }
}
