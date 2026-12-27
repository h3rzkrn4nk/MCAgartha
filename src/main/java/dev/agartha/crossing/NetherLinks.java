package dev.agartha.crossing;

import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.util.datafix.DataFixTypes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import javax.annotation.Nullable;

/**
 * Where the portals in the Nether lead. The Overworld and Agartha share the Nether, at the same scale.
 *
 * <p>A player goes back to the world they entered the Nether from, whichever portal they take
 * ({@link AgarthaAttachments#NETHER_ORIGIN}); so do what they ride and the ender pearls they throw.
 *
 * <p>Everything else (mobs, items, and players who came in before this was kept) follows the portal: the far end of
 * one lit in Agartha is kept here and leads back to Agartha; every other one leads to the Overworld, as in vanilla.
 * Kept by the cells of the portal, so one that goes out and is lit again in the same frame still leads to the same world.
 */
public final class NetherLinks extends SavedData {
    /** Vanilla's search radius for a portal in the Nether. */
    private static final int RADIUS = 16;
    /** Vanilla's largest portal. */
    private static final int MAX_SIZE = 21;
    static final Codec<NetherLinks> CODEC = Codec.LONG.listOf().fieldOf("agartha_portals")
            .xmap(NetherLinks::new, data -> List.copyOf(data.cells)).codec();
    private static final SavedData.Factory<NetherLinks> FACTORY = new SavedData.Factory<>(() -> new NetherLinks(List.of()),
            (tag, registries) -> CODEC.parse(NbtOps.INSTANCE, tag).result().orElseGet(() -> new NetherLinks(List.of())), DataFixTypes.LEVEL);

    private final Set<Long> cells;

    NetherLinks(List<Long> cells) {
        this.cells = new HashSet<>(cells);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge((CompoundTag) CODEC.encodeStart(NbtOps.INSTANCE, this).getOrThrow());
    }

    private static NetherLinks of(ServerLevel nether) {
        return nether.getDataStorage().computeIfAbsent(FACTORY, "agartha_nether_links");
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player && isOrigin(event.getFrom(), event.getTo())) {
                player.setData(AgarthaAttachments.NETHER_ORIGIN, event.getFrom());
            }
        });
    }

    /** Whether a trip is one into the Nether from a world its portals can lead back to. */
    static boolean isOrigin(ResourceKey<Level> from, ResourceKey<Level> to) {
        return to == Level.NETHER && (from == Level.OVERWORLD || from == Agartha.AGARTHA_LEVEL);
    }

    /** The player whose memory decides where {@code entity} goes: itself, its rider, or whoever threw the pearl. */
    public static Optional<ServerPlayer> traveller(Entity entity) {
        if (entity instanceof ServerPlayer player) return Optional.of(player);
        if (entity instanceof ThrownEnderpearl pearl) return pearl.getOwner() instanceof ServerPlayer owner ? Optional.of(owner) : Optional.empty();
        for (Entity rider : entity.getIndirectPassengers()) if (rider instanceof ServerPlayer player) return Optional.of(player);
        return Optional.empty();
    }

    /** The world a compass held by {@code holder} in {@code level} seeks in: the same one, or from the Nether the one
     *  its portals take the holder back to. Null in the Nether for a holder who came from neither. */
    public static @Nullable ServerLevel compassWorld(ServerLevel level, Entity holder) {
        if (level.dimension() != Level.NETHER) return level;
        return traveller(holder).flatMap(player -> player.getExistingData(AgarthaAttachments.NETHER_ORIGIN))
                .map(level.getServer()::getLevel).orElse(null);
    }

    /** The place in {@code to} that a portal at {@code pos} in {@code from} matches: an eighth as far out in the Nether. */
    public static BlockPos matching(BlockPos pos, ServerLevel from, ServerLevel to) {
        return from == to ? pos : scaled(pos, DimensionType.getTeleportationScale(from.dimensionType(), to.dimensionType()));
    }

    static BlockPos scaled(BlockPos pos, double scale) {
        return BlockPos.containing(pos.getX() * scale, pos.getY(), pos.getZ() * scale);
    }

    /** Where the Nether portal at {@code portal} takes {@code entity}. */
    public static ResourceKey<Level> destination(ServerLevel nether, BlockPos portal, Entity entity) {
        return traveller(entity).flatMap(player -> player.getExistingData(AgarthaAttachments.NETHER_ORIGIN))
                .orElseGet(() -> destination(nether, portal));
    }

    /** Where the Nether portal at {@code portal} leads by itself. */
    static ResourceKey<Level> destination(ServerLevel nether, BlockPos portal) {
        return leadsToAgartha(nether, portal) ? Agartha.AGARTHA_LEVEL : Level.OVERWORLD;
    }

    static boolean leadsToAgartha(ServerLevel nether, BlockPos portal) {
        NetherLinks links = of(nether);
        if (links.cells.isEmpty()) return false;
        BlockState state = nether.getBlockState(portal);
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) return links.linked(portal);
        Direction.Axis axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
        var area = BlockUtil.getLargestRectangleAround(portal, axis, MAX_SIZE, Direction.Axis.Y, MAX_SIZE,
                pos -> nether.getBlockState(pos) == state);
        return cells(area, axis).stream().anyMatch(links::linked);
    }

    /** As {@code PortalForcer.findClosestPortalPosition} in the Nether, among the portals of one world only. */
    public static Optional<BlockPos> findClosest(ServerLevel nether, BlockPos near, WorldBorder border, boolean agartha) {
        PoiManager poi = nether.getPoiManager();
        poi.ensureLoadedAndValid(nether, near, RADIUS);
        return poi.getInSquare(type -> type.is(PoiTypes.NETHER_PORTAL), near, RADIUS, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos)
                .filter(border::isWithinBounds)
                .filter(pos -> nether.getBlockState(pos).hasProperty(BlockStateProperties.HORIZONTAL_AXIS))
                .filter(pos -> leadsToAgartha(nether, pos) == agartha)
                .min(Comparator.<BlockPos>comparingDouble(pos -> pos.distSqr(near)).thenComparingInt(Vec3i::getY));
    }

    /** Remembers which world a portal just made in the Nether was opened from. */
    public static void opened(ServerLevel nether, BlockUtil.FoundRectangle portal, boolean agartha) {
        Direction.Axis axis = nether.getBlockState(portal.minCorner)
                .getOptionalValue(BlockStateProperties.HORIZONTAL_AXIS).orElse(Direction.Axis.X);
        of(nether).set(cells(portal, axis), agartha);
    }

    boolean linked(BlockPos pos) {
        return cells.contains(pos.asLong());
    }

    void set(List<BlockPos> portal, boolean agartha) {
        boolean changed = false;
        for (BlockPos pos : portal) changed |= agartha ? cells.add(pos.asLong()) : cells.remove(pos.asLong());
        if (changed) setDirty();
    }

    static List<BlockPos> cells(BlockUtil.FoundRectangle portal, Direction.Axis axis) {
        BlockPos far = portal.minCorner.relative(axis, portal.axis1Size - 1).above(portal.axis2Size - 1);
        return BlockPos.betweenClosedStream(portal.minCorner, far).map(BlockPos::immutable).toList();
    }
}
