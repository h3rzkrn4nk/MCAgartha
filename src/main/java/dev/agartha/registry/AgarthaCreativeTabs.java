package dev.agartha.registry;

import dev.agartha.Agartha;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AgarthaCreativeTabs {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Agartha.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Agartha.MOD_ID);
    private static final DeferredItem<Item> ICON = ITEMS.registerSimpleItem("agartha_icon");
    /** Shows the advancements' own pictures, by custom model data (tools/port_to_1_21_1.py): 1.21.1 can't give another item a model. */
    private static final DeferredItem<Item> ADVANCEMENT_ICON = ITEMS.registerSimpleItem("advancement_icon");

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> AGARTHA_TAB =
            TABS.register("agartha", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.agartha"))
            .icon(() -> new ItemStack(ICON.get()))
            .displayItems((parameters, output) -> {
                AgarthaBlocks.ITEMS.getEntries().forEach(item -> output.accept(item.get()));
                AgarthaItems.ITEMS.getEntries().forEach(item -> output.accept(item.get()));
                // A Relic Tablet for each glyph no shrine teaches (relics, Leyline, the faction glyphs).
                parameters.holders().lookup(dev.agartha.vril.VrilRegistries.GLYPH).ifPresent(glyphs ->
                        glyphs.listElements()
                                .filter(h -> h.value().learnedFrom() != dev.agartha.vril.Glyph.Source.SHRINE
                                        && h.value().learnedFrom() != dev.agartha.vril.Glyph.Source.AWAKENING)
                                .map(h -> h.key().location())
                                .sorted()
                                .forEach(id -> output.accept(dev.agartha.vril.RelicTabletItem.of(AgarthaMagic.RELIC_TABLET.get(), id))));
                // A Rite Scroll for each ritual.
                parameters.holders().lookup(dev.agartha.vril.VrilRegistries.RITUAL).ifPresent(rituals ->
                        rituals.listElements().map(h -> h.key().location()).sorted()
                                .forEach(id -> output.accept(dev.agartha.item.RiteScrollItem.of(AgarthaEntities.RITE_SCROLL.get(), id))));
            })
            .build());

    private AgarthaCreativeTabs() {
    }

    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
