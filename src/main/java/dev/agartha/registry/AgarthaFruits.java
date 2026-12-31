package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.world.fruit.FruitBlock;
import dev.agartha.world.fruit.FruitCrownBlock;
import dev.agartha.world.fruit.FruitLeavesBlock;
import dev.agartha.world.fruit.FruitPlantBlock;
import dev.agartha.world.fruit.FruitSaplingBlock;
import dev.agartha.world.fruit.FruitStemBlock;
import dev.agartha.world.fruit.HangingFruitBlock;
import dev.agartha.world.fruit.TrunkFruitBlock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

/**
 * The fruits of the Tropics, their plants and the dishes made of them. Each fruit is its own seed: used on the
 * ground (a passionfruit: under leaves or a ceiling) it is planted, and anywhere else it is eaten.
 * Textures, models, growth in the wild and recipes come from {@code dev/generators/generate_fruits.py}.
 */
public final class AgarthaFruits {
    /** The fruits, by name. */
    public static final Map<String, DeferredItem<? extends Item>> ITEMS;
    /** Every one of them, for salads and hungry birds. */
    public static final TagKey<Item> TROPICAL = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "tropical_fruits"));

    public static final DeferredBlock<FruitSaplingBlock> MANGO_SAPLING = sapling("mango"), BANANA_SAPLING = sapling("banana"),
            PAPAYA_SAPLING = sapling("papaya");
    public static final DeferredBlock<HangingFruitBlock> MANGO_FRUIT = fruit("mango_fruit", p -> new HangingFruitBlock("mango", false, p));
    public static final DeferredBlock<TrunkFruitBlock> BANANA_BUNCH = fruit("banana_bunch", p -> new TrunkFruitBlock("banana", p));
    public static final DeferredBlock<TrunkFruitBlock> PAPAYA_FRUIT = fruit("papaya_fruit", p -> new TrunkFruitBlock("papaya", p));
    public static final DeferredBlock<FruitPlantBlock> PINEAPPLE_PLANT = fruit("pineapple_plant", p -> new FruitPlantBlock("pineapple", p));
    public static final DeferredBlock<FruitPlantBlock> DRAGONFRUIT_CACTUS = fruit("dragonfruit_cactus", p -> new FruitPlantBlock("dragonfruit", p));
    public static final DeferredBlock<HangingFruitBlock> PASSIONFRUIT_VINE = fruit("passionfruit_vine",
            p -> new HangingFruitBlock("passionfruit", true, p));

    public static final DeferredBlock<FruitLeavesBlock> MANGO_LEAVES = AgarthaBlocks.BLOCKS.registerBlock("mango_leaves",
            p -> new FruitLeavesBlock("mango_fruit", p), () -> BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LEAVES));
    public static final DeferredBlock<FruitStemBlock> BANANA_STEM = stem("banana_stem", 8), PAPAYA_STEM = stem("papaya_stem", 6);
    public static final DeferredBlock<FruitCrownBlock> BANANA_CROWN = crown("banana_crown", "banana", "banana_bunch", 1, 1),
            PAPAYA_CROWN = crown("papaya_crown", "papaya", "papaya_fruit", 5, 2);

    public static final DeferredItem<Item> GRILLED_PINEAPPLE = dish("grilled_pineapple", 7, 0.6F);
    public static final DeferredItem<Item> BANANA_BREAD = dish("banana_bread", 8, 0.7F);
    /** A coconut bowl of whatever three fruits there are. */
    public static final DeferredItem<Item> TROPICAL_FRUIT_SALAD = AgarthaItems.ITEMS.registerItem("tropical_fruit_salad", p -> new Item(
            p.stacksTo(16).food(food(10, 0.7F, AgarthaItems.COCONUT_BOWL.get(), new MobEffectInstance(MobEffects.REGENERATION, 200)).build())));
    public static final DeferredItem<Item> ISLAND_SMOOTHIE = AgarthaItems.ITEMS.registerItem("island_smoothie", p -> new Drink(
            p.stacksTo(16).food(food(6, 0.6F, AgarthaItems.COCONUT_BOWL.get(), new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200),
                    new MobEffectInstance(MobEffects.SLOW_FALLING, 400)).build())));

    static {
        var items = new LinkedHashMap<String, DeferredItem<? extends Item>>();
        seed(items, "mango", MANGO_SAPLING, food(6, 0.4F, null));
        // Peeled and gone in half the time.
        seed(items, "banana", BANANA_SAPLING, food(4, 0.4F, null).fast());
        items.put("papaya", AgarthaItems.ITEMS.registerItem("papaya", p -> new Papaya(PAPAYA_SAPLING.get(), p.food(food(5, 0.3F, null).build()))));
        seed(items, "pineapple", PINEAPPLE_PLANT, food(4, 0.3F, null));
        seed(items, "dragonfruit", DRAGONFRUIT_CACTUS, food(4, 0.3F, null, new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200)));
        seed(items, "passionfruit", PASSIONFRUIT_VINE, food(3, 0.3F, null, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300)));
        ITEMS = Collections.unmodifiableMap(items);
        for (var block : new DeferredBlock<?>[] {MANGO_LEAVES, BANANA_STEM, BANANA_CROWN, PAPAYA_STEM, PAPAYA_CROWN})
            AgarthaBlocks.ITEMS.registerSimpleBlockItem(block);
    }

    private AgarthaFruits() {
    }

    /** Loads the class, so that everything in it is registered. */
    public static void init() {
    }

    private static DeferredBlock<FruitSaplingBlock> sapling(String fruit) {
        return AgarthaBlocks.BLOCKS.registerBlock(fruit + "_sapling", p -> new FruitSaplingBlock(fruit, p),
                () -> BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_SAPLING));
    }

    private static <T extends FruitBlock> DeferredBlock<T> fruit(String name, Function<BlockBehaviour.Properties, T> block) {
        return AgarthaBlocks.BLOCKS.registerBlock(name, block, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak()
                .randomTicks().sound(SoundType.SWEET_BERRY_BUSH).pushReaction(PushReaction.DESTROY));
    }

    private static DeferredBlock<FruitStemBlock> stem(String name, int width) {
        return AgarthaBlocks.BLOCKS.registerBlock(name, p -> new FruitStemBlock(width, p), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
                .strength(1.0F).sound(SoundType.STEM).noOcclusion().ignitedByLava());
    }

    private static DeferredBlock<FruitCrownBlock> crown(String name, String fruit, String bearing, int most, int reach) {
        return AgarthaBlocks.BLOCKS.registerBlock(name, p -> new FruitCrownBlock(fruit, bearing, most, reach, p),
                BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().strength(0.2F).randomTicks().sound(SoundType.AZALEA_LEAVES)
                        .ignitedByLava().pushReaction(PushReaction.DESTROY));
    }

    private static void seed(Map<String, DeferredItem<? extends Item>> all, String name, DeferredBlock<? extends Block> plant,
            FoodProperties.Builder food) {
        all.put(name, AgarthaItems.ITEMS.registerItem(name, p -> new ItemNameBlockItem(plant.get(), p.food(food.build()))));
    }

    private static DeferredItem<Item> dish(String name, int nutrition, float saturation) {
        return AgarthaItems.ITEMS.registerItem(name, p -> new Item(p.food(food(nutrition, saturation, null).build())));
    }

    private static FoodProperties.Builder food(int nutrition, float saturation, @Nullable ItemLike shell, MobEffectInstance... effects) {
        var food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
        for (MobEffectInstance effect : effects) food.effect(() -> new MobEffectInstance(effect), 1F);
        return shell == null ? food : food.usingConvertsTo(shell);
    }

    /** Eaten against poison. */
    private static final class Papaya extends ItemNameBlockItem {
        Papaya(Block plant, Properties properties) {
            super(plant, properties);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
            if (!level.isClientSide()) eater.removeEffect(MobEffects.POISON);
            return super.finishUsingItem(stack, level, eater);
        }
    }

    private static final class Drink extends Item {
        Drink(Properties properties) {
            super(properties);
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override
        public SoundEvent getEatingSound() {
            return SoundEvents.GENERIC_DRINK;
        }
    }
}
