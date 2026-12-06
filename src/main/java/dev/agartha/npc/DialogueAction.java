package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.quest.QuestEvents;
import dev.agartha.boss.DreamEncounterManager;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Something a dialogue node or choice does on the server.
 *
 * <ul>
 *   <li>{@code quest_event}: reports {@code "event"} (and {@code "value"}, default 1) to the
 *       {@code agartha:quest} advancement trigger ({@link QuestEvents})</li>
 *   <li>{@code give_item}: gives {@code "item"} (an item id, or {@code id}, {@code count} and
 *       {@code components}), dropped at the feet if the
 *       inventory is full</li>
 *   <li>{@code point_to}: names the direction and rough distance of the nearest structure in
 *       {@code "structures"} (a structure tag) within {@code "radius"} chunks (default 64)</li>
 * </ul>
 */
public sealed interface DialogueAction {
    Map<String, MapCodec<? extends DialogueAction>> TYPES = Map.of(
            "quest_event", QuestEvent.CODEC,
            "give_item", GiveItem.CODEC,
            "point_to", PointTo.CODEC,
            "dream_unlock", DreamUnlock.CODEC,
            "dream_status", DreamStatus.CODEC);

    Codec<DialogueAction> CODEC = Codec.STRING
            .validate(type -> TYPES.containsKey(type) ? DataResult.success(type)
                    : DataResult.error(() -> "Unknown dialogue action: " + type))
            .dispatch("type", DialogueAction::type, TYPES::get);

    String type();

    void run(ServerPlayer player);

    record QuestEvent(String event, int value) implements DialogueAction {
        static final MapCodec<QuestEvent> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("event").forGetter(QuestEvent::event),
                Codec.INT.optionalFieldOf("value", 1).forGetter(QuestEvent::value)
        ).apply(i, QuestEvent::new));

        @Override
        public String type() {
            return "quest_event";
        }

        @Override
        public void run(ServerPlayer player) {
            QuestEvents.fire(player, event, value);
        }
    }

    record DreamUnlock() implements DialogueAction {
        static final MapCodec<DreamUnlock> CODEC = MapCodec.unit(new DreamUnlock());
        @Override public String type() { return "dream_unlock"; }
        @Override public void run(ServerPlayer player) { DreamEncounterManager.unlock(player); }
    }

    record DreamStatus() implements DialogueAction {
        static final MapCodec<DreamStatus> CODEC = MapCodec.unit(new DreamStatus());
        @Override public String type() { return "dream_status"; }
        @Override public void run(ServerPlayer player) { DreamEncounterManager.requestStatus(player); }
    }

    record GiveItem(ItemStackTemplate item) implements DialogueAction {
        static final MapCodec<GiveItem> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(GiveItem::item)
        ).apply(i, GiveItem::new));

        @Override
        public String type() {
            return "give_item";
        }

        @Override
        public void run(ServerPlayer player) {
            ItemStack stack = item.create();
            player.sendSystemMessage(Component.translatable("message.agartha.dialogue.received", stack.getCount(),
                    stack.getDisplayName()));
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    record PointTo(TagKey<Structure> structures, int radius) implements DialogueAction {
        static final MapCodec<PointTo> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                TagKey.hashedCodec(Registries.STRUCTURE).fieldOf("structures").forGetter(PointTo::structures),
                Codec.intRange(1, 100).optionalFieldOf("radius", 64).forGetter(PointTo::radius)
        ).apply(i, PointTo::new));

        @Override
        public String type() {
            return "point_to";
        }

        @Override
        public void run(ServerPlayer player) {
            ServerLevel level = player.level();
            BlockPos found = level.findNearestMapStructure(structures, player.blockPosition(), radius, false);
            if (found == null) {
                player.sendSystemMessage(Component.translatable("message.agartha.dialogue.points.none"));
                return;
            }
            double dx = found.getX() + 0.5 - player.getX();
            double dz = found.getZ() + 0.5 - player.getZ();
            int distance = Math.max(10, (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 10.0) * 10);
            player.sendSystemMessage(Component.translatable("message.agartha.dialogue.points",
                    Component.translatable("direction.agartha." + direction(dx, dz)), distance));
        }

        /** One of eight compass directions toward (dx, dz); north is -z. */
        static String direction(double dx, double dz) {
            String[] names = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};
            // atan2(-dx, dz): 0 = south (+z), 90 = west (-x), 180 = north, 270 = east, as yaw.
            double yaw = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)));
            int sector = Math.floorMod((int) Math.round(yaw / 45.0), 8);
            return names[sector];
        }
    }
}
