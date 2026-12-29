package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Star Lens (Shrines.md): a Moonglass disc in a copper armillary, turned toward the Black Sun.
 * Woken by the Alignment, which needs open sky and the lens turned toward a randomly chosen target
 * ({@link #rightFacing}), rerolled for each kindling. Crouch-using a lens with an empty main hand
 * cycles four horizon directions and zenith; it glints when it is right. Aligned, it throws a beam up, holds a Vril field
 * like a Wayshrine, and its rest is Study, which maps the shrines and structures around it.
 */
public final class StarLensBlock extends WayshrineBlock {
    public static final EnumProperty<Direction> FACING = EnumProperty.create("facing", Direction.class, direction -> direction != Direction.DOWN);

    /** Zero means not rolled yet; 1..5 encode north, east, south, west and up. */
    public static final IntegerProperty TARGET = IntegerProperty.create("target", 0, 5);
    private static final Direction[] TARGETS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP};

    public StarLensBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(TARGET, 0));
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, TARGET);
    }

    @Override
    public ShrineType shrineType() {
        return ShrineType.STAR_LENS;
    }

    /** Mount telescopes on nearby ritual crystals and update only those linked to this altar. */
    private static void syncTelescope(Level level, BlockPos pos, Direction facing) {
        // Migrate the original floating north mount when an existing shrine is turned.
        if (level.getBlockState(pos.north()).getBlock() instanceof StarTelescopeBlock
                && !(level.getBlockState(pos.north().below()).getBlock() instanceof VrilCrystalBlock)) {
            level.removeBlock(pos.north(), false);
        }
        for (BlockPos crystal : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 2, 3))) {
            if (!(level.getBlockState(crystal).getBlock() instanceof VrilCrystalBlock)) continue;
            BlockPos mount = crystal.above();
            if (!pos.equals(StarTelescopeBlock.findAltar(level, mount))) continue;
            BlockState current = level.getBlockState(mount);
            if (current.getBlock() instanceof StarTelescopeBlock || current.canBeReplaced()) {
                level.setBlock(mount, AgarthaMagic.STAR_TELESCOPE.get().defaultBlockState()
                        .setValue(StarTelescopeBlock.FACING, facing), Block.UPDATE_ALL);
            }
        }
    }

    /** Clockwise around the horizon, then zenith, then back to north. */
    public static Direction nextFacing(Direction facing) {
        return switch (facing) {
            case NORTH -> Direction.EAST;
            case EAST -> Direction.SOUTH;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.UP;
            default -> Direction.NORTH;
        };
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) syncTelescope(level, pos, state.getValue(FACING));
    }

    /** Pick a target once per kindling cycle, keeping it stable while the player aligns it. */
    public static BlockState ensureTarget(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof StarLensBlock && state.getValue(TARGET) == 0) {
            state = rollTarget(state, level.getRandom());
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
        return state;
    }

    /** Each new cycle has a different randomly chosen direction, including zenith. */
    public static BlockState rollTarget(BlockState state, RandomSource random) {
        int previous = state.getValue(TARGET);
        int next = 1 + random.nextInt(previous == 0 ? 5 : 4);
        if (previous != 0 && next >= previous) next++;
        return state.setValue(TARGET, next);
    }

    public static Direction rightFacing(BlockState state) {
        return TARGETS[Math.max(1, state.getValue(TARGET)) - 1];
    }

    public static boolean aligned(BlockState state, BlockPos pos) {
        return state.getBlock() instanceof StarLensBlock && state.getValue(TARGET) != 0
                && state.getValue(FACING) == rightFacing(state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        // The drowned observatory's lens (the only one in Atlantis) shows the Astral road.
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer
                && !dev.agartha.boss.DreamEncounterManager.progress(serverPlayer).route
                && dev.agartha.world.structure.AtlantisCity.siteAt(server, pos) != null) {
            dev.agartha.boss.DreamEncounterManager.unlock(serverPlayer);
        }
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.SUCCESS;
            }
            state = ensureTarget(server, pos);
            if (level.getBlockEntity(pos.above()) instanceof OfferingBowlBlockEntity bowl && bowl.running()) {
                serverPlayer.displayClientMessage(Component.translatable("shrine.agartha.star_lens.locked"), true);
                return InteractionResult.SUCCESS;
            }
            BlockState turned = state.setValue(FACING, nextFacing(state.getValue(FACING)));
            server.setBlock(pos, turned, Block.UPDATE_ALL);
            syncTelescope(server, pos, turned.getValue(FACING));
            server.playSound(null, pos, AgarthaSounds.cue("block.star_lens.step"), SoundSource.BLOCKS, 0.7F, 1F);
            if (aligned(turned, pos)) {
                server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                        12, 0.25, 0.25, 0.25, 0.02);
                server.playSound(null, pos, AgarthaSounds.cue("block.star_lens.align"), SoundSource.BLOCKS, 1.0F, 1F);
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
        Direction right = rightFacing(state);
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
