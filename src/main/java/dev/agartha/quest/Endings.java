package dev.agartha.quest;

import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaAttachments;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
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
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, Endings::syncSky);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, Endings::syncSky);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, Endings::syncSky);
        NeoForge.EVENT_BUS.addListener(Endings::onSpawn);
        NeoForge.EVENT_BUS.addListener(Endings::onTarget);
        NeoForge.EVENT_BUS.addListener(Endings::onTick);
    }

    /** Debug: forgets the world's ending, so the Sun's stages and the Avatar return. */
    public static void reset(MinecraftServer server) {
        Endings state = server.getDataStorage().computeIfAbsent(TYPE);
        state.sun = "";
        state.setDirty();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) viewer.setData(AgarthaAttachments.SUN_ENDING.get(), "");
    }

    /** Debug: sets the world's ending sky outright ({@code ""} for none), without the confirmation's events. */
    public static void debugSet(MinecraftServer server, String ending) {
        Endings state = server.getDataStorage().computeIfAbsent(TYPE);
        state.sun = ending;
        state.setDirty();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) viewer.setData(AgarthaAttachments.SUN_ENDING.get(), ending);
    }

    /** {@code ""} until an ending is confirmed, then {@code mend}, {@code wake} or {@code release}. */
    public static String sun(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE).sun;
    }

    private static void syncSky(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            player.setData(AgarthaAttachments.SUN_ENDING.get(), sun(player.level().getServer()));
    }

    /** The first confirmed ending stands. */
    public static void confirm(ServerPlayer player, String ending) {
        MinecraftServer server = player.level().getServer();
        Endings state = server.getDataStorage().computeIfAbsent(TYPE);
        if (!state.sun.isEmpty()) return;
        state.sun = ending;
        state.setDirty();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers())
            viewer.setData(AgarthaAttachments.SUN_ENDING.get(), ending);
        QuestEvents.fire(player, "ending_" + ending);
        if (ending.equals("mend") && Quests.log(player).flags.contains("seventh_vigil")
                && AdventureEvents.wearsRegalia(player)) {
            Quests.log(player).flags.add("crowned");
            QuestEvents.fire(player, "crowned");
            player.sendSystemMessage(Component.translatable("story.agartha.coronation"));
        }
        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.agartha.ending." + ending,
                player.getDisplayName()), false);
    }

    private static void onSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Hollowed) || event.getSpawnType() != EntitySpawnReason.NATURAL) {
            return;
        }
        var level = event.getLevel().getLevel();
        if (sun(level.getServer()).equals("mend") && level.getRandom().nextInt(4) != 0) event.setSpawnCancelled(true);
    }

    private static void onTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Hollowed hollowed) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player)) {
            return;
        }
        // Bosses and raid waves still fight.
        if (hollowed instanceof dev.agartha.entity.DrownedWarden
                || hollowed.entityTags().stream().anyMatch(t -> t.startsWith(Quests.FOE_TAG)
                || t.equals(dev.agartha.boss.ArenaBossFight.ADD_TAG))) return;
        boolean peace = sun(player.level().getServer()).equals("release")
                // "Names of the Emptied": their kind let you be until you strike first.
                || Quests.log(player).flags.contains("emptied_peace") && hollowed.getLastHurtByMob() != player;
        if (peace) event.setCanceled(true);
    }

    private static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Hollowed hollowed) || hollowed.tickCount % 40 != 0
                || !(hollowed.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        if (level.dimension().equals(VrilField.AGARTHA) && level.canSeeSky(hollowed.blockPosition())
                && sun(level.getServer()).equals("wake")) {
            hollowed.igniteForSeconds(4);
        }
    }
}
