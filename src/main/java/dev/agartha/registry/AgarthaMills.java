package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.mill.MillGrindstoneBlock;
import dev.agartha.mill.MillShaftBlock;
import dev.agartha.mill.MillingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The working parts of a river mill besides its wheel. Their data and looks come from {@code dev/generators/generate_mills.py}. */
public final class AgarthaMills {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Agartha.MOD_ID);

    public static final DeferredBlock<MillShaftBlock> MILL_SHAFT = AgarthaBlocks.BLOCKS.registerBlock("mill_shaft", MillShaftBlock::new,
            p -> p.strength(2.0F, 3.0F).sound(SoundType.WOOD).noOcclusion());
    /** The stone alone: a building block, and what the grindstone turns. */
    public static final DeferredBlock<RotatedPillarBlock> MILLSTONE = AgarthaBlocks.BLOCKS.registerBlock("millstone", RotatedPillarBlock::new,
            p -> p.strength(2.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredBlock<MillGrindstoneBlock> MILL_GRINDSTONE = AgarthaBlocks.BLOCKS.registerBlock("mill_grindstone", MillGrindstoneBlock::new,
            p -> p.strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion());

    public static final DeferredItem<BlockItem> MILL_WHEEL_ITEM = item("mill_wheel", AgarthaBlocks.MILL_WHEEL);
    public static final DeferredItem<BlockItem> MILL_SHAFT_ITEM = item("mill_shaft", MILL_SHAFT);
    public static final DeferredItem<BlockItem> MILLSTONE_ITEM = item("millstone", MILLSTONE);
    public static final DeferredItem<BlockItem> MILL_GRINDSTONE_ITEM = item("mill_grindstone", MILL_GRINDSTONE);
    public static final DeferredItem<Item> FLOUR = AgarthaItems.ITEMS.registerSimpleItem("flour");
    public static final DeferredItem<Item> DEEPWHEAT_FLOUR = AgarthaItems.ITEMS.registerSimpleItem("deepwheat_flour");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MillShaftBlock.Entity>> MILL_SHAFT_ENTITY =
            BLOCK_ENTITIES.register("mill_shaft", () -> new BlockEntityType<>(MillShaftBlock.Entity::new, MILL_SHAFT.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MillGrindstoneBlock.Entity>> MILL_GRINDSTONE_ENTITY =
            BLOCK_ENTITIES.register("mill_grindstone", () -> new BlockEntityType<>(MillGrindstoneBlock.Entity::new, MILL_GRINDSTONE.get()));

    public static final DeferredHolder<RecipeType<?>, RecipeType<MillingRecipe>> MILLING =
            RECIPE_TYPES.register("milling", () -> RecipeType.simple(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "milling")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MillingRecipe>> MILLING_SERIALIZER =
            SERIALIZERS.register("milling", () -> new RecipeSerializer<>(MillingRecipe.MAP_CODEC, MillingRecipe.STREAM_CODEC));

    private AgarthaMills() {
    }

    private static DeferredItem<BlockItem> item(String name, DeferredBlock<? extends Block> block) {
        return AgarthaItems.ITEMS.registerItem(name, p -> new BlockItem(block.get(), p.useBlockDescriptionPrefix()));
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITIES.register(modBus);
        RECIPE_TYPES.register(modBus);
        SERIALIZERS.register(modBus);
    }
}
