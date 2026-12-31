package dev.agartha.client.quest;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.vril.Ritual;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilRegistries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Ingredient lists for the journal, built from the world's synced ritual registry. */
public final class RitualGuide {
    private static final String KEY = "screen.agartha.ritual_guide";

    record Recipe(Component title, List<Line> lines, boolean known) {}
    record Line(Component text, ItemStack icon, boolean muted) {}
    private record Material(Component name, ItemStack icon) {}

    private RitualGuide() {}

    /**
     * Every ritual, learned ones written out in full (alphabetically), then the unknown ones as
     * "Unknown rite" with a vague word on where it is kept.
     */
    static List<Recipe> recipes(RegistryAccess registries, java.util.Collection<ResourceLocation> known) {
        return registries.lookup(VrilRegistries.RITUAL).stream().flatMap(registry -> registry.listElements())
                .map(ritual -> {
                    ResourceLocation id = ritual.key().location();
                    String key = id.toLanguageKey("ritual");
                    if (!known.contains(id)) {
                        String learn = key + ".learn";
                        List<Line> lines = new ArrayList<>();
                        lines.add(note("unknown"));
                        if (I18n.exists(learn)) {
                            lines.add(new Line(Component.translatable(learn).withStyle(ChatFormatting.ITALIC), ItemStack.EMPTY, true));
                        }
                        return new Recipe(Component.translatable(KEY + ".unknown_title"), List.copyOf(lines), false);
                    }
                    Component title = I18n.exists(key) ? Component.translatable(key) : Component.literal(id.toString());
                    return new Recipe(title, ingredients(ritual.value()), true);
                })
                .sorted(Comparator.comparing((Recipe recipe) -> !recipe.known())
                        .thenComparing(recipe -> recipe.title().getString(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static List<Line> ingredients(Ritual ritual) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(placement(ritual).copy().withStyle(ChatFormatting.ITALIC), ItemStack.EMPTY, true));
        lines.add(section("offering"));
        ritual.offering().ifPresent(ingredient -> itemChoices(lines, ritual.extra().offeringCount(), ingredient));
        for (Ritual.Part part : ritual.extra().offeringAll()) itemChoices(lines, part.count(), part.item());
        if (ritual.offering().isEmpty() && ritual.extra().offeringAll().isEmpty()) lines.add(note("none"));

        lines.add(section("circle"));
        circleItem(lines, ritual.candles(), "lit_candle", new ItemStack(Items.CANDLE));
        circleItem(lines, ritual.extra().candlesUnlit(), "unlit_candle", new ItemStack(Items.CANDLE));
        circleItem(lines, ritual.crystals(), "charged_crystal", new ItemStack(AgarthaBlocks.VRIL_CRYSTAL.get()));
        circleItem(lines, ritual.extra().lanterns(), "lantern", new ItemStack(Items.LANTERN));
        for (Ritual.BlockPart part : ritual.extra().extraBlocks()) {
            choices(lines, part.count(), part.block().stream().map(Holder::value)
                    .map(block -> new Material(block.getName(), new ItemStack(block))).toList());
        }
        if (ritual.candles() == 0 && ritual.extra().candlesUnlit() == 0 && ritual.crystals() == 0
                && ritual.extra().lanterns() == 0 && ritual.extra().extraBlocks().isEmpty()) lines.add(note("none"));
        return List.copyOf(lines);
    }

    /** Where the bowl must stand. */
    public static Component placement(Ritual ritual) {
        Ritual.Focus focus = ritual.extra().focus();
        String key = KEY + ".focus." + focus.getSerializedName();
        return switch (focus) {
            case NEAR_MAW -> Component.translatable(key, VrilBalance.RETURN_MAW_RANGE);
            case NODE -> Component.translatable(key, VrilBalance.SIGIL_NODE_RANGE);
            default -> Component.translatable(key);
        };
    }

    private static Line section(String key) {
        return new Line(Component.translatable(KEY + "." + key).withStyle(ChatFormatting.BOLD), ItemStack.EMPTY, false);
    }

    private static Line note(String key) {
        return new Line(Component.translatable(KEY + "." + key), ItemStack.EMPTY, true);
    }

    private static void circleItem(List<Line> lines, int count, String key, ItemStack icon) {
        if (count > 0) lines.add(new Line(amount(count, Component.translatable(KEY + "." + key)), icon, false));
    }

    private static void itemChoices(List<Line> lines, int count, Ingredient ingredient) {
        choices(lines, count, java.util.Arrays.stream(ingredient.getItems())
                .map(item -> new Material(item.getHoverName(), item)).toList());
    }

    private static void choices(List<Line> lines, int count, List<Material> options) {
        if (options.isEmpty()) {
            lines.add(note("unavailable"));
            return;
        }
        if (options.size() == 1) {
            Material option = options.getFirst();
            lines.add(new Line(amount(count, option.name()), option.icon(), false));
            return;
        }
        lines.add(new Line(Component.translatable(KEY + ".alternatives", count), ItemStack.EMPTY, true));
        for (Material option : options) lines.add(new Line(option.name(), option.icon(), false));
    }

    private static Component amount(int count, Component name) {
        return Component.translatable(KEY + ".amount", count, name);
    }
}
