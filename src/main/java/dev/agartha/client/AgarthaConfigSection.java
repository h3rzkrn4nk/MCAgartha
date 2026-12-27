package dev.agartha.client;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.ConfigurationSectionScreen;
import net.neoforged.neoforge.common.ModConfigSpec.ValueSpec;

final class AgarthaConfigSection extends ConfigurationSectionScreen {
    AgarthaConfigSection(Screen parent, ModConfig.Type type, ModConfig config, Component title) {
        super(parent, type, config, title);
    }

    private AgarthaConfigSection(AgarthaConfigSection parent, String key, UnmodifiableConfig specs, UnmodifiableConfig values) {
        super(parent.context, parent, specs.valueMap(), key, values.entrySet(), Component.translatable(parent.getTranslationKey(key)));
    }

    @Override
    protected Element createSection(String key, UnmodifiableConfig specs, UnmodifiableConfig values) {
        // NeoForge opens nested sections from this cache, otherwise using its default editor.
        if ("effects".equals(key)) {
            sectionCache.computeIfAbsent(key, k -> new AgarthaConfigSection(this, k, specs, values));
        }
        return super.createSection(key, specs, values);
    }

    @Override
    protected Element createDoubleValue(String key, ValueSpec spec, Supplier<Double> source, Consumer<Double> target) {
        if (!"hollow_curvature".equals(key)) return super.createDoubleValue(key, spec, source, target);
        Element field = createNumberBox(key, spec, source, target, null,
                text -> Double.parseDouble(text.replace(',', '.')), 0.0);
        // Let players append ".2" directly to the default 1 without a second decimal point.
        if (field.widget() instanceof EditBox box && box.getValue().endsWith(".0")) {
            box.setValue(Integer.toString(source.get().intValue()));
        }
        return field;
    }

    @Override
    protected boolean isPartialNumber(String value, boolean allowNegative) {
        return value.equals(".") || value.equals(",") || super.isPartialNumber(value, allowNegative);
    }
}
