package dev.agartha.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** A player's quests: the active ones and their step, the finished ones and what was chosen. */
public final class QuestLog {
    /** Where one active quest stands. {@code seen} stops the same block or creature counting twice. */
    public static final class Active {
        public int step;
        public int count;
        public final Set<Long> seen = new HashSet<>();

        public Active() {
        }

        private Active(int step, int count, List<Long> seen) {
            this.step = step;
            this.count = count;
            this.seen.addAll(seen);
        }

        static final Codec<Active> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("step").forGetter(a -> a.step),
                Codec.INT.optionalFieldOf("count", 0).forGetter(a -> a.count),
                Codec.LONG.listOf().optionalFieldOf("seen", List.of()).forGetter(a -> new ArrayList<>(a.seen))
        ).apply(i, Active::new));

        public void nextStep() {
            step++;
            count = 0;
            seen.clear();
        }
    }

    /** Quests under way, in the order they started. */
    public final Map<ResourceLocation, Active> active = new LinkedHashMap<>();
    /** Finished quests and the day each was last finished (dailies can be taken again the next). */
    public final Map<ResourceLocation, Long> done = new HashMap<>();
    public final Set<String> flags = new HashSet<>();

    public QuestLog() {
    }

    private QuestLog(Map<ResourceLocation, Active> active, Map<ResourceLocation, Long> done, List<String> flags) {
        this.active.putAll(active);
        this.done.putAll(done);
        this.flags.addAll(flags);
    }

    public static final MapCodec<QuestLog> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Active.CODEC).optionalFieldOf("active", Map.of()).forGetter(l -> l.active),
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).optionalFieldOf("done", Map.of()).forGetter(l -> l.done),
            Codec.STRING.listOf().optionalFieldOf("flags", List.of()).forGetter(l -> new ArrayList<>(l.flags))
    ).apply(i, QuestLog::new));
}
