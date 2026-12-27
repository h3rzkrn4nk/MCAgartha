package dev.agartha.registry;

import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * What a kitchen makes of Agartha's animals and harvests. Recipes, names and icons come from
 * {@code dev/generators/generate_foods.py}.
 */
public final class AgarthaFoods {
    private static final int MINUTE = 1200;

    public static final DeferredItem<Item> RAW_DINOSAUR_MEAT = food("raw_dinosaur_meat", 3, 0.3F, null);
    public static final DeferredItem<Item> COOKED_DINOSAUR_STEAK = food("cooked_dinosaur_steak", 9, 0.8F, null);
    /** Shines on in whoever eats it. */
    public static final DeferredItem<Item> GLOW_JELLY = food("glow_jelly", 2, 0.3F, null,
            new MobEffectInstance(MobEffects.NIGHT_VISION, 2 * MINUTE));
    public static final DeferredItem<Item> LANTERNFRUIT_TART = food("lanternfruit_tart", 7, 0.6F, null);
    /** For the coast: a swimmer's supper. Speed only; breath comes from Tidebreath and the Spirit Skiff. */
    public static final DeferredItem<Item> COCONUT_FISH_STEW = food("coconut_fish_stew", 9, 0.8F, Items.BOWL,
            new MobEffectInstance(MobEffects.DOLPHINS_GRACE, MINUTE));
    /** For the volcanoes. */
    public static final DeferredItem<Item> EMBER_BROTH = food("ember_broth", 8, 0.7F, Items.BOWL,
            new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2 * MINUTE));
    /** For a long road. */
    public static final DeferredItem<Item> WAYFARERS_HOTPOT = food("wayfarers_hotpot", 12, 0.9F, Items.BOWL,
            new MobEffectInstance(MobEffects.SPEED, 3 * MINUTE), new MobEffectInstance(MobEffects.REGENERATION, 200));

    private AgarthaFoods() {
    }

    /** Loads the class, so that its items are registered. */
    public static void init() {
    }

    private static DeferredItem<Item> food(String name, int nutrition, float saturation, Item dish, MobEffectInstance... effects) {
        return AgarthaItems.ITEMS.registerItem(name, properties -> {
            var food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
            Consumable.Builder eaten = Consumables.defaultFood();
            if (effects.length > 0) eaten.onConsume(new ApplyStatusEffectsConsumeEffect(List.of(effects)));
            properties.food(food.build(), eaten.build());
            return new Item(dish == null ? properties : properties.stacksTo(16).usingConvertsTo(dish));
        });
    }
}
