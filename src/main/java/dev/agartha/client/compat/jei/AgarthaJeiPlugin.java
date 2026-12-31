package dev.agartha.client.compat.jei;

import dev.agartha.Agartha;
import dev.agartha.client.SyncedMilling;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaFruits;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaMills;
import dev.agartha.vril.RitualKnowledge;
import dev.agartha.vril.VrilRegistries;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

/**
 * JEI pages for the mill and for rituals. Only JEI loads this class, so nothing else may refer to it.
 *
 * <p>Like the journal, JEI shows only the rites the player has learned. The page of a rite appears as soon as it is learned.
 */
@JeiPlugin
public final class AgarthaJeiPlugin implements IModPlugin {
    private static boolean listening;
    private static @Nullable IJeiRuntime runtime;
    private static List<RitualCategory.Rite> rites = List.of();
    /** The rites JEI shows now; null until its pages have been sorted out for the first time. */
    private static @Nullable Set<Identifier> shown;

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new MillingCategory(gui), new RitualCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(MillingCategory.type(), SyncedMilling.recipes());
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        rites = connection == null ? List.of() : connection.registryAccess().lookup(VrilRegistries.RITUAL).stream()
                .flatMap(registry -> registry.listElements())
                .map(rite -> new RitualCategory.Rite(rite.key().identifier(), rite.value()))
                .sorted(Comparator.comparing(rite -> rite.id().toString())).toList();
        registration.addRecipes(RitualCategory.TYPE, rites);
        registration.addIngredientInfo(AgarthaBlocks.BLASTPOD_SEEDS.get(), Component.translatable("jei.agartha.info.blastpod"));
        AgarthaFruits.ITEMS.forEach((name, fruit) -> registration.addIngredientInfo(fruit.get(), Component.translatable("jei.agartha.info." + name)));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(MillingCategory.type(), AgarthaMills.MILL_GRINDSTONE.get());
        registration.addCraftingStation(RitualCategory.TYPE, AgarthaMagic.OFFERING_BOWL.get());
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime available) {
        runtime = available;
        shown = null;
        showLearnedRites();
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> showLearnedRites());
        }
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        shown = null;
    }

    /** Shows the pages of the rites the player knows and hides the rest. Does nothing while neither has changed. */
    private static void showLearnedRites() {
        var player = Minecraft.getInstance().player;
        if (runtime == null || player == null) return;
        Set<Identifier> known = Stream.concat(RitualKnowledge.STARTERS.stream(), player.getData(RitualKnowledge.KNOWN).stream())
                .collect(Collectors.toUnmodifiableSet());
        if (known.equals(shown)) return;
        Set<Identifier> before = shown;
        shown = known;
        // JEI starts with every page showing.
        List<RitualCategory.Rite> hide = rites.stream()
                .filter(rite -> !known.contains(rite.id()) && (before == null || before.contains(rite.id()))).toList();
        List<RitualCategory.Rite> show = before == null ? List.of() : rites.stream()
                .filter(rite -> known.contains(rite.id()) && !before.contains(rite.id())).toList();
        if (!hide.isEmpty()) runtime.getRecipeManager().hideRecipes(RitualCategory.TYPE, hide);
        if (!show.isEmpty()) runtime.getRecipeManager().unhideRecipes(RitualCategory.TYPE, show);
    }
}
