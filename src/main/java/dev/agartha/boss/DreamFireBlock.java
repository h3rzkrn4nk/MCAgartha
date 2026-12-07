package dev.agartha.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Fire-shaped dream hazard with vanilla contact behavior but no spread or burnout ticks. */
public final class DreamFireBlock extends FireBlock {
    /** Whether the flame throws smoke particles; the Guardian's burning floor turns it off. */
    public static final BooleanProperty SMOKE = BooleanProperty.create("smoke");
    /** Renders with vanilla fire's models and texture (the Fire trial's chasing wall). */
    public static final BooleanProperty ORDINARY = BooleanProperty.create("ordinary");

    public DreamFireBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SMOKE,true).setValue(ORDINARY,false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SMOKE,ORDINARY);
    }

    /** Never rebuilds into vanilla fire when a neighbour changes. */
    @Override
    protected BlockState updateShape(BlockState state,LevelReader level,ScheduledTickAccess ticks,BlockPos pos,
            Direction direction,BlockPos neighbourPos,BlockState neighbourState,RandomSource random) {
        return canSurvive(state,level,pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    public void animateTick(BlockState state,Level level,BlockPos pos,RandomSource random) {
        if(state.getValue(SMOKE)) { super.animateTick(state,level,pos,random); return; }
        if(random.nextInt(24)==0)
            level.playLocalSound(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,SoundEvents.FIRE_AMBIENT,SoundSource.BLOCKS,
                    1.0F+random.nextFloat(),random.nextFloat()*.7F+.3F,false);
    }

    @Override
    protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {}
}