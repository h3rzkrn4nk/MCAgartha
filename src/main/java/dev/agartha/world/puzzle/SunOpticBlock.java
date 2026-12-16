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
    private static final Map<Direction, VoxelShape> MIRROR_SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12), Block.box(7, 2, 7, 9, 4, 9),
            Block.box(3, 4, 3, 13, 15.5, 13)));
    private static final Map<Direction, VoxelShape> LENS_SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(3, 0, 3, 13, 2, 13), Block.box(5, 2, 5, 11, 5, 11),
            Block.box(2, 5, 2, 14, 15, 13)));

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
