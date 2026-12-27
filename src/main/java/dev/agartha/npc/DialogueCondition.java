package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.vril.Faction;
import dev.agartha.vril.Standing;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A test on the player that gates a dialogue opening or choice. Every type takes
 * {@code "invert": true} to test the opposite.
 *
 * <ul>
 *   <li>{@code advancement}: {@code "id"} is done</li>
 *   <li>{@code path_awakened}: {@code "path"} is awake, or with no path, any of them</li>
 *   <li>{@code has_item}: {@code "count"} (default 1) of {@code "item"} in the inventory</li>
 *   <li>{@code kindled_shrines}: at least {@code "min"} different Wayshrines kindled</li>
 *   <li>{@code standing}: at least {@code "min"} standing with {@code "faction"}</li>
 * </ul>
 */
public sealed interface DialogueCondition {
    Map<String, MapCodec<? extends DialogueCondition>> TYPES = Map.ofEntries(
            Map.entry("advancement", AdvancementDone.CODEC),
            Map.entry("path_awakened", PathAwakened.CODEC),
            Map.entry("has_item", HasItem.CODEC),
            Map.entry("kindled_shrines", KindledShrines.CODEC),
            Map.entry("standing", StandingAtLeast.CODEC),
            Map.entry("quest", QuestState.CODEC),
            Map.entry("flag", Flag.CODEC),
            Map.entry("corruption", Corruption.CODEC),
            Map.entry("in_location", InLocation.CODEC),
            Map.entry("ending", Ending.CODEC),
            Map.entry("any", AnyOf.CODEC),
            Map.entry("boss_beaten", BossBeaten.CODEC),
            Map.entry("regalia", Regalia.CODEC));

    Codec<DialogueCondition> CODEC = Codec.STRING
            .validate(type -> TYPES.containsKey(type) ? DataResult.success(type)
                    : DataResult.error(() -> "Unknown dialogue condition: " + type))
            .dispatch("type", DialogueCondition::type, TYPES::get);

    String type();

    boolean invert();

    boolean holds(ServerPlayer player);

    default boolean test(ServerPlayer player) {
        return holds(player) != invert();
    }

    static boolean all(List<DialogueCondition> conditions, ServerPlayer player) {
        for (DialogueCondition condition : conditions) {
            if (!condition.test(player)) return false;
        }
        return true;
    }

    record AdvancementDone(ResourceLocation id, boolean invert) implements DialogueCondition {
        static final MapCodec<AdvancementDone> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(AdvancementDone::id),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(AdvancementDone::invert)
        ).apply(i, AdvancementDone::new));

        @Override
        public String type() {
            return "advancement";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
            return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
        }
    }

    record PathAwakened(Optional<VrilPath> path, boolean invert) implements DialogueCondition {
        static final MapCodec<PathAwakened> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                VrilPath.CODEC.optionalFieldOf("path").forGetter(PathAwakened::path),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(PathAwakened::invert)
        ).apply(i, PathAwakened::new));

        @Override
        public String type() {
            return "path_awakened";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            VrilData data = Spells.data(player);
            if (path.isPresent()) return path.get() != VrilPath.NONE && data.awakened(path.get());
            return VrilPath.AWAKENABLE.stream().anyMatch(data::awakened);
        }
    }

    record HasItem(Holder<Item> item, int count, boolean invert) implements DialogueCondition {
        static final MapCodec<HasItem> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("item").forGetter(HasItem::item),
                Codec.intRange(1, 64 * 36).optionalFieldOf("count", 1).forGetter(HasItem::count),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(HasItem::invert)
        ).apply(i, HasItem::new));

        @Override
        public String type() {
            return "has_item";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            int found = 0;
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(item)) found += stack.getCount();
                if (found >= count) return true;
            }
            return false;
        }
    }

    record StandingAtLeast(Faction faction, Faction.Level min, boolean invert) implements DialogueCondition {
        static final MapCodec<StandingAtLeast> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Faction.CODEC.fieldOf("faction").forGetter(StandingAtLeast::faction),
                Faction.Level.CODEC.fieldOf("min").forGetter(StandingAtLeast::min),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(StandingAtLeast::invert)
        ).apply(i, StandingAtLeast::new));

        @Override
        public String type() {
            return "standing";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            return Standing.level(Spells.data(player), faction).compareTo(min) >= 0;
        }
    }

    /** A quest is finished, or with {@code "active": true} under way. */
    record QuestState(ResourceLocation id, boolean active, boolean invert) implements DialogueCondition {
        static final MapCodec<QuestState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(QuestState::id),
                Codec.BOOL.optionalFieldOf("active", false).forGetter(QuestState::active),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(QuestState::invert)
        ).apply(i, QuestState::new));

        @Override
        public String type() {
            return "quest";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            var log = dev.agartha.quest.Quests.log(player);
            return active ? log.active.containsKey(id) : log.done.containsKey(id);
        }
    }

    record Flag(String flag, boolean invert) implements DialogueCondition {
        static final MapCodec<Flag> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("flag").forGetter(Flag::flag),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(Flag::invert)
        ).apply(i, Flag::new));

        @Override
        public String type() {
            return "flag";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            return dev.agartha.quest.Quests.log(player).flags.contains(flag);
        }
    }

    record Corruption(float min, boolean invert) implements DialogueCondition {
        static final MapCodec<Corruption> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.floatRange(0F, 1F).fieldOf("min").forGetter(Corruption::min),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(Corruption::invert)
        ).apply(i, Corruption::new));

        @Override
        public String type() {
            return "corruption";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            return Spells.data(player).corruption() >= min;
        }
    }

    record InLocation(String at, boolean invert) implements DialogueCondition {
        static final MapCodec<InLocation> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("at").forGetter(InLocation::at),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(InLocation::invert)
        ).apply(i, InLocation::new));

        @Override
        public String type() {
            return "in_location";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            return dev.agartha.quest.Quests.at(player.serverLevel(), player.blockPosition(), at);
        }
    }

    /** The world's Sun has been decided. */
    record Ending(Optional<String> rite, boolean invert) implements DialogueCondition {
        static final MapCodec<Ending> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.validate(id -> List.of("mend", "wake", "release").contains(id)
                        ? DataResult.success(id) : DataResult.error(() -> "Unknown rite: " + id))
                        .optionalFieldOf("rite").forGetter(Ending::rite),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(Ending::invert)
        ).apply(i, Ending::new));

        @Override
        public String type() {
            return "ending";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            String sun = dev.agartha.quest.Endings.sun(player.level().getServer());
            return !sun.isEmpty() && (rite.isEmpty() || rite.get().equals(sun));
        }
    }

    /** At least one of {@code of} holds. */
    record AnyOf(List<DialogueCondition> of, boolean invert) implements DialogueCondition {
        static final MapCodec<AnyOf> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.lazyInitialized(() -> DialogueCondition.CODEC).listOf(1, 16).fieldOf("of").forGetter(AnyOf::of),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(AnyOf::invert)
        ).apply(i, AnyOf::new));

        @Override
        public String type() {
            return "any";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            return of.stream().anyMatch(c -> c.test(player));
        }
    }

    record KindledShrines(int min, boolean invert) implements DialogueCondition {
        static final MapCodec<KindledShrines> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(0, 1000).fieldOf("min").forGetter(KindledShrines::min),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(KindledShrines::invert)
        ).apply(i, KindledShrines::new));

        @Override
        public String type() {
            return "kindled_shrines";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            return Spells.data(player).kindledShrineCount() >= min;
        }
    }

    /** The player has beaten {@code boss} (e.g. {@code "hollow_king"}): they carry its verse or got its relic. */
    record BossBeaten(String boss, boolean invert) implements DialogueCondition {
        static final MapCodec<BossBeaten> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("boss").forGetter(BossBeaten::boss),
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(BossBeaten::invert)
        ).apply(i, BossBeaten::new));

        @Override
        public String type() {
            return "boss_beaten";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            for (var b : dev.agartha.boss.BossRewards.Boss.values()) {
                if (b.id().equals(boss)) return dev.agartha.boss.BossRewards.beaten(player, b);
            }
            return false;
        }
    }

    /** The player took up the Hollow regalia from a fallen King's throne ({@code dev.agartha.boss.ThroneRegalia}). */
    record Regalia(boolean invert) implements DialogueCondition {
        static final MapCodec<Regalia> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.BOOL.optionalFieldOf("invert", false).forGetter(Regalia::invert)
        ).apply(i, Regalia::new));

        @Override
        public String type() {
            return "regalia";
        }

        @Override
        public boolean holds(ServerPlayer player) {
            return player.getTags().contains(dev.agartha.boss.ThroneRegalia.CLAIMED);
        }
    }
}
