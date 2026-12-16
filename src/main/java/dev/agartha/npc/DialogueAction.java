package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.quest.QuestEvents;
import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.vril.VrilField;
import dev.agartha.world.LeylineFeature;
import dev.agartha.world.Leylines;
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
 *   <li>{@code trade}: opens the speaker's barter screen</li>
 *   <li>{@code quest_event}: reports {@code "event"} (and {@code "value"}, default 1) to the
 *       {@code agartha:quest} advancement trigger ({@link QuestEvents})</li>
 *   <li>{@code give_item}: gives {@code "item"} (an item id, or {@code id}, {@code count} and
 *       {@code components}), dropped at the feet if the
 *       inventory is full</li>
 *   <li>{@code point_to}: names the direction and rough distance of the nearest structure in
 *       {@code "structures"} (a structure tag) within {@code "radius"} chunks (default 64), or
 *       of a nearer leyline node's Wayshrine in Agartha; the speaker turns and points there</li>
 * </ul>
 */
public sealed interface DialogueAction {
    Map<String, MapCodec<? extends DialogueAction>> TYPES = Map.of(
            "quest_event", QuestEvent.CODEC,
            "give_item", GiveItem.CODEC,
            "point_to", PointTo.CODEC,
            "dream_unlock", DreamUnlock.CODEC,
            "dream_status", DreamStatus.CODEC,
            "trade", Trade.CODEC);

    Codec<DialogueAction> CODEC = Codec.STRING
            .validate(type -> TYPES.containsKey(type) ? DataResult.success(type)
                    : DataResult.error(() -> "Unknown dialogue action: " + type))
            .dispatch("type", DialogueAction::type, TYPES::get);

    String type();

    void run(ServerPlayer player);

    /** Runs the action in a conversation with {@code speaker}. */
    default void run(ServerPlayer player, VaelNpc speaker) {
        run(player);
    }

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

    record Trade() implements DialogueAction {
        static final MapCodec<Trade> CODEC = MapCodec.unit(new Trade());
        @Override public String type() { return "trade"; }
        @Override public void run(ServerPlayer player) { }
        @Override public void run(ServerPlayer player, VaelNpc speaker) { speaker.openTrade(player); }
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

    /** {@code mark}: also outline the shrine pointed to until the player kindles one ({@link ShrineMarker}). */
    record PointTo(TagKey<Structure> structures, int radius, boolean mark) implements DialogueAction {
        static final MapCodec<PointTo> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                TagKey.hashedCodec(Registries.STRUCTURE).fieldOf("structures").forGetter(PointTo::structures),
                Codec.intRange(1, 100).optionalFieldOf("radius", 64).forGetter(PointTo::radius),
                Codec.BOOL.optionalFieldOf("mark", false).forGetter(PointTo::mark)
        ).apply(i, PointTo::new));

        @Override
        public String type() {
            return "point_to";
        }

        @Override
        public void run(ServerPlayer player) {
            run(player, null);
        }

        @Override
        public void run(ServerPlayer player, VaelNpc speaker) {
            ServerLevel level = player.level();
            BlockPos found = nearest(level, player);
            String pronoun = speaker != null && speaker.isFemale() ? ".she" : ".he";
            if (found == null) {
                player.sendSystemMessage(Component.translatable("message.agartha.dialogue.points.none" + pronoun));
                return;
            }
            if (speaker != null) speaker.pointAt(found.getX() + 0.5, found.getZ() + 0.5);
            double dx = found.getX() + 0.5 - player.getX();
            double dz = found.getZ() + 0.5 - player.getZ();
            int distance = Math.max(10, (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 10.0) * 10);
            player.sendSystemMessage(Component.translatable("message.agartha.dialogue.points" + pronoun,
                    Component.translatable("direction.agartha." + direction(dx, dz)), distance));
            if (mark) dev.agartha.vril.ShrineMarker.mark(player, found);
        }

        /** The nearest tagged structure, or the Wayshrine of a nearer leyline node in Agartha. */
        private BlockPos nearest(ServerLevel level, ServerPlayer player) {
            BlockPos found = level.findNearestMapStructure(structures, player.blockPosition(), radius, false);
            if (!level.dimension().equals(VrilField.AGARTHA)) return found;
            Leylines lines = Leylines.forSeed(level.getSeed());
            int cx = Math.floorDiv(player.getBlockX(), Leylines.CELL), cz = Math.floorDiv(player.getBlockZ(), Leylines.CELL);
            BlockPos best = found;
            double bestDistance = found == null ? Double.MAX_VALUE
                    : Math.hypot(found.getX() + 0.5 - player.getX(), found.getZ() + 0.5 - player.getZ());
            // Every grid cell holds one node, so the nearest lies in this cell or one beside it.
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Leylines.Node node = lines.node(cx + dx, cz + dz);
                    // A node's Wayshrine stands just east of its well.
                    double x = node.x() + LeylineFeature.SHRINE_OFFSET, z = node.z();
                    double distance = Math.hypot(x - player.getX(), z - player.getZ());
                    if (distance < bestDistance && distance <= radius * 16) {
                        bestDistance = distance;
                        best = BlockPos.containing(x, player.getY(), z);
                    }
                }
            }
            return best;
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
