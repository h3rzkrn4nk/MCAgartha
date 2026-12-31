package dev.agartha.world.fruit;

import com.mojang.serialization.MapCodec;
import dev.agartha.Agartha;
import dev.agartha.registry.FloraFireBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * A tropical fruit on its plant. It ripens by day, anyone can pick it by hand, and the plant stays and bears again.
 * What it hangs from or stands on is up to {@link FruitPlantBlock}, {@link HangingFruitBlock} and
 * {@link TrunkFruitBlock}. Looks and data come from {@code dev/generators/generate_fruits.py}.
 */
public abstract class FruitBlock extends BushBlock implements BonemealableBlock, FloraFireBlocks.FireValues {
    /** One random tick in this many brings a fruit a stage further: about 6 minutes a stage. */
    public static final int PATIENCE = 5;

    private final String fruit;

    protected FruitBlock(String fruit, Properties properties) {
        super(properties);
        this.fruit = fruit;
        registerDefaultState(stateDefinition.any().setValue(age(), 0));
    }

    /** It is never built from data. */
    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return MapCodec.unit(this);
    }

    /** Its stages. The last is the ripe one. */
    public abstract IntegerProperty age();

    /** The stage a plant falls back to once it has been picked. */
    protected int picked() {
        return 0;
    }

    public final int ripeAge() {
        return age().getPossibleValues().size() - 1;
    }

    public final boolean isRipe(BlockState state) {
        return state.getValue(age()) >= ripeAge();
    }

    /** What picking a ripe one gives. */
    public final ResourceKey<LootTable> harvest() {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "harvest/" + fruit));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(age());
    }

    // ---- Ripening ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !isRipe(state);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (isRipe(state) || level.getRawBrightness(pos, 0) < 9
                || !CommonHooks.canCropGrow(level, pos, state, random.nextInt(PATIENCE) == 0)) return;
        level.setBlock(pos, state.cycle(age()), Block.UPDATE_CLIENTS);
        CommonHooks.fireCropGrowPost(level, pos, state);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return !isRipe(state);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (!isRipe(state)) level.setBlock(pos, state.cycle(age()), Block.UPDATE_CLIENTS);
    }

    // ---- Picking ----

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        // Bone meal goes on an unripe fruit; everything else picks, whatever is in the hand.
        return !isRipe(state) && stack.is(Items.BONE_MEAL) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isRipe(state)) return super.useWithoutItem(state, level, pos, player, hit);
        if (level instanceof ServerLevel server) {
            var context = new LootParams.Builder(server).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.BLOCK);
            server.getServer().reloadableRegistries().getLootTable(harvest()).getRandomItems(context).forEach(drop -> popResource(server, pos, drop));
            server.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1F,
                    0.8F + server.getRandom().nextFloat() * 0.4F);
            BlockState bare = state.setValue(age(), picked());
            server.setBlock(pos, bare, Block.UPDATE_CLIENTS);
            server.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, bare));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    // ---- As plants burn ----

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return 60;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return 30;
    }
}
