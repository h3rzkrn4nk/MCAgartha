package dev.agartha.mill;

import dev.agartha.registry.AgarthaSounds;
import com.mojang.serialization.MapCodec;
import dev.agartha.registry.AgarthaMills;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

/**
 * The mill's grindstone: a millstone on the shaft, running in a trough. It grinds {@link MillingRecipe} items, but only
 * while a waterwheel turns its line. There is no screen: a click with something to grind fills the trough, an empty hand
 * takes the meal out (or, before there is any, the grain). Hoppers fill it from above and the sides and empty it from below.
 */
public final class MillGrindstoneBlock extends RotatedPillarBlock implements EntityBlock {
    public static final MapCodec<MillGrindstoneBlock> CODEC = simpleCodec(MillGrindstoneBlock::new);
    /** Ticks to grind one item: a quarter turn of the stone. */
    public static final int GRIND_TICKS = 50;
    private static final VoxelShape X = Shapes.or(Block.box(0, 0, 1, 16, 5, 15), Block.box(3, 5, 2, 13, 15, 14));
    private static final VoxelShape Z = Shapes.or(Block.box(1, 0, 0, 15, 5, 16), Block.box(2, 5, 3, 14, 15, 13));

    public MillGrindstoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(MillPower.TURNING, false));
    }

    @Override
    public MapCodec<MillGrindstoneBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MillPower.TURNING);
    }

    /** Its axle lies along the shaft it is set against, or else across the player's view. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getClickedFace().getAxis();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState beside = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            if (MillPower.carries(beside, side.getAxis()) && beside.getBlock() instanceof MillShaftBlock) axis = side.getAxis();
        }
        return defaultBlockState().setValue(AXIS, axis.isHorizontal() ? axis : context.getHorizontalDirection().getClockWise().getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.Z ? Z : X;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis() == state.getValue(AXIS)) level.scheduleTick(pos, this, 1);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean turning = state.getValue(MillPower.TURNING), driven = MillPower.driven(level, pos, state.getValue(AXIS), turning);
        if (driven == turning) return;
        level.setBlock(pos, state.setValue(MillPower.TURNING, driven), Block.UPDATE_ALL);
        MillPower.tellPast(level, pos, state.getValue(AXIS));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Entity stone) Containers.dropContents(level, pos, stone);
        super.onRemove(state, level, pos, now, moved);
        if (!state.is(now.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server) MillPower.tellPast(server, pos, state.getValue(AXIS));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        // Only the server knows the recipes, so the client lets it decide.
        if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof Entity stone)) return ItemInteractionResult.SUCCESS;
        if (!stone.grinds(server, held)) return stone.takeOut(player) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
        if (stone.add(held)) {
            level.playSound(null, pos, AgarthaSounds.cue("block.mill.pour"), SoundSource.BLOCKS, 0.8F, 1F);
            if (!state.getValue(MillPower.TURNING) && player instanceof ServerPlayer miller) {
                miller.displayClientMessage(Component.translatable("message.agartha.mill_grindstone.still"), true);
            }
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof Entity stone && stone.takeOut(player)) return InteractionResult.SUCCESS;
        if (!state.getValue(MillPower.TURNING) && player instanceof ServerPlayer miller) {
            miller.displayClientMessage(Component.translatable("message.agartha.mill_grindstone.still"), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != AgarthaMills.MILL_GRINDSTONE_ENTITY.get()) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Entity>) Entity::grind;
    }

    public static final class Entity extends BlockEntity implements WorldlyContainer {
        public static final int INPUT = 0, OUTPUT = 1;
        private static final int[] FROM_BELOW = {OUTPUT}, ELSEWHERE = {INPUT};
        private static final RecipeManager.CachedCheck<SingleRecipeInput, MillingRecipe> RECIPES = RecipeManager.createCheck(AgarthaMills.MILLING.get());
        private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
        private int progress;

        public Entity(BlockPos pos, BlockState state) {
            super(AgarthaMills.MILL_GRINDSTONE_ENTITY.get(), pos, state);
        }

        private static ItemStack ground(ServerLevel level, ItemStack input) {
            if (input.isEmpty()) return ItemStack.EMPTY;
            SingleRecipeInput one = new SingleRecipeInput(input);
            return RECIPES.getRecipeFor(one, level).map(recipe -> recipe.value().assemble(one, level.registryAccess())).orElse(ItemStack.EMPTY);
        }

        boolean grinds(ServerLevel level, ItemStack stack) {
            return !ground(level, stack).isEmpty();
        }

        /** Moves what fits of {@code held} into the trough. */
        boolean add(ItemStack held) {
            ItemStack input = items.get(INPUT);
            if (input.isEmpty()) {
                items.set(INPUT, held.split(held.getCount()));
            } else {
                int fits = ItemStack.isSameItemSameComponents(input, held) ? Math.min(held.getCount(), input.getMaxStackSize() - input.getCount()) : 0;
                if (fits <= 0) return false;
                input.grow(fits);
                held.shrink(fits);
            }
            setChanged();
            return true;
        }

        /** Gives the player the meal, or, if there is none, what is still to be ground. */
        boolean takeOut(Player player) {
            for (int slot : new int[] {OUTPUT, INPUT}) {
                ItemStack stack = items.get(slot);
                if (stack.isEmpty()) continue;
                items.set(slot, ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(stack);
                if (level != null) level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1F);
                setChanged();
                return true;
            }
            return false;
        }

        static void grind(Level level, BlockPos pos, BlockState state, Entity stone) {
            ItemStack input = stone.items.get(INPUT);
            if (!state.getValue(MillPower.TURNING) || input.isEmpty() || !(level instanceof ServerLevel server)) {
                stone.progress = 0;
                return;
            }
            // Between items the recipe can't change, so it is looked up only when one starts and when it is done.
            if (stone.progress == 0 && !stone.room(ground(server, input))) return;
            if (stone.progress % 10 == 0) {
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, input), pos.getX() + 0.5, pos.getY() + 0.4,
                        pos.getZ() + 0.5, 3, 0.2, 0.05, 0.2, 0.02);
            }
            if (stone.progress == 0) level.playSound(null, pos, AgarthaSounds.cue("block.mill.grind"), SoundSource.BLOCKS, 0.25F, 1F);
            if (++stone.progress < GRIND_TICKS) return;
            stone.progress = 0;
            ItemStack made = ground(server, input);
            if (!stone.room(made)) return;
            ItemStack output = stone.items.get(OUTPUT);
            if (output.isEmpty()) stone.items.set(OUTPUT, made);
            else output.grow(made.getCount());
            input.shrink(1);
            stone.setChanged();
        }

        private boolean room(ItemStack made) {
            ItemStack output = items.get(OUTPUT);
            return !made.isEmpty() && (output.isEmpty() || ItemStack.isSameItemSameComponents(output, made)
                    && output.getCount() + made.getCount() <= output.getMaxStackSize());
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            ValueInput input = new ValueInput(tag, registries);
            items.clear();
            ContainerHelper.loadAllItems(tag, items, registries);
            progress = input.getIntOr("progress", 0);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            ValueOutput output = new ValueOutput(tag, registries);
            ContainerHelper.saveAllItems(tag, items, registries);
            output.putInt("progress", progress);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveCustomOnly(registries);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        // ---- Container, for hoppers ----

        @Override
        public int[] getSlotsForFace(Direction side) {
            return side == Direction.DOWN ? FROM_BELOW : ELSEWHERE;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == INPUT && level instanceof ServerLevel server && grinds(server, stack);
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
            return canPlaceItem(slot, stack);
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
            return slot == OUTPUT;
        }

        @Override
        public int getContainerSize() {
            return items.size();
        }

        @Override
        public boolean isEmpty() {
            return items.stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            ItemStack taken = ContainerHelper.removeItem(items, slot, count);
            if (!taken.isEmpty()) setChanged();
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return ContainerHelper.takeItem(items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            items.set(slot, stack);
            stack.limitSize(getMaxStackSize(stack));
            setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(this, player);
        }

        @Override
        public void clearContent() {
            items.clear();
            setChanged();
        }
    }
}
