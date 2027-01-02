package dev.agartha.client;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.InMemoryFormat;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import dev.agartha.config.AgarthaConfig;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.ConfigurationSectionScreen;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.ValueSpec;

/**
 * The settings screens. The client settings open as a menu of categories, and each page shows its settings wherever the
 * file keeps them. The server settings keep NeoForge's sections.
 */
class AgarthaConfigSection extends ConfigurationSectionScreen {
    static final String KEY = "agartha.configuration.";
    private AbstractWidget curvatureSlider;
    /** The pages a menu opens, by the end of their translation key. A page of settings has none. */
    final Map<String, Supplier<AgarthaConfigSection>> pages = new LinkedHashMap<>();

    /** The first page of a config file. */
    AgarthaConfigSection(Screen parent, ModConfig.Type type, ModConfig config, Component title) {
        super(parent, type, config, title);
        if (type != ModConfig.Type.CLIENT) return;
        AgarthaConfig.CATEGORIES.forEach((name, settings) -> pages.put(name,
                () -> name.equals("music") ? new MusicMenu(this, settings) : new AgarthaConfigSection(this, name, settings)));
    }

    /** A page with some of the settings. */
    AgarthaConfigSection(AgarthaConfigSection parent, String name, List<? extends ConfigValue<?>> settings) {
        super(parent.context, parent, specs(settings), name, entries(settings), Component.translatable(KEY + name));
    }

    private static Map<String, Object> specs(List<? extends ConfigValue<?>> settings) {
        var specs = new LinkedHashMap<String, Object>();
        for (var setting : settings) specs.put(setting.getPath().getLast(), setting.getSpec());
        return specs;
    }

    private static Set<? extends UnmodifiableConfig.Entry> entries(List<? extends ConfigValue<?>> settings) {
        Config entries = Config.of(LinkedHashMap::new, InMemoryFormat.withUniversalSupport());
        for (var setting : settings) entries.set(setting.getPath().getLast(), setting);
        return entries.entrySet();
    }

    @Override
    protected ConfigurationSectionScreen rebuild() {
        if (pages.isEmpty() || list == null) return super.rebuild();
        list.children().clear();
        pageButtons(ConfigurationScreen.BIG_BUTTON_WIDTH).forEach(button -> list.addSmall(button, null));
        return this;
    }

    final List<AbstractWidget> pageButtons(int width) {
        return pages.keySet().stream().<AbstractWidget>map(name -> Button.builder(
                        Component.translatable("neoforge.configuration.uitext.section", Component.translatable(KEY + name)), button -> open(name))
                .tooltip(Tooltip.create(Component.translatable(KEY + name + ".tooltip"))).width(width).build()).toList();
    }

    void open(String name) {
        var page = (AgarthaConfigSection) sectionCache.computeIfAbsent(name, key -> pages.get(name).get());
        // One opened before may show settings that other pages have changed since.
        page.rebuild();
        minecraft.setScreen(page);
    }

    @Override
    protected Element createDoubleValue(String key, ValueSpec spec, Supplier<Double> source, Consumer<Double> target) {
        if (!"hollow_curvature".equals(key)) return super.createDoubleValue(key, spec, source, target);
        // Use hundredths for keyboard steps and apply once the drag settles.
        var slider = new OptionInstance<>(getTranslationKey(key), getTooltip(key, spec.getRange()),
                (name, steps) -> Component.literal(Double.toString(steps / 100.0)),
                new OptionInstance.IntRange(0, 200, false), (int) Math.round(source.get() * 100), steps -> {
                    double before = source.get();
                    double value = steps / 100.0;
                    if (value == before) return;
                    Consumer<Double> set = changed -> {
                        target.accept(changed);
                        onChanged(key);
                    };
                    undoManager.add(set, value, set, before);
                });
        curvatureSlider = slider.createButton(options);
        return new Element(getTranslationComponent(key), getTooltipComponent(key, null), curvatureSlider);
    }

    @Override
    public void onClose() {
        if (curvatureSlider instanceof OptionInstance.OptionInstanceSliderButton<?> slider) slider.applyUnsavedValue();
        super.onClose();
    }

    @Override
    protected boolean isPartialNumber(String value, boolean allowNegative) {
        return value.equals(".") || value.equals(",") || super.isPartialNumber(value, allowNegative);
    }
}
