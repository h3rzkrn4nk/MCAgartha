package dev.agartha.quest;

import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import dev.agartha.entity.Hollowed;
import dev.agartha.vril.VrilField;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * What became of the Black Sun: one confirmed state per world. Mend quiets the Hollowed (fewer
 * rise), Wake burns them under the open sky, Release makes them lay down their arms.
 */
public final class Endings extends SavedData {
    private static final SavedDataType<Endings> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "sun_state"), Endings::new,
            Codec.STRING.fieldOf("sun").xmap(Endings::new, e -> e.sun).codec(), DataFixTypes.LEVEL);

    private String sun = "";

    private Endings() {
    }

    private Endings(String sun) {
        this.sun = sun;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Endings::onSpawn);
        NeoForge.EVENT_BUS.addListener(Endings::onTarget);
        NeoForge.EVENT_BUS.addListener(Endings::onTick);
    }

    /** {@code ""} until an ending is confirmed, then {@code mend}, {@code wake} or {@code release}. */
    public static String sun(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE).sun;
    }

    /** The first confirmed ending stands. */
    static void confirm(ServerPlayer player, String ending) {
        MinecraftServer server = player.level().getServer();
        Endings state = server.getDataStorage().computeIfAbsent(TYPE);
        if (!state.sun.isEmpty()) return;
        state.sun = ending;
        state.setDirty();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.agartha.ending." + ending,
                player.getDisplayName()), false);
    }

    private static void onSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Hollowed) || event.getSpawnType() != EntitySpawnReason.NATURAL
                || !Quests.enabled()) {
            return;
        }
        var level = event.getLevel().getLevel();
        if (sun(level.getServer()).equals("mend") && level.getRandom().nextInt(4) != 0) event.setSpawnCancelled(true);
    }

    private static void onTarget(LivingChangeTargetEvent event) {
        if (!Quests.enabled() || !(event.getEntity() instanceof Hollowed hollowed) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player)) {
            return;
        }
        // Bosses and raid waves still fight.
        if (hollowed.entityTags().stream().anyMatch(t -> t.startsWith(Quests.FOE_TAG))) return;
        boolean peace = sun(player.level().getServer()).equals("release")
                // "Names of the Emptied": their kind let you be until you strike first.
                || Quests.log(player).flags.contains("emptied_peace") && hollowed.getLastHurtByMob() != player;
        if (peace) event.setCanceled(true);
    }

    private static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Hollowed hollowed) || hollowed.tickCount % 40 != 0 || !Quests.enabled()
                || !(hollowed.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        if (level.dimension().equals(VrilField.AGARTHA) && level.canSeeSky(hollowed.blockPosition())
                && sun(level.getServer()).equals("wake")) {
            hollowed.igniteForSeconds(4);
        }
    }
}
