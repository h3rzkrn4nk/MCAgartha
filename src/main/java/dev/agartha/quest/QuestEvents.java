package dev.agartha.quest;

import dev.agartha.Agartha;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The story beats Agartha reports to its advancements ({@link QuestTrigger}). Chapter 3, "The
 * Keepers" (design §11), is built from these events:
 *
 * <ul>
 *   <li>{@value #MET_ILSA}: first words with Elder Ilsa (dialogue action)</li>
 *   <li>{@value #PATH_AWAKENED}: a Path awakened; value = how many Paths are awake</li>
 *   <li>{@value #WAYSHRINE_KINDLED}: a Kindling completed; value = how many different Wayshrines
 *       this player has kindled</li>
 *   <li>{@value #SKIFF_RECEIVED}: Ilsa gave the Spirit Skiff (dialogue action)</li>
 *   <li>{@value #DEER_LED}: a spirit deer led this player to a Wayshrine</li>
 * </ul>
 *
 * Dialogue can fire any event by name ({@code agartha:quest_event} action), so new beats need
 * only data.
 */
public final class QuestEvents {
    /** Sitting on the Hollow Throne after its King has fallen ("Reject Modernity"). */
    public static final String THRONE_SAT = "hollow_throne_sat";
    public static final String SKIFF_DIVED = "skiff_dived";
    public static final String AGARTHA_TRAVEL = "agartha_travel";
    public static final String SHRINE_WOKEN_AT_NIGHT = "shrine_woken_at_night";
    public static final String NIGHTS_AWAKE = "nights_awake";
    public static final String MET_ILSA = "met_ilsa";
    public static final String PATH_AWAKENED = "path_awakened";
    public static final String WAYSHRINE_KINDLED = "wayshrine_kindled";
    public static final String SKIFF_RECEIVED = "skiff_received";
    public static final String DEER_LED = "deer_led";
    public static final String SHADOW_TOUCHED = "shadow_touched";
    /** A sounding at a new place (48+ blocks from the line's logged ones). */
    public static final String SOUNDING_TAKEN = "sounding_taken";
    /** A sounding past the depth log's last column (100 fathoms), or bottomless. */
    public static final String SOUNDING_DEEP = "sounding_deep";
    /** No bottom: a sounding right above a Polar Maw's hollow. */
    public static final String SOUNDING_BOTTOMLESS = "sounding_bottomless";
    /** One unbroken descent on expedition rope; value = blocks descended (fired once, at 32). */
    public static final String ROPE_DESCENT = "rope_descent";

    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, Agartha.MOD_ID);
    public static final DeferredHolder<CriterionTrigger<?>, QuestTrigger> QUEST =
            TRIGGERS.register("quest", QuestTrigger::new);

    private QuestEvents() {
    }

    public static void register(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }

    public static void fire(ServerPlayer player, String event, int value) {
        QUEST.get().trigger(player, event, value);
        Quests.onEvent(player, event);
        SunStages.onEvent(player, event);
    }

    public static void fire(ServerPlayer player, String event) {
        fire(player, event, 1);
    }

    public static void pathAwakened(ServerPlayer player) {
        VrilData data = Spells.data(player);
        int awake = (int) VrilPath.AWAKENABLE.stream().filter(data::awakened).count();
        fire(player, PATH_AWAKENED, awake);
    }

    public static void wayshrineKindled(ServerPlayer player, int distinctShrines) {
        fire(player, WAYSHRINE_KINDLED, distinctShrines);
    }
}
