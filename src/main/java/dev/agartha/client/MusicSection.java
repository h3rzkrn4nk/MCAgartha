package dev.agartha.client;

import dev.agartha.config.AgarthaConfig;
import dev.agartha.config.MusicSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.ConfigurationSectionScreen;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.UndoManager;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;

/** A page of the music settings: quick switches for many pieces at once, then a checkbox for each piece. */
class MusicSection extends AgarthaConfigSection {
    /** Room for a title beside its box. Longer ones go on in a second line instead of running under the scroll bar. */
    private static final int TITLE_WIDTH = 134;
    private static final int GRAY = 0x808080;
    private final MusicSettings.Page page;
    private final Map<String, Button> switches = new HashMap<>();
    private final Map<BooleanValue, Checkbox> boxes = new HashMap<>();

    MusicSection(AgarthaConfigSection parent, String name, List<? extends ConfigValue<?>> settings, MusicSettings.Page page) {
        super(parent, name, settings);
        this.page = page;
    }

    @Override
    protected ConfigurationSectionScreen rebuild() {
        if (list == null) return this;
        list.children().clear();
        switches.clear();
        boxes.clear();
        int width = page.switches().size() == 1 ? ConfigurationScreen.BIG_BUTTON_WIDTH : Button.DEFAULT_WIDTH;
        page.switches().forEach((name, pieces) -> {
            var button = Button.builder(label(name),
                            // Turns off whatever still plays; turns everything on once nothing does.
                            pressed -> set(pieces, pieces.stream().noneMatch(BooleanValue::get)))
                    .tooltip(Tooltip.create(Component.translatable(KEY + (counts(name) ? name + ".tooltip" : "music_kept_off")))).width(width).build();
            button.active = counts(name);
            switches.put(name, button);
        });
        list.addSmall(page.switches().keySet().stream().<AbstractWidget>map(switches::get).toList());
        page.groups().forEach((name, pieces) -> {
            var byArtist = new LinkedHashMap<Component, List<AbstractWidget>>();
            for (var piece : pieces) {
                String title = getTranslationComponent(piece.getPath().getLast()).getString();
                // Minecraft's titles begin with the artist, who gets a heading instead.
                int dash = name.equals("music_vanilla") ? title.indexOf(" - ") : -1;
                Component heading = Component.translatable(KEY + name);
                if (dash >= 0) heading = Component.translatable(KEY + "music_by", heading, title.substring(0, dash));
                var box = box(piece, dash < 0 ? title : title.substring(dash + 3), counts(name));
                boxes.put(piece, box);
                byArtist.computeIfAbsent(heading, artist -> new ArrayList<>()).add(box);
            }
            byArtist.forEach((heading, row) -> {
                list.addSmall(new StringWidget(ConfigurationScreen.BIG_BUTTON_WIDTH, Button.DEFAULT_HEIGHT, heading, font).alignLeft(), null);
                list.addSmall(row);
            });
        });
        if (undoButton == null) {
            createUndoButton();
            createResetButton();
        }
        return this;
    }

    /** Whether the settings on the music page leave a switch or a group of pieces any say. */
    private static boolean counts(String name) {
        return switch (name) {
            case "agartha_music", "vanilla_music" -> true;
            case "music_agartha" -> MusicSettings.agarthaPlays();
            case "music_vanilla" -> MusicSettings.vanillaPlays();
            default -> AgarthaConfig.AGARTHA_MUSIC.get();
        };
    }

    private Checkbox box(BooleanValue piece, String title, boolean counts) {
        var text = Component.literal(title);
        var box = Checkbox.builder(counts ? text : text.withColor(GRAY), font).maxWidth(TITLE_WIDTH).selected(piece.get())
                .onValueChange((changed, on) -> {
                    if (piece.get() != on) set(List.of(piece), on);
                }).build();
        box.active = counts;
        return box;
    }

    /** The name of a quick switch, and ON, OFF or how many of its pieces are on. */
    private Component label(String name) {
        var pieces = page.switches().get(name);
        long on = counts(name) ? pieces.stream().filter(BooleanValue::get).count() : 0;
        return CommonComponents.optionNameValue(Component.translatable(KEY + name), on > 0 && on < pieces.size()
                ? Component.translatable(KEY + "music_some", on, pieces.size()) : on > 0 ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    /** Turns pieces on or off in one step, which Undo takes back as one. */
    private void set(List<BooleanValue> pieces, boolean on) {
        undoManager.add(pieces.stream().filter(piece -> piece.get() != on).<UndoManager.Step<?>>map(piece -> {
            Consumer<Boolean> set = value -> {
                piece.set(value);
                onChanged(piece.getPath().getLast());
            };
            return undoManager.step(set, on, set, !on);
        }).toList());
    }

    /** One change can show in several places: a quick switch turns its checkboxes, and a checkbox counts in its switch. */
    @Override
    protected void onChanged(String key) {
        super.onChanged(key);
        boxes.forEach((piece, box) -> {
            if (box.selected() != piece.get()) box.onPress();
        });
        switches.forEach((name, button) -> button.setMessage(label(name)));
    }
}
