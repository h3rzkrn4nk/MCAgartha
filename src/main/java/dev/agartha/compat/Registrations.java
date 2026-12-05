package dev.agartha.compat;

import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Keeps property factories lazy when registering the alpha content on 1.21.1. */
public final class Registrations {
    private Registrations() {}
    public static final class Blocks extends DeferredRegister.Blocks {
        public Blocks(String namespace) { super(namespace); }
        public <B extends Block> DeferredBlock<B> registerBlock(String name, Function<BlockBehaviour.Properties, ? extends B> factory,
                UnaryOperator<BlockBehaviour.Properties> properties) {
            return register(name, () -> factory.apply(properties.apply(BlockBehaviour.Properties.of())));
        }
        public <B extends Block> DeferredBlock<B> registerBlock(String name, Function<BlockBehaviour.Properties, ? extends B> factory,
                Supplier<BlockBehaviour.Properties> properties) {
            return register(name, () -> factory.apply(properties.get()));
        }
        public DeferredBlock<Block> registerSimpleBlock(String name, UnaryOperator<BlockBehaviour.Properties> properties) {
            return registerBlock(name, Block::new, properties);
        }
    }
    public static final class Items extends DeferredRegister.Items {
        public Items(String namespace) { super(namespace); }
        public DeferredItem<Item> registerSimpleItem(String name, UnaryOperator<Item.Properties> properties) {
            return registerItem(name, p -> new Item(properties.apply(p)));
        }
        public <I extends Item> DeferredItem<I> registerItem(String name, Function<Item.Properties, ? extends I> factory,
                UnaryOperator<Item.Properties> properties) {
            return registerItem(name, p -> factory.apply(properties.apply(p)));
        }
    }
}
