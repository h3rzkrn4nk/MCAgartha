package dev.agartha.client;

import dev.agartha.config.AgarthaConfig;
import dev.agartha.config.MusicSettings;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.ConfigurationSectionScreen;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;

/** The music page: the settings that count for every playlist, then a page for each of them, and whether chat names the music. */
final class MusicMenu extends MusicSection {
    private AbstractWidget mix;

    MusicMenu(AgarthaConfigSection parent, List<? extends ConfigValue<?>> settings) {
        super(parent, "music", settings, new MusicSettings.Page(switches(), Map.of()));
        MusicSettings.PAGES.forEach((name, page) ->
                pages.put("music_" + name, () -> new MusicSection(this, "music_" + name, page.settings(), page)));
    }

    private static Map<String, List<BooleanValue>> switches() {
        var switches = new LinkedHashMap<String, List<BooleanValue>>();
        switches.put("agartha_music", List.of(AgarthaConfig.AGARTHA_MUSIC));
        switches.put("vanilla_music", List.of(AgarthaConfig.VANILLA_MUSIC));
        return switches;
    }

    @Override
    protected ConfigurationSectionScreen rebuild() {
        if (list == null) return this;
        super.rebuild();
        mix = slider();
        mix.active = mixes();
        list.addSmall(mix, null);
        list.addSmall(pageButtons(Button.DEFAULT_WIDTH));
        list.addSmall(chatSwitch(), null);
        return this;
    }

    /** With one kind of music turned off there is nothing to mix. */
    private static boolean mixes() {
        return AgarthaConfig.AGARTHA_MUSIC.get() && AgarthaConfig.VANILLA_MUSIC.get();
    }

    private AbstractWidget slider() {
        return new OptionInstance<>(KEY + "vanilla_mix", tooltip("vanilla_mix"),
                (name, percent) -> Component.translatable("options.percent_value", name, percent),
                // Applies once the slider rests, so that Undo takes back a whole drag.
                new OptionInstance.IntRange(0, 100, false), AgarthaConfig.VANILLA_MIX.get(),
                percent -> change(AgarthaConfig.VANILLA_MIX, percent)).createButton(options, 0, 0, ConfigurationScreen.BIG_BUTTON_WIDTH);
    }

    private AbstractWidget chatSwitch() {
        return OptionInstance.createBoolean(KEY + "now_playing_in_chat", tooltip("now_playing_in_chat"), AgarthaConfig.NOW_PLAYING_IN_CHAT.get(),
                on -> change(AgarthaConfig.NOW_PLAYING_IN_CHAT, on)).createButton(options, 0, 0, ConfigurationScreen.BIG_BUTTON_WIDTH);
    }

    private static <T> OptionInstance.TooltipSupplier<T> tooltip(String name) {
        return OptionInstance.cachedConstantTooltip(Component.translatable(KEY + name + ".tooltip"));
    }

    private <T> void change(ConfigValue<T> setting, T value) {
        T before = setting.get();
        if (value.equals(before)) return;
        Consumer<T> set = changed -> {
            setting.set(changed);
            onChanged(setting.getPath().getLast());
        };
        undoManager.add(set, value, set, before);
    }

    @Override
    protected void onChanged(String key) {
        super.onChanged(key);
        mix.active = mixes();
    }

    /** The slider waits a moment before it applies. Don't lose where it was left. */
    private void applyMix() {
        if (mix instanceof OptionInstance.OptionInstanceSliderButton<?> slider) slider.applyUnsavedValue();
    }

    @Override
    void open(String name) {
        applyMix();
        super.open(name);
    }

    @Override
    public void onClose() {
        applyMix();
        super.onClose();
    }
}
