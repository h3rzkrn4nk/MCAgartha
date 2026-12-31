package dev.agartha.world.fruit;

import dev.agartha.Agartha;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

/** What a planted mango, banana or papaya sends up. It has no item of its own: the fruit is the seed. */
public final class FruitSaplingBlock extends SaplingBlock {
    /** Soil and sand, as palms like it. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "fruit_tree_ground"));

    private final String fruit;

    public FruitSaplingBlock(String fruit, Properties properties) {
        super(new TreeGrower("agartha:" + fruit + "_tree", Optional.empty(), Optional.of(ResourceKey.create(
                Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, fruit + "_tree"))), Optional.empty()),
                properties);
        this.fruit = fruit;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(GROUND);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(dev.agartha.registry.AgarthaFruits.ITEMS.get(fruit).get());
    }
}
