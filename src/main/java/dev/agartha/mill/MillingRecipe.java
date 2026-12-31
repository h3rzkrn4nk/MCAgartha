package dev.agartha.mill;

import com.mojang.serialization.MapCodec;
import dev.agartha.registry.AgarthaMills;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;

/** What a {@link MillGrindstoneBlock} makes of one item: {@code agartha:milling}. */
public final class MillingRecipe extends SingleItemRecipe {
    public static final MapCodec<MillingRecipe> MAP_CODEC = simpleMapCodec(MillingRecipe::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, MillingRecipe> STREAM_CODEC = simpleStreamCodec(MillingRecipe::new);

    public MillingRecipe(Recipe.CommonInfo commonInfo, Ingredient ingredient, ItemStackTemplate result) {
        super(commonInfo, ingredient, result);
    }

    @Override
    public RecipeType<MillingRecipe> getType() {
        return AgarthaMills.MILLING.get();
    }

    @Override
    public RecipeSerializer<MillingRecipe> getSerializer() {
        return AgarthaMills.MILLING_SERIALIZER.get();
    }

    @Override
    public String group() {
        return "";
    }

    /** Open to the recipe viewer. */
    @Override
    public ItemStackTemplate result() {
        return super.result();
    }

    /** The recipe book has no page for the mill. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.STONECUTTER;
    }
}
