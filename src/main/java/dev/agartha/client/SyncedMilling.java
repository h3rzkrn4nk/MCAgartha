package dev.agartha.client;

import dev.agartha.mill.MillingRecipe;
import dev.agartha.registry.AgarthaMills;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

/** The mill's recipes as the server sent them, for a recipe viewer. Empty on a server without Agartha's sync. */
public final class SyncedMilling {
    private static List<RecipeHolder<MillingRecipe>> recipes = List.of();

    private SyncedMilling() {
    }

    public static List<RecipeHolder<MillingRecipe>> recipes() {
        return recipes;
    }

    static void onRecipes(RecipesReceivedEvent event) {
        if (event.getRecipeTypes().contains(AgarthaMills.MILLING.get())) {
            recipes = List.copyOf(event.getRecipeMap().byType(AgarthaMills.MILLING.get()));
        }
    }

    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        recipes = List.of();
    }
}
