package dev.agartha.quest;

import dev.agartha.vril.Spells;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/**
 * The quest pages of a conversation. Every NPC with something to offer or take gets one extra
 * choice; behind it are pages built from the quest data, so no dialogue tree names a quest.
 * A page is addressed by a string: {@code list}, {@code list:5}, {@code offer|id}, {@code turn|id}.
 */
public final class QuestDialogue {
    private static final int PER_PAGE = 4;

    private QuestDialogue() {
    }

    /** One page: what the NPC says, and each choice with what picking it does. */
    public record Page(Component text, List<Component> choices, List<String> actions) {
    }

    /** What a choice leads to: another page, the NPC's own dialogue ({@code back}) or goodbye. */
    public static final String BACK = "back", CLOSE = "close";

    private static List<ResourceLocation> offers(ServerPlayer player, ResourceLocation profile) {
        List<ResourceLocation> out = new ArrayList<>();
        Quests.all(player).entrySet().stream().sorted(java.util.Comparator.comparing(e -> e.getKey().location()))
                .forEach(e -> {
                    ResourceLocation id = e.getKey().location();
                    if (e.getValue().giver().map(profile::equals).orElse(false)
                            && Quests.available(player, id, e.getValue())) {
                        out.add(id);
                    }
                });
        return out;
    }

    /** Active quests whose current step is to talk to, or answer, this NPC. */
    private static List<ResourceLocation> waiting(ServerPlayer player, ResourceLocation profile) {
        return Quests.log(player).active.keySet().stream().filter(id -> Quests.step(player, id)
                .map(s -> (s.type() == QuestDef.Type.TALK || s.type() == QuestDef.Type.CHOOSE) && s.npc().contains(profile))
                .orElse(false)).toList();
    }

    public static boolean hasBusiness(ServerPlayer player, ResourceLocation profile) {
        return Quests.enabled() && (!offers(player, profile).isEmpty() || !waiting(player, profile).isEmpty());
    }

    private static final class Builder {
        final List<Component> choices = new ArrayList<>();
        final List<String> actions = new ArrayList<>();

        void add(Component text, String action) {
            choices.add(text);
            actions.add(action);
        }

        Page say(Component text) {
            return new Page(text, choices, actions);
        }
    }

    private static Component ui(String key, Object... args) {
        return Component.translatable("quest.agartha.ui." + key, args);
    }

    /** The page at {@code address}, after carrying out whatever choosing it does. */
    public static Page open(ServerPlayer player, ResourceLocation profile, String address, boolean female) {
        String[] part = address.split("\\|");
        Builder page = new Builder();
        switch (part[0]) {
            case "offer" -> {
                ResourceLocation id = ResourceLocation.parse(part[1]);
                page.add(ui("accept"), "accept|" + id);
                page.add(ui("later"), "list");
                return page.say(Component.empty().append(Quests.title(id).copy().withStyle(net.minecraft.ChatFormatting.GOLD))
                        .append("\n").append(Quests.text(id, "offer")));
            }
            case "accept" -> {
                ResourceLocation id = ResourceLocation.parse(part[1]);
                var quest = Quests.get(player, id).orElse(null);
                if (quest != null && Quests.available(player, id, quest)) Quests.start(player, id);
                return open(player, profile, "turn|" + id, female);
            }
            case "turn" -> {
                ResourceLocation id = ResourceLocation.parse(part[1]);
                var step = Quests.step(player, id).orElse(null);
                if (step == null || !step.npc().contains(profile)) {
                    // Accepted, or handed in and the next step is elsewhere.
                    var active = Quests.log(player).active.get(id);
                    page.add(ui("back"), "list");
                    page.add(ui("farewell"), CLOSE);
                    return page.say(active == null ? Quests.text(id, "done") : Quests.text(id, "step." + active.step));
                }
                MutableComponent text = Component.empty()
                        .append(Quests.text(id, "step." + Quests.log(player).active.get(id).step));
                if (step.type() == QuestDef.Type.CHOOSE) {
                    for (String option : step.options()) {
                        page.add(Quests.text(id, "option." + option), "choose|" + id + "|" + option);
                    }
                } else if (Quests.has(player, step.items())) {
                    Component response = id.getPath().equals("the_guardians_witness")
                            ? Component.translatable("story.agartha.witness.tell")
                            : ui(step.items().isEmpty() ? "report" : "hand_over");
                    page.add(response, "give|" + id);
                } else {
                    for (var need : step.items()) {
                        text.append("\n").append(ui("needs", need.count(), itemName(need.item()),
                                Math.min(Quests.count(player, need.item()), need.count())));
                    }
                }
                step.hint().ifPresent(hint -> page.add(ui("where"), "where|" + id));
                page.add(ui("not_yet"), "list");
                return page.say(text);
            }
            case "choose" -> {
                ResourceLocation id = ResourceLocation.parse(part[1]);
                var step = Quests.step(player, id).orElse(null);
                if (step != null && step.npc().contains(profile) && step.options().contains(part[2])) {
                    if (part[2].equals("decline")) {
                        Quests.drop(player, id);
                    } else {
                        Quests.log(player).flags.add(id.getPath() + ":" + part[2]);
                        Quests.advance(player, id);
                    }
                }
                page.add(ui("back"), "list");
                page.add(ui("farewell"), CLOSE);
                return page.say(Quests.text(id, "reply." + part[2]));
            }
            case "give" -> {
                ResourceLocation id = ResourceLocation.parse(part[1]);
                var step = Quests.step(player, id).orElse(null);
                if (step != null && step.npc().contains(profile) && Quests.has(player, step.items())) {
                    int index = Quests.log(player).active.get(id).step;
                    Quests.take(player, step.items());
                    // Who was told is remembered ("witness:tolo").
                    Quests.log(player).flags.add(id.getPath() + ":" + profile.getPath());
                    Quests.advance(player, id);
                    Spells.sync(player);
                    // The journal keeps the written account. Let the person present answer in their own voice.
                    Page next = open(player, profile, "turn|" + id, female);
                    String key = "quest.agartha." + id.getPath() + ".talk." + index + "." + profile.getPath();
                    boolean continuing = Quests.log(player).active.containsKey(id);
                    MutableComponent reply = Component.translatableWithFallback(key, continuing ? "" : "%s", next.text());
                    if (continuing) reply.append("\n").append(next.text());
                    return new Page(reply, next.choices(), next.actions());
                }
                return open(player, profile, "turn|" + id, female);
            }
            case "where" -> {
                ResourceLocation id = ResourceLocation.parse(part[1]);
                page.add(ui("back"), "turn|" + id);
                page.add(ui("farewell"), CLOSE);
                return page.say(Quests.step(player, id).flatMap(QuestDef.Step::hint)
                        .map(hint -> (Component) Hints.direction(player, hint, female)).orElse(ui("unknown")));
            }
            default -> {
                int from = part.length > 1 ? Integer.parseInt(part[1]) : 0;
                List<String[]> rows = new ArrayList<>();
                waiting(player, profile).forEach(id -> rows.add(new String[] {"turn", id.toString()}));
                offers(player, profile).forEach(id -> rows.add(new String[] {"offer", id.toString()}));
                if (from >= rows.size()) from = 0;
                for (int i = from; i < Math.min(rows.size(), from + PER_PAGE); i++) {
                    ResourceLocation id = ResourceLocation.parse(rows.get(i)[1]);
                    page.add(ui(rows.get(i)[0], Quests.title(id)), rows.get(i)[0] + "|" + id);
                }
                if (rows.size() > PER_PAGE) page.add(ui("more"), "list|" + (from + PER_PAGE >= rows.size() ? 0 : from + PER_PAGE));
                page.add(ui("back"), BACK);
                return page.say(ui(rows.isEmpty() ? "nothing" : "list"));
            }
        }
    }

    private static Component itemName(String item) {
        if (item.startsWith("#")) return Component.translatable("quest.agartha.ui.tag." + item.substring(1).replace(':', '.'));
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(item)).map(Item::getDefaultInstance)
                .map(stack -> stack.getHoverName()).orElse(Component.literal(item));
    }
}
