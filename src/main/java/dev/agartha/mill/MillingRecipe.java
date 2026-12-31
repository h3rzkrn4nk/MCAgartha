package dev.agartha.mill;

import dev.agartha.registry.AgarthaMills;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** What a {@link MillGrindstoneBlock} makes of one item: {@code agartha:milling}. */
public final class MillingRecipe extends SingleItemRecipe {
    public MillingRecipe(String group, Ingredient ingredient, ItemStack result) {
        super(AgarthaMills.MILLING.get(), AgarthaMills.MILLING_SERIALIZER.get(), group, ingredient, result);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    /** Open to the recipe viewer. */
    public net.minecraft.world.item.crafting.Ingredient input() {
        return ingredient;
    }

    public net.minecraft.world.item.ItemStack result() {
        return result;
    }

    /** The recipe book has no page for the mill. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    public static final class Serializer extends SingleItemRecipe.Serializer<MillingRecipe> {
        public Serializer() {
            super(MillingRecipe::new);
        }
    }
}
