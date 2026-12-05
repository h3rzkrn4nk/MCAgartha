package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
 * </ul>
 */
public sealed interface DialogueCondition {
    Map<String, MapCodec<? extends DialogueCondition>> TYPES = Map.of(
            "advancement", AdvancementDone.CODEC,
            "path_awakened", PathAwakened.CODEC,
            "has_item", HasItem.CODEC,
            "kindled_shrines", KindledShrines.CODEC);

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
}
