package dev.agartha.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * 26.1's crafting_transmute on 1.21.1, which has none: one {@code input} and one
 * {@code material} anywhere in the grid make {@code result}, which takes the input's whole
 * component patch (enchantments, damage, name, trim); the material's are dropped. Used for
 * the winged Vael chestplate (Vael chestplate + elytra).
 */
public final class TransmuteRecipe implements CraftingRecipe {
    private final String group;
    private final CraftingBookCategory category;
    private final Ingredient input;
    private final Ingredient material;
    private final ItemStack result;

    public TransmuteRecipe(String group, CraftingBookCategory category, Ingredient input, Ingredient material, ItemStack result) {
        this.group = group;
        this.category = category;
        this.input = input;
        this.material = material;
        this.result = result;
    }

    public Ingredient input() {
        return input;
    }

    public Ingredient material() {
        return material;
    }

    @Override
    public boolean matches(CraftingInput grid, Level level) {
        if (grid.ingredientCount() != 2) return false;
        boolean hasInput = false, hasMaterial = false;
        for (int i = 0; i < grid.size(); i++) {
            ItemStack stack = grid.getItem(i);
            if (stack.isEmpty()) continue;
            if (!hasInput && input.test(stack)) hasInput = true;
            else if (!hasMaterial && material.test(stack)) hasMaterial = true;
            else return false;
        }
        return hasInput && hasMaterial;
    }

    @Override
    public ItemStack assemble(CraftingInput grid, HolderLookup.Provider registries) {
        for (int i = 0; i < grid.size(); i++) {
            ItemStack stack = grid.getItem(i);
            if (!stack.isEmpty() && input.test(stack)) {
                return stack.transmuteCopy(result.getItem(), result.getCount());
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, input, material);
    }

    @Override
    public String getGroup() {
        return group;
    }

    @Override
    public CraftingBookCategory category() {
        return category;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return AgarthaRecipes.TRANSMUTE.get();
    }

    public static final class Serializer implements RecipeSerializer<TransmuteRecipe> {
        private static final MapCodec<TransmuteRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(r -> r.group),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(r -> r.category),
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                Ingredient.CODEC_NONEMPTY.fieldOf("material").forGetter(r -> r.material),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.result)
        ).apply(i, TransmuteRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, TransmuteRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, r -> r.group,
                ByteBufCodecs.idMapper(i -> CraftingBookCategory.values()[i], CraftingBookCategory::ordinal), r -> r.category,
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.input,
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.material,
                ItemStack.STREAM_CODEC, r -> r.result,
                TransmuteRecipe::new);

        @Override
        public MapCodec<TransmuteRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, TransmuteRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
