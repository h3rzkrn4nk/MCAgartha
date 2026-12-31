package dev.agartha.client.compat.jei;

import dev.agartha.mill.MillGrindstoneBlock;
import dev.agartha.mill.MillingRecipe;
import dev.agartha.registry.AgarthaMills;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

/** What a Mill Grindstone makes: one item in, one stack out. */
final class MillingCategory extends AbstractRecipeCategory<RecipeHolder<MillingRecipe>> {
    private static final int WIDTH = 82, HEIGHT = 26;
    private static RecipeType<RecipeHolder<MillingRecipe>> type;

    MillingCategory(IGuiHelper gui) {
        super(type(), Component.translatable("jei.agartha.milling"), gui.createDrawableItemLike(AgarthaMills.MILL_GRINDSTONE.get()),
                WIDTH, HEIGHT);
    }

    /** Asked for late: the recipe type is registered after this class may have been loaded. */
    static RecipeType<RecipeHolder<MillingRecipe>> type() {
        if (type == null) type = RecipeType.createFromVanilla(AgarthaMills.MILLING.get());
        return type;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MillingRecipe> recipe, IFocusGroup focuses) {
        builder.addInputSlot(1, 5).setStandardSlotBackground().addIngredients(recipe.value().input());
        builder.addOutputSlot(61, 5).setOutputSlotBackground().addItemStack(recipe.value().result());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<MillingRecipe> recipe, IFocusGroup focuses) {
        builder.addAnimatedRecipeArrowWidget(MillGrindstoneBlock.GRIND_TICKS).setPosition(26, 5)
                .setTooltip(Component.translatable("jei.agartha.milling.turning"));
    }
}
