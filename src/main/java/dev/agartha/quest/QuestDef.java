package dev.agartha.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.npc.DialogueCondition;
import dev.agartha.vril.Faction;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * One quest (datapack registry {@code agartha:quest}, server only; written by
 * {@code dev/generators/generate_quests.py}). A quest with a {@code giver} is offered in that
 * NPC's dialogue; one without starts by itself once its {@code requires} hold. Its steps are done
 * in order, then its rewards are paid. Titles and texts are lang keys under
 * {@code quest.agartha.<id>}.
 *
 * <p>A location ({@code at}, and the target of {@code visit}) is a structure id, a structure tag
 * ({@code #agartha:...}) or a biome ({@code biome:agartha:...}).
 */
public record QuestDef(String chain, Optional<ResourceLocation> giver, List<DialogueCondition> requires, boolean daily,
        String icon, List<Step> steps, Rewards rewards) {
    public static final Codec<QuestDef> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("chain").forGetter(QuestDef::chain),
            ResourceLocation.CODEC.optionalFieldOf("giver").forGetter(QuestDef::giver),
            DialogueCondition.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(QuestDef::requires),
            Codec.BOOL.optionalFieldOf("daily", false).forGetter(QuestDef::daily),
            Codec.STRING.optionalFieldOf("icon", "minecraft:writable_book").forGetter(QuestDef::icon),
            Step.CODEC.listOf(1, 16).fieldOf("steps").forGetter(QuestDef::steps),
            Rewards.CODEC.optionalFieldOf("rewards", Rewards.NONE).forGetter(QuestDef::rewards)
    ).apply(i, QuestDef::new));

    /** Items a step asks for: an item id or {@code #tag}. */
    public record Need(String item, int count) {
        public static final Codec<Need> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("item").forGetter(Need::item),
                Codec.intRange(1, 640).optionalFieldOf("count", 1).forGetter(Need::count)
        ).apply(i, Need::new));
    }

    /** What kind of thing a step is; {@link Quests} says how each is done. */
    public enum Type {
        TALK, CHOOSE, HAVE, VISIT, KILL, USE, INTERACT, EVENT, ADVANCEMENT, TRAVEL, ESCORT, BOSS, DEFEND, VIGIL;

        static final Codec<Type> CODEC = Codec.STRING.xmap(s -> Type.valueOf(s.toUpperCase(java.util.Locale.ROOT)),
                t -> t.name().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * @param target  what the type acts on: an item, entity, block or location, an event name or
     *                an advancement id ({@code #} for tags)
     * @param count   how many times, or blocks travelled, or ticks of vigil
     * @param npc     who the player may talk to (talk and choose)
     * @param items   handed over (talk), or needed in hand and used up (interact)
     * @param at      where the player must be
     * @param near    an entity type that must be close by
     * @param foe     the lang key of a boss's name
     * @param health  a boss's health, or an escort's none
     * @param waves   defend: {@code "entity*count"} per wave
     * @param options choose: the answers
     * @param hint    a location the giver can point to
     */
    public record Step(Type type, String target, int count, List<ResourceLocation> npc, List<Need> items,
            Optional<String> at, boolean night, boolean riding, Optional<String> near, Optional<String> foe,
            float health, List<String> waves, List<String> options, Optional<String> hint) {
        static final Codec<Step> CODEC = RecordCodecBuilder.create(i -> i.group(
                Type.CODEC.fieldOf("type").forGetter(Step::type),
                Codec.STRING.optionalFieldOf("target", "").forGetter(Step::target),
                Codec.intRange(1, 1_000_000).optionalFieldOf("count", 1).forGetter(Step::count),
                ResourceLocation.CODEC.listOf().optionalFieldOf("npc", List.of()).forGetter(Step::npc),
                Need.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Step::items),
                Codec.STRING.optionalFieldOf("at").forGetter(Step::at),
                Codec.BOOL.optionalFieldOf("night", false).forGetter(Step::night),
                Codec.BOOL.optionalFieldOf("riding", false).forGetter(Step::riding),
                Codec.STRING.optionalFieldOf("near").forGetter(Step::near),
                Codec.STRING.optionalFieldOf("foe").forGetter(Step::foe),
                Codec.FLOAT.optionalFieldOf("health", 0F).forGetter(Step::health),
                Codec.STRING.listOf().optionalFieldOf("waves", List.of()).forGetter(Step::waves),
                Codec.STRING.listOf().optionalFieldOf("options", List.of()).forGetter(Step::options),
                Codec.STRING.optionalFieldOf("hint").forGetter(Step::hint)
        ).apply(i, Step::new));
    }

    /**
     * @param flags   remembered on the player for later quests to ask about
     * @param cleanse corruption washed away
     * @param dream   opens the Astral route
     * @param ending  the world's Sun is now {@code mend}, {@code wake} or {@code release}
     */
    public record Rewards(Map<Faction, Integer> standing, List<ItemStack> items, int attunement, int insight,
            List<ResourceLocation> glyphs, List<String> flags, float cleanse, boolean dream, Optional<String> ending) {
        static final Rewards NONE = new Rewards(Map.of(), List.of(), 0, 0, List.of(), List.of(), 0F, false,
                Optional.empty());
        static final Codec<Rewards> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Faction.CODEC, Codec.INT).optionalFieldOf("standing", Map.of()).forGetter(Rewards::standing),
                ItemStack.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Rewards::items),
                Codec.INT.optionalFieldOf("attunement", 0).forGetter(Rewards::attunement),
                Codec.INT.optionalFieldOf("insight", 0).forGetter(Rewards::insight),
                ResourceLocation.CODEC.listOf().optionalFieldOf("glyphs", List.of()).forGetter(Rewards::glyphs),
                Codec.STRING.listOf().optionalFieldOf("flags", List.of()).forGetter(Rewards::flags),
                Codec.floatRange(0F, 1F).optionalFieldOf("cleanse", 0F).forGetter(Rewards::cleanse),
                Codec.BOOL.optionalFieldOf("dream", false).forGetter(Rewards::dream),
                Codec.STRING.optionalFieldOf("ending").forGetter(Rewards::ending)
        ).apply(i, Rewards::new));
    }
}
