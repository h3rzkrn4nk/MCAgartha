package dev.agartha.vril;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * The Vril Lantern and the Hollowbone Lantern (Focuses and Items.md, "Vril stores"): a lantern
 * that is also a small battery. Placed, it lights like any lantern (and counts as one in a ritual
 * circle). Carried in the hotbar it gives its Vril back while the player is short, and fills
 * again at a lit shrine or beside a charged crystal ({@link VrilItemEvents}).
 *
 * <p>The charge lives in the block state, in steps of {@link #UNIT} Vril (two for the Hollowbone
 * Lantern's 60), and rides on the item as its {@code block_state} component, so a lantern keeps it
 * when picked up and placed again.
 */
public final class VrilLanternBlock extends LanternBlock {
    public static final int STEPS = 30;
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, STEPS);
    private final boolean hollow;

    public VrilLanternBlock(Properties properties, boolean hollow) {
        super(properties);
        this.hollow = hollow;
        registerDefaultState(defaultBlockState().setValue(CHARGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CHARGE);
    }

    public boolean hollow() {
        return hollow;
    }

    /** Vril per charge step. */
    public float unit() {
        return (hollow ? VrilBalance.HOLLOW_LANTERN_CAPACITY : VrilBalance.LANTERN_CAPACITY) / (float) STEPS;
    }

    public float capacity() {
        return hollow ? VrilBalance.HOLLOW_LANTERN_CAPACITY : VrilBalance.LANTERN_CAPACITY;
    }

    // ---- The charge on a carried lantern ----

    /** Charge steps held by a lantern item. */
    public static int steps(ItemStack stack) {
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        Integer v = props.get(CHARGE);
        return v == null ? 0 : Math.clamp(v, 0, STEPS);
    }

    public static void setSteps(ItemStack stack, int steps) {
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        stack.set(DataComponents.BLOCK_STATE, props.with(CHARGE, Math.clamp(steps, 0, STEPS)));
    }

    /** The lantern block {@code stack} places, or null. */
    public static VrilLanternBlock of(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof VrilLanternBlock l
                ? l : null;
    }
}
