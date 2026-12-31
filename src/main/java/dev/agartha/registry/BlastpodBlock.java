package dev.agartha.registry;

import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jetbrains.annotations.Nullable;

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

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!isMaxAge(state) || !stack.canPerformAction(ItemAbilities.SHEARS_HARVEST)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel server) {
            spill(server, SHEARED, state, pos, stack, player);
            server.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1F, 1F);
            server.setBlock(pos, getStateForAge(SHORN), Block.UPDATE_CLIENTS);
            server.gameEvent(player, GameEvent.SHEAR, pos);
            stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void spill(ServerLevel level, ResourceKey<LootTable> table, BlockState state, BlockPos pos, ItemStack tool, @Nullable Entity cause) {
        var context = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_STATE, state)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, tool)
                .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, cause)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.BLOCK);
        level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(context).forEach(drop -> popResource(level, pos, drop));
    }

    // ---- The burst ----

    /** Bursts a ripe plant, which spills its powder and goes on growing. Nothing happens to an unripe one. */
    public void burst(ServerLevel level, BlockPos pos, @Nullable Entity cause) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this) || !isMaxAge(state)) return;
        // Shorn first: whatever the blast brings about finds no ripe plant here any more.
        level.setBlock(pos, getStateForAge(SHORN), Block.UPDATE_CLIENTS);
        spill(level, BURST, state, pos, ItemStack.EMPTY, cause);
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
            if (near.hurt(level.damageSources().explosion(null, cause), BURST_DAMAGE)) {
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
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (!(level instanceof ServerLevel server) || !isMaxAge(state) || entity.isSteppingCarefully() || entity.isSpectator()
                || !(entity instanceof Player || entity instanceof Enemy)) return;
        // The server knows how a player moves only from the client's word; its own copy stands still.
        Vec3 movement = entity instanceof Player ? entity.getKnownMovement()
                : new Vec3(entity.getX() - entity.xOld, 0, entity.getZ() - entity.zOld);
        if (movement.horizontalDistanceSqr() > 1.0E-5) burst(server, pos, entity);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (level instanceof ServerLevel server) burst(server, hit.getBlockPos(), projectile.getOwner());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
            boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, from, movedByPiston);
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
