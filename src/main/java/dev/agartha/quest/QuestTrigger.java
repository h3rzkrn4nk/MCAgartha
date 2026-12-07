package dev.agartha.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.predicates.ContextAwarePredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.predicates.MinMaxBounds;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code agartha:quest}: Agartha's story beats as advancement criteria (design §15.7: quest state
 * lives in advancements). A criterion names an {@code event} and, optionally, the range its
 * {@code value} must fall in, for example {@code "event": "wayshrine_kindled", "value": {"min": 3}}.
 * The events are listed in {@link QuestEvents}.
 */
public final class QuestTrigger extends SimpleCriterionTrigger<QuestTrigger.Instance> {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    /** Fires {@code event} with {@code value} for {@code player}'s matching criteria. */
    public void trigger(ServerPlayer player, String event, int value) {
        trigger(player, instance -> instance.event().equals(event) && instance.value().matches(value));
    }

    public record Instance(Optional<ContextAwarePredicate> player, String event, MinMaxBounds.Ints value)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.fieldOf("event").forGetter(Instance::event),
                MinMaxBounds.Ints.CODEC.optionalFieldOf("value", MinMaxBounds.Ints.ANY).forGetter(Instance::value)
        ).apply(i, Instance::new));
    }
}
