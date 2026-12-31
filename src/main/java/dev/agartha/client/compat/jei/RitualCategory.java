package dev.agartha.client.compat.jei;

import dev.agartha.Agartha;
import dev.agartha.client.quest.RitualGuide;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.Ritual;
import dev.agartha.vril.RitualKnowledge;
import dev.agartha.vril.VrilPath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.StreamSupport;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

/** A ritual: what goes into the Offering Bowl, what stands around it and on what the bowl stands. */
final class RitualCategory extends AbstractRecipeCategory<RitualCategory.Rite> {
    record Rite(ResourceLocation id, Ritual ritual) {}

    static final RecipeType<Rite> TYPE = RecipeType.create(Agartha.MOD_ID, "ritual", Rite.class);
    private static final int WIDTH = 174, HEIGHT = 122, LINE = 10, SLOT = 20;
    private static final int OFFERING_Y = 23, CIRCLE_Y = 53, NOTES_Y = 73, RIGHT_X = 114;
    private static final int INK = 0xFF404040;

    RitualCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("jei.agartha.ritual"), gui.createDrawableItemLike(AgarthaMagic.OFFERING_BOWL.get()),
                WIDTH, HEIGHT);
    }

    @Override
    public ResourceLocation getRegistryName(Rite rite) {
        return rite.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Rite rite, IFocusGroup focuses) {
        Ritual ritual = rite.ritual();
        Ritual.Extra extra = ritual.extra();
        int x = 1;
        if (ritual.offering().isPresent()) x = offering(builder, x, ritual.offering().get(), extra.offeringCount());
        for (Ritual.Part part : extra.offeringAll()) x = offering(builder, x, part.item(), part.count());

        x = 1;
        x = circle(builder, x, tagged(ItemTags.CANDLES, ritual.candles()), "screen.agartha.ritual_guide.lit_candle");
        x = circle(builder, x, tagged(ItemTags.CANDLES, extra.candlesUnlit()), "screen.agartha.ritual_guide.unlit_candle");
        x = circle(builder, x, ritual.crystals() == 0 ? List.of()
                : List.of(new ItemStack(AgarthaBlocks.VRIL_CRYSTAL.get(), ritual.crystals())), "screen.agartha.ritual_guide.charged_crystal");
        x = circle(builder, x, extra.lanterns() == 0 ? List.of()
                : List.of(new ItemStack(Items.LANTERN, extra.lanterns()), new ItemStack(Items.SOUL_LANTERN, extra.lanterns())), "screen.agartha.ritual_guide.lantern");
        for (Ritual.BlockPart part : extra.extraBlocks()) {
            x = circle(builder, x, part.block().stream().map(Holder::value)
                    .map(block -> new ItemStack(block, part.count())).filter(stack -> !stack.isEmpty()).toList(), null);
        }

        ItemLike shrine = shrine(extra.focus());
        if (shrine != null) {
            builder.addSlot(RecipeIngredientRole.CATALYST, RIGHT_X, OFFERING_Y).setStandardSlotBackground().addItemStack(new ItemStack(shrine))
                    .addRichTooltipCallback((slot, tooltip) -> tooltip.add(RitualGuide.placement(ritual)));
        }
        if (ritual.result() == Ritual.Result.MAKE_SIGIL) {
            builder.addOutputSlot(RIGHT_X, CIRCLE_Y - 4).setOutputSlotBackground().addItemStack(new ItemStack(AgarthaBlocks.TURNING_SIGIL.get()));
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Rite rite, IFocusGroup focuses) {
        text(builder, RitualKnowledge.name(rite.id()), 0, 1, WIDTH);
        text(builder, Component.translatable("screen.agartha.ritual_guide.offering"), 0, OFFERING_Y - 11, RIGHT_X - 2);
        text(builder, Component.translatable("screen.agartha.ritual_guide.circle"), 0, CIRCLE_Y - 11, RIGHT_X - 2);
        int y = NOTES_Y;
        for (Component note : notes(rite.ritual())) {
            text(builder, note, 0, y, WIDTH);
            y += LINE;
        }
    }

    /** Where the bowl stands, what the rite costs and what else it asks for. At most five lines. */
    static List<Component> notes(Ritual ritual) {
        Ritual.Extra extra = ritual.extra();
        List<Component> notes = new ArrayList<>();
        notes.add(RitualGuide.placement(ritual));
        int seconds = Math.round(ritual.duration() / 20F);
        notes.add(extra.healthCost() > 0
                ? Component.translatable("jei.agartha.ritual.cost_blood", number(ritual.vrilCost()), number(extra.healthCost() / 2), seconds)
                : Component.translatable("jei.agartha.ritual.cost", number(ritual.vrilCost()), seconds));
        extra.requires().filter(needs -> needs.path() != VrilPath.NONE).ifPresent(needs ->
                notes.add(Component.translatable("jei.agartha.ritual.path",
                        Component.translatable("screen.agartha.wayshrine.path." + needs.path().getSerializedName()), Math.max(1, needs.tier()))));
        if (ritual.minLeyline() > 0) {
            notes.add(Component.translatable("jei.agartha.ritual.field", Math.round(ritual.minLeyline() * 100)));
        }
        if (extra.minCorruptionField() > 0) notes.add(Component.translatable("jei.agartha.ritual.corrupted_ground"));
        if (extra.travel() > 0) notes.add(Component.translatable("jei.agartha.ritual.travel", number(extra.travel())));
        if (extra.openSky()) notes.add(Component.translatable("jei.agartha.ritual.open_sky"));
        if (extra.aligned()) notes.add(Component.translatable("jei.agartha.ritual.aligned"));
        extra.cooldown().ifPresent(rest ->
                notes.add(Component.translatable("jei.agartha.ritual.cooldown", Math.max(1, Math.round(rest.ticks() / 1200F)))));
        return notes;
    }

    private static String number(float value) {
        return value == Math.round(value) ? Integer.toString(Math.round(value)) : Float.toString(value);
    }

    private static void text(IRecipeExtrasBuilder builder, Component text, int x, int y, int width) {
        builder.addText(text, width, LINE).setPosition(x, y).setColor(INK);
    }

    private static int offering(IRecipeLayoutBuilder builder, int x, Ingredient ingredient, int count) {
        builder.addInputSlot(x, OFFERING_Y).setStandardSlotBackground()
                .addItemStacks(Arrays.stream(ingredient.getItems()).map(stack -> stack.copyWithCount(count)).toList());
        return x + SLOT;
    }

    /** One kind of thing in the circle. {@code state} is the key of the line that says in what state, or null. */
    private static int circle(IRecipeLayoutBuilder builder, int x, List<ItemStack> stacks, @Nullable String state) {
        if (stacks.isEmpty()) return x;
        var slot = builder.addInputSlot(x, CIRCLE_Y).setStandardSlotBackground().addItemStacks(stacks);
        if (state != null) slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable(state)));
        return x + SLOT;
    }

    private static List<ItemStack> tagged(TagKey<Item> tag, int count) {
        return count == 0 ? List.of() : StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag).spliterator(), false)
                .map(item -> new ItemStack(item, count)).toList();
    }

    private static @Nullable ItemLike shrine(Ritual.Focus focus) {
        return switch (focus) {
            case WAYSHRINE_DORMANT, WAYSHRINE_LIT -> AgarthaMagic.WAYSHRINE.get();
            case WAYSHRINE_EXHAUSTED -> AgarthaMagic.EXHAUSTED_WAYSHRINE.get();
            case ALTAR_DORMANT, ALTAR_LIT -> AgarthaMagic.HOLLOW_ALTAR.get();
            case WAYSTONE_DORMANT, WAYSTONE_LIT -> AgarthaMagic.WAYSTONE.get();
            case LENS_DORMANT, LENS_LIT -> AgarthaMagic.STAR_LENS.get();
            case ANY, NEAR_MAW, NODE -> null;
        };
    }
}
