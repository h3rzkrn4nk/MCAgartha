package dev.agartha.recipe;

import dev.agartha.Agartha;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Recipe types the 1.21.1 port adds for 26.1 vanilla recipes 1.21.1 lacks. */
public final class AgarthaRecipes {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Agartha.MOD_ID);

    /** agartha:crafting_transmute, in place of minecraft:crafting_transmute. */
    public static final Supplier<RecipeSerializer<TransmuteRecipe>> TRANSMUTE =
            SERIALIZERS.register("crafting_transmute", TransmuteRecipe.Serializer::new);

    private AgarthaRecipes() {
    }

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }
}
