package dev.agartha.quest;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.entity.Hollowed;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The Black Sun's stages: one per world. The Sun is held up by three wardens (the Sunwarden, the
 * Guardian of the Threshold and the Hollow King); each that falls, in any order and by anyone, dims it
 * one stage. The sky darkens and the Hollowed grow bolder. At the last stage, Black Noon, the Avatar
 * wakes in the Heart of the Sun; its defeat and the ending chosen after it ({@link Endings}) end the
 * stages for good.
 *
 * <ol start="0">
 *   <li><b>Waning</b>: the world as found.</li>
 *   <li><b>Dimming</b>: one warden fallen.</li>
 *   <li><b>Eclipse</b>: two.</li>
 *   <li><b>Black Noon</b>: all three; the Heart of the Sun opens to the Avatar.</li>
 * </ol>
 */
public final class SunStages extends SavedData {
    /** The wardens, by the story event their defeat fires. */
    public static final Map<String, String> WARDENS = Map.of(
            "sunwarden_victory", "sunwarden",
            "guardian_victory", "guardian",
            dev.agartha.boss.HollowThrone.VICTORY_EVENT, "hollow_king");
    public static final int WANING = 0, DIMMING = 1, ECLIPSE = 2, BLACK_NOON = 3;
    public static final String[] NAMES = {"waning", "dimming", "eclipse", "black_noon"};
    /** Extra health and attack the Hollowed spawn with, per stage. */
    public static final double HOLLOWED_PER_STAGE = 0.15;
    private static final ResourceLocation BOLDER = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "sun_stage");

    private static final SavedData.Factory<SunStages> FACTORY = new SavedData.Factory<>(SunStages::new,
            (tag, registries) -> {
                List<String> fallen = new ArrayList<>();
                ListTag list = tag.getList("fallen", Tag.TAG_STRING);
                for (int i = 0; i < list.size(); i++) fallen.add(list.getString(i));
                return new SunStages(fallen);
            });

    private final Set<String> fallen = new TreeSet<>();

    private SunStages() {
    }

    private SunStages(List<String> fallen) {
        this.fallen.addAll(fallen);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (String warden : fallen) list.add(StringTag.valueOf(warden));
        tag.put("fallen", list);
        return tag;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, SunStages::sync);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, SunStages::sync);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, SunStages::sync);
        NeoForge.EVENT_BUS.addListener(SunStages::onSpawn);
    }

    private static SunStages of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "agartha_sun_stages");
    }

    /** The stage, 0 (Waning) to 3 (Black Noon). */
    public static int stage(MinecraftServer server) {
        return stage(of(server).fallen.size());
    }

    /** The stage reached with this many wardens fallen. */
    public static int stage(int fallen) {
        return Math.clamp(fallen, WANING, BLACK_NOON);
    }

    /** The wardens fallen so far, sorted. */
    public static List<String> fallen(MinecraftServer server) {
        return new ArrayList<>(of(server).fallen);
    }

    static void onEvent(ServerPlayer player, String event) {
        String warden = WARDENS.get(event);
        if (warden != null) fall(player.level().getServer(), warden);
    }

    /** A warden has fallen: the Sun dims a stage, once per warden. Returns whether the stage moved. */
    public static boolean fall(MinecraftServer server, String warden) {
        SunStages state = of(server);
        int before = stage(state.fallen.size());
        if (!state.fallen.add(warden)) return false;
        state.setDirty();
        int after = stage(state.fallen.size());
        broadcast(server, after);
        return after != before;
    }

    /** Debug: sets the stage outright (the fallen wardens become the first {@code stage} of the three). */
    public static void set(MinecraftServer server, int stage) {
        setFallen(server, WARDEN_NAMES.subList(0, Math.clamp(stage, 0, 3)));
    }

    /** The wardens whose fall counts towards the stages, in debug order. */
    public static final List<String> WARDEN_NAMES = List.of("sunwarden", "guardian", "hollow_king");

    /** Debug: sets exactly which wardens have fallen; the stage follows. */
    public static void setFallen(MinecraftServer server, java.util.Collection<String> wardens) {
        SunStages state = of(server);
        state.fallen.clear();
        state.fallen.addAll(wardens);
        state.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.setData(AgarthaAttachments.SUN_STAGE.get(), stage(server));
    }

    /** Debug: shows every player the current stage's title, subtitle, message and sound. */
    public static void announce(MinecraftServer server) {
        broadcast(server, stage(server));
    }

    private static void broadcast(MinecraftServer server, int stage) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.setData(AgarthaAttachments.SUN_STAGE.get(), stage);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 80, 30));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("sun_stage.agartha." + NAMES[stage])
                    .withStyle(ChatFormatting.GOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("sun_stage.agartha." + NAMES[stage] + ".subtitle")));
            p.sendSystemMessage(Component.translatable("sun_stage.agartha." + NAMES[stage] + ".message"));
            p.level().playSound(null, p.blockPosition(), AgarthaSounds.cue("spell.omen"), SoundSource.AMBIENT, 0.4F, 1F);
        }
    }

    private static void sync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            player.setData(AgarthaAttachments.SUN_STAGE.get(), stage(player.level().getServer()));
    }

    /** The Hollowed grow bolder as the Sun dims (until an ending is chosen). */
    private static void onSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Hollowed hollowed)) return;
        MinecraftServer server = event.getLevel().getLevel().getServer();
        if (!Endings.sun(server).isEmpty()) return;
        int stage = stage(server);
        if (stage == 0) return;
        double bonus = stage * HOLLOWED_PER_STAGE;
        var health = hollowed.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && !health.hasModifier(BOLDER)) {
            health.addPermanentModifier(new AttributeModifier(BOLDER, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            hollowed.setHealth(hollowed.getMaxHealth());
        }
        var attack = hollowed.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null && !attack.hasModifier(BOLDER))
            attack.addPermanentModifier(new AttributeModifier(BOLDER, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
}
