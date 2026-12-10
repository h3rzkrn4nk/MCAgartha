package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Star Lens (Shrines.md): a Moonglass disc in a copper armillary, turned toward the Black Sun.
 * Woken by the Alignment, which needs open sky and the lens turned the one right way of four
 * ({@link #rightFacing}, fixed by its position). Crouch-using a dormant lens with an empty hand
 * turns it a quarter; it glints when it is right. Aligned, it throws a beam up, holds a Vril field
 * like a Wayshrine, and its rest is Study, which maps the shrines and structures around it.
 */
public final class StarLensBlock extends WayshrineBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public StarLensBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    public ShrineType shrineType() {
        return ShrineType.STAR_LENS;
    }

    /** The way the lens at {@code pos} must face for the Alignment: one of four, fixed by its column. */
    public static Direction rightFacing(BlockPos pos) {
        long h = net.minecraft.util.Mth.getSeed(pos.getX(), 0, pos.getZ());
        return Direction.from2DDataValue((int) Math.floorMod(h ^ (h >>> 17), 4));
    }

    public static boolean aligned(BlockState state, BlockPos pos) {
        return state.getBlock() instanceof StarLensBlock && state.getValue(FACING) == rightFacing(pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!state.getValue(LIT) && player.isShiftKeyDown()) {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.SUCCESS;
            }
            if (level.getBlockEntity(pos.above()) instanceof OfferingBowlBlockEntity bowl && bowl.running()) {
                serverPlayer.displayClientMessage(Component.translatable("shrine.agartha.star_lens.locked"), true);
                return InteractionResult.SUCCESS;
            }
            BlockState turned = state.setValue(FACING, state.getValue(FACING).getClockWise());
            server.setBlock(pos, turned, Block.UPDATE_ALL);
            server.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.7F, 1.4F);
            if (aligned(turned, pos)) {
                server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                        12, 0.25, 0.25, 0.25, 0.02);
                server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.6F);
                serverPlayer.displayClientMessage(Component.translatable("shrine.agartha.star_lens.glints"), true);
            } else {
                serverPlayer.displayClientMessage(hint(turned, pos), true);
            }
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    /** The dialog's and the lens's hint: where the light falls short, or that it glints. */
    public static Component hint(BlockState state, BlockPos pos) {
        Direction right = rightFacing(pos);
        if (state.getValue(FACING) == right) return Component.translatable("shrine.agartha.star_lens.glints");
        return Component.translatable("shrine.agartha.star_lens.short",
                Component.translatable("shrine.agartha.direction." + right.getSerializedName()));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        // The beam: a thin column of light straight up into the sky.
        for (int i = 0; i < 3; i++) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2 + random.nextDouble() * 12,
                    pos.getZ() + 0.5, 0, 0.15, 0);
        }
    }
}
