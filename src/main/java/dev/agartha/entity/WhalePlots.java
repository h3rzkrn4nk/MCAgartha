package dev.agartha.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.Agartha;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import javax.annotation.Nullable;

/**
 * Where the blocks of whale decks really are. Each harnessed whale has a plot of its own in a hidden, empty
 * dimension, and what is built on its back stands there as ordinary blocks: furnaces burn, hoppers draw and
 * redstone runs because the game ticks them like any others. The whale only shows its plot ({@link WhaleDeck}
 * mirrors it) and lends it the people and things on its back.
 *
 * <p>This class keeps which plot is whose, saved with the dimension, and routes what happens in the plots
 * (sounds, particles, dropped items) to the whale they belong to. {@link WhalePlot} is one whale's plot.
 */
public final class WhalePlots extends SavedData {
    public static final ResourceKey<Level> LEVEL =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "whale_decks"));
    /** Plots lie far out, so that a plot's position can't be mistaken for a place anyone goes. */
    private static final int BASE_X = 20_000_000, SPACING = 256, PER_ROW = 4096;
    /** The height of the deck's lowest blocks in a plot. */
    private static final int FLOOR_Y = 64;

    private static final String NAME = "agartha_whale_plots";
    private static final Codec<WhalePlots> CODEC = RecordCodecBuilder.create(i -> i.group(
                    Codec.INT.fieldOf("next").forGetter(s -> s.next),
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).fieldOf("plots").forGetter(s -> s.plots),
                    UUIDUtil.STRING_CODEC.listOf().fieldOf("replaced").forGetter(s -> List.copyOf(s.replaced))
            ).apply(i, WhalePlots::new));
    private static final SavedData.Factory<WhalePlots> FACTORY = new SavedData.Factory<>(WhalePlots::new, WhalePlots::load);

    private int next;
    private final Map<UUID, Integer> plots = new HashMap<>();
    /** Whales another has since answered the whistle for: gone as soon as they are loaded again. */
    private final Set<UUID> replaced = new HashSet<>();
    /** The plots whose whales are loaded. Server thread only. */
    private static final Map<Integer, WhalePlot> LIVE = new HashMap<>();

    private WhalePlots() {}

    private WhalePlots(int next, Map<UUID, Integer> plots, List<UUID> replaced) {
        this.next = next;
        this.plots.putAll(plots);
        this.replaced.addAll(replaced);
    }

    private static WhalePlots load(CompoundTag tag, HolderLookup.Provider registries) {
        return CODEC.parse(NbtOps.INSTANCE, tag.get("plots")).getOrThrow();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("plots", CODEC.encodeStart(NbtOps.INSTANCE, this).getOrThrow());
        return tag;
    }

    static @Nullable WhalePlots of(MinecraftServer server) {
        ServerLevel level = server.getLevel(LEVEL);
        return level == null ? null : level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    // ---- Whose plot ----

    @Nullable Integer plot(UUID whale) {
        return plots.get(whale);
    }

    int allocate(UUID whale) {
        plots.put(whale, next);
        setDirty();
        return next++;
    }

    void release(UUID whale) {
        if (plots.remove(whale) != null) setDirty();
    }

    boolean replaced(UUID whale) {
        return replaced.contains(whale);
    }

    /** {@code heir} answers the whistle in {@code whale}'s place, and carries the same deck. */
    void inherit(UUID whale, UUID heir) {
        Integer plot = plots.remove(whale);
        if (plot != null) plots.put(heir, plot);
        replaced.add(whale);
        setDirty();
    }

    void forget(UUID whale) {
        if (replaced.remove(whale)) setDirty();
    }

    // ---- Where ----

    /** The plot position of deck cell (0, 0, 0). A multiple of 16 across and along. */
    public static BlockPos origin(int plot) {
        return new BlockPos(BASE_X + plot % PER_ROW * SPACING, FLOOR_Y, plot / PER_ROW * SPACING);
    }

    /** Which plot a position is in, or −1. */
    static int index(double x, double z) {
        int column = (int) Math.floor((x - BASE_X) / SPACING + 0.5), row = (int) Math.floor(z / SPACING + 0.5);
        return column < 0 || column >= PER_ROW || row < 0 ? -1 : row * PER_ROW + column;
    }

    public static boolean is(Level level) {
        return level.dimension() == LEVEL;
    }

    static @Nullable WhalePlot at(double x, double z) {
        return LIVE.get(index(x, z));
    }

    static void live(int index, WhalePlot plot) {
        LIVE.put(index, plot);
    }

    static void gone(int index, WhalePlot plot) {
        LIVE.remove(index, plot);
    }

    // ---- What the plots' level passes on (called by the deck mixins) ----

    /** A block entity in a plot has something new to show. */
    public static void touched(BlockPos pos) {
        WhalePlot plot = at(pos.getX(), pos.getZ());
        if (plot != null) plot.touched(pos);
    }

    /** A sound, level event or block event in a plot is heard and seen at the whale. */
    public static void forward(double x, double y, double z, double range, Packet<?> packet) {
        WhalePlot plot = at(x, z);
        if (plot != null) plot.forward(new Vec3(x, y, z), range, packet);
    }

    /** People and things on a whale's back, for blocks in its plot that look for them (plates, hoppers). */
    public static void borne(AABB box, Consumer<Entity> found) {
        WhalePlot plot = at(box.getCenter().x, box.getCenter().z);
        if (plot != null) plot.borne(box, found);
    }

    /** A player may write on a sign in a plot: their game shows it on the whale. */
    public static void writeOn(ServerPlayer player, SignBlockEntity sign, boolean front) {
        WhalePlot plot = at(sign.getBlockPos().getX(), sign.getBlockPos().getZ());
        if (plot != null) plot.writeOn(player, sign, front);
    }

    // ---- Events ----

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, EntityJoinLevelEvent.class, WhalePlots::onJoin);
        NeoForge.EVENT_BUS.addListener(CanContinueSleepingEvent.class, event -> {
            // Only the missing bed is forgiven: 1.21.1 also asks this when day breaks.
            if (event.getProblem() == Player.BedSleepingProblem.NOT_POSSIBLE_HERE && event.getEntity().level() instanceof ServerLevel && event.getEntity() instanceof Player player
                    && LIVE.values().stream().anyMatch(plot -> plot.holdsSleeper(player))) {
                event.setContinueSleeping(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> LIVE.clear());
    }

    /** Nothing but falling blocks lives in a plot: whatever a block throws off appears on the whale. */
    private static void onJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (!is(event.getLevel()) || !(event.getLevel() instanceof ServerLevel) || event.loadedFromDisk()
                || entity instanceof Player || entity instanceof FallingBlockEntity) return;
        event.setCanceled(true);
        WhalePlot plot = at(entity.getX(), entity.getZ());
        if (plot != null) plot.release(entity);
    }
}
