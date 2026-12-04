package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/**
 * A dialogue tree (datapack registry {@code agartha:dialogue}, server only; design §15.7). The
 * first {@link Opening} whose conditions hold picks the node a conversation starts at. A node
 * shows its text, runs its actions and offers the choices whose conditions hold; a choice runs
 * its actions, then goes to {@code next} or, without one, ends the conversation.
 *
 * <pre>{@code
 * {
 *   "openings": [ { "when": [ ... ], "node": "greeting" } ],
 *   "nodes": {
 *     "greeting": {
 *       "text": { "translate": "dialogue.agartha.elder_ilsa.greeting" },
 *       "actions": [ { "type": "quest_event", "event": "met_ilsa" } ],
 *       "choices": [ { "text": { ... }, "when": [ ... ], "actions": [ ... ], "next": "task" } ]
 *     }
 *   }
 * }
 * }</pre>
 */
public record Dialogue(List<Opening> openings, Map<String, Node> nodes) {
    public static final Codec<Dialogue> CODEC = RecordCodecBuilder.<Dialogue>create(i -> i.group(
            Opening.CODEC.listOf(1, 32).fieldOf("openings").forGetter(Dialogue::openings),
            Codec.unboundedMap(Codec.STRING, Node.CODEC).fieldOf("nodes").forGetter(Dialogue::nodes)
    ).apply(i, Dialogue::new)).validate(Dialogue::validate);

    /** Every node a dialogue names must exist. */
    private static DataResult<Dialogue> validate(Dialogue dialogue) {
        for (Opening opening : dialogue.openings) {
            if (!dialogue.nodes.containsKey(opening.node)) {
                return DataResult.error(() -> "Opening names a missing node: " + opening.node);
            }
        }
        for (Map.Entry<String, Node> node : dialogue.nodes.entrySet()) {
            for (Choice choice : node.getValue().choices) {
                if (choice.next.isPresent() && !dialogue.nodes.containsKey(choice.next.get())) {
                    return DataResult.error(() -> "Node " + node.getKey() + " has a choice to a missing node: "
                            + choice.next.get());
                }
            }
        }
        return DataResult.success(dialogue);
    }

    public record Opening(List<DialogueCondition> when, String node) {
        public static final Codec<Opening> CODEC = RecordCodecBuilder.create(i -> i.group(
                DialogueCondition.CODEC.listOf().optionalFieldOf("when", List.of()).forGetter(Opening::when),
                Codec.STRING.fieldOf("node").forGetter(Opening::node)
        ).apply(i, Opening::new));
    }

    public record Node(Component text, List<DialogueAction> actions, List<Choice> choices) {
        /** At most this many choices show at once. */
        public static final int MAX_CHOICES = 6;
        public static final Codec<Node> CODEC = RecordCodecBuilder.create(i -> i.group(
                ComponentSerialization.CODEC.fieldOf("text").forGetter(Node::text),
                DialogueAction.CODEC.listOf().optionalFieldOf("actions", List.of()).forGetter(Node::actions),
                Choice.CODEC.listOf(0, 16).optionalFieldOf("choices", List.of()).forGetter(Node::choices)
        ).apply(i, Node::new));
    }

    public record Choice(Component text, List<DialogueCondition> when, List<DialogueAction> actions,
            Optional<String> next) {
        public static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
                ComponentSerialization.CODEC.fieldOf("text").forGetter(Choice::text),
                DialogueCondition.CODEC.listOf().optionalFieldOf("when", List.of()).forGetter(Choice::when),
                DialogueAction.CODEC.listOf().optionalFieldOf("actions", List.of()).forGetter(Choice::actions),
                Codec.STRING.optionalFieldOf("next").forGetter(Choice::next)
        ).apply(i, Choice::new));
    }
}
