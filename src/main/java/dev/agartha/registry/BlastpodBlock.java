package dev.agartha.registry;

import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jspecify.annotations.Nullable;

/**
 * The Blastpod: a crop of the volcanic country whose ripe pods are full of gunpowder. Shears take them unharmed.
 * Anything rougher (walking through without sneaking, a projectile, a redstone signal, breaking the plant) makes
 * them burst, which hurts whoever is near, breaks no blocks, spills a little less gunpowder and sets off the ripe
 * plants beside it. A shorn or burst plant stays and ripens again, so a signal and a hopper make a farm.
 *
 * <p>Its data and textures come from {@code dev/generators/generate_blastpod.py}.
 */
public final class BlastpodBlock extends CropBlock {
    public static final int RIPE = 3;
    /** The age a plant falls back to once its pods are gone. */
    public static final int SHORN = 1;
    /** How far a burst reaches, and what it deals to each creature there. */
    public static final double BURST_RADIUS = 2.5;
    public static final float BURST_DAMAGE = 4F;
    /** What the wild plant grows on besides ordinary soil. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, id("blastpod_ground"));
    public static final ResourceKey<LootTable> SHEARED = ResourceKey.create(Registries.LOOT_TABLE, id("harvest/blastpod"));
    public static final ResourceKey<LootTable> BURST = ResourceKey.create(Registries.LOOT_TABLE, id("harvest/blastpod_burst"));

    public BlastpodBlock(Properties properties) {
        super(properties);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.AGE_3);
    }

    @Override
    protected IntegerProperty getAgeProperty() {
        return BlockStateProperties.AGE_3;
    }

    @Override
    public int getMaxAge() {
        return RIPE;
    }

    /** Half the pace of its few ages would allow: this is a crop that is worth more than bread. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextBoolean()) super.randomTick(state, level, pos, random);
    }

    @Override
    protected int getBonemealAgeIncrease(Level level) {
        return 1;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return AgarthaBlocks.BLASTPOD_SEEDS.get();
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(GROUND);
    }

    /** World generation places it before there is any light to grow by. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level instanceof net.minecraft.world.level.WorldGenLevel && !(level instanceof Level)
                ? level.getBlockState(pos.below()).is(GROUND) : super.canSurvive(state, level, pos);
    }

    // ---- The harvest ----

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!isMaxAge(state) || !stack.canPerformAction(ItemAbilities.SHEARS_HARVEST)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel server) {
            dropFromBlockInteractLootTable(server, SHEARED, state, null, stack, player, (l, drop) -> popResource(l, pos, drop));
            server.playSound(null, pos, SoundEvents.SHEARS_SNIP, SoundSource.BLOCKS, 1F, 1F);
            server.setBlock(pos, getStateForAge(SHORN), Block.UPDATE_CLIENTS);
            server.gameEvent(player, GameEvent.SHEAR, pos);
            stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }

    // ---- The burst ----

    /** Bursts a ripe plant, which spills its powder and goes on growing. Nothing happens to an unripe one. */
    public void burst(ServerLevel level, BlockPos pos, @Nullable Entity cause) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this) || !isMaxAge(state)) return;
        // Shorn first: whatever the blast brings about finds no ripe plant here any more.
        level.setBlock(pos, getStateForAge(SHORN), Block.UPDATE_CLIENTS);
        dropFromBlockInteractLootTable(level, BURST, state, null, null, cause, (l, drop) -> popResource(l, pos, drop));
        blast(level, pos, cause);
    }

    /** The blast alone: hurts and shoves what is near, and sets off the ripe plants beside it a moment later. */
    private void blast(ServerLevel level, BlockPos pos, @Nullable Entity cause) {
        Vec3 centre = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.EXPLOSION, centre.x, centre.y, centre.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SMOKE, centre.x, centre.y, centre.z, 12, 0.3, 0.3, 0.3, 0.03);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6F,
                1.5F + level.getRandom().nextFloat() * 0.3F);
        level.gameEvent(cause, GameEvent.EXPLODE, pos);
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, BURST_RADIUS * 2,
                BURST_RADIUS * 2, BURST_RADIUS * 2), e -> e.isAlive() && e.position().closerThan(centre, BURST_RADIUS))) {
            if (near.hurtServer(level, level.damageSources().explosion(null, cause), BURST_DAMAGE)) {
                near.knockback(0.5, centre.x - near.getX(), centre.z - near.getZ());
            }
        }
        for (BlockPos beside : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            BlockState other = level.getBlockState(beside);
            if (other.is(this) && isMaxAge(other)) level.scheduleTick(beside.immutable(), this, 3 + level.getRandom().nextInt(4));
        }
    }

    /** Set off by a neighbour. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        burst(level, pos, null);
    }

    /** Players who don't sneak and monsters burst the pods they brush against; animals know better. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects,
            boolean precise) {
        super.entityInside(state, level, pos, entity, effects, precise);
        // It has no collision, so an arrow never lands on it: it bursts as the arrow flies through.
        if (entity instanceof Projectile shot) {
            if (level instanceof ServerLevel server && isMaxAge(state) && shot.getDeltaMovement().lengthSqr() > 1.0E-3) burst(server, pos.immutable(), shot.getOwner());
            return;
        }
        if (!(level instanceof ServerLevel server) || !isMaxAge(state) || entity.isSteppingCarefully() || entity.isSpectator()
                || !(entity instanceof Player || entity instanceof Enemy)) return;
        Vec3 movement = entity.isClientAuthoritative() ? entity.getKnownMovement() : entity.oldPosition().subtract(entity.position());
        if (movement.horizontalDistanceSqr() > 1.0E-5) burst(server, pos, entity);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (level instanceof ServerLevel server) burst(server, hit.getBlockPos(), projectile.getOwner());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level instanceof ServerLevel server && isMaxAge(state) && level.hasNeighborSignal(pos)) burst(server, pos, null);
    }

    /** Torn out ripe without shears, it goes off in the hand. The drops are the loot table's. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && isMaxAge(state) && !player.isCreative()
                && !player.getMainHandItem().canPerformAction(ItemAbilities.SHEARS_HARVEST)) blast(server, pos, player);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
