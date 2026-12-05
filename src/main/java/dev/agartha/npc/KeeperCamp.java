package dev.agartha.npc;

import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaCrossing;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.VrilField;
import dev.agartha.world.PolarMawFeature;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import javax.annotation.Nullable;

/**
 * Elder Ilsa's place in the world (chapter 2, "The Turning"): on the surface beside the hub Maw
 * every crossing arrives at, so a player who climbs out meets her. Placed once, when the first
 * player reaches Agartha, and saved with the level; if she's ever gone (a command, the void), she
 * returns when her spot is loaded.
 */
public final class KeeperCamp extends SavedData {
    public static final ResourceLocation ILSA = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "elder_ilsa");
    /** How far from the hub Maw's centre Ilsa stands: just past the opening's rim. */
    private static final int RING_MIN = PolarMawFeature.LARGE_OPENING_RADIUS + 4;
    private static final int RING_MAX = PolarMawFeature.LARGE_OPENING_RADIUS + 14;
    /** How often (ticks) the Agartha level checks that Ilsa is there. */
    private static final int CHECK_INTERVAL = 200;

        private static final SavedData.Factory<KeeperCamp> FACTORY = new SavedData.Factory<>(
            KeeperCamp::new, KeeperCamp::load);

    private @Nullable BlockPos ilsaHome;

    private KeeperCamp() {
        this(null);
    }

    private KeeperCamp(@Nullable BlockPos ilsaHome) {
        this.ilsaHome = ilsaHome;
    }

    private static KeeperCamp load(CompoundTag tag, HolderLookup.Provider registries) {
        return new KeeperCamp(tag.contains("ilsa_home") ? BlockPos.of(tag.getLong("ilsa_home")) : null);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (ilsaHome != null) tag.putLong("ilsa_home", ilsaHome.asLong());
        return tag;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel level && level.dimension() == VrilField.AGARTHA
                    && level.getGameTime() % CHECK_INTERVAL == 0 && !level.players().isEmpty()) {
                tick(level);
            }
        });
    }

    public static KeeperCamp get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "agartha_keeper_camp");
    }

    public @Nullable BlockPos ilsaHome() {
        return ilsaHome;
    }

    /** A player has just crossed into Agartha for the first time: Ilsa calls them up. */
    public static void onFirstArrival(ServerLevel level, ServerPlayer player) {
        placeIfNeeded(level);
        player.sendSystemMessage(Component.translatable("message.agartha.ilsa.calls"));
    }

    private static void tick(ServerLevel level) {
        KeeperCamp camp = get(level);
        if (camp.ilsaHome == null) {
            placeIfNeeded(level);
            return;
        }
        BlockPos home = camp.ilsaHome;
        if (!level.areEntitiesLoaded(new ChunkPos(home).toLong()) || !level.isPositionEntityTicking(home)) return;
        boolean present = !level.getEntitiesOfClass(VaelNpc.class, new net.minecraft.world.phys.AABB(home).inflate(48.0),
                npc -> ILSA.equals(npc.profile())).isEmpty();
        if (!present) spawnIlsa(level, home);
    }

    /** Finds Ilsa's spot and places her, unless she already has one. Returns her home, if any. */
    public static @Nullable BlockPos placeIfNeeded(ServerLevel level) {
        KeeperCamp camp = get(level);
        if (camp.ilsaHome != null) return camp.ilsaHome;
        BlockPos hub = AgarthaCrossing.agarthaHubMaw(level);
        BlockPos spot = findSpot(level, hub);
        if (spot == null) {
            Agartha.LOGGER.warn("No spot for Elder Ilsa near the hub Maw at {}", hub);
            return null;
        }
        camp.ilsaHome = spot;
        camp.setDirty();
        spawnIlsa(level, spot);
        return spot;
    }

    /** Moves Ilsa's home to {@code pos} and places her there (debug command). */
    public static void moveIlsa(ServerLevel level, BlockPos pos) {
        KeeperCamp camp = get(level);
        BlockPos old = camp.ilsaHome;
        if (old != null) {
            level.getEntitiesOfClass(VaelNpc.class, new net.minecraft.world.phys.AABB(old).inflate(48.0),
                    npc -> ILSA.equals(npc.profile())).forEach(npc -> npc.discard());
        }
        camp.ilsaHome = pos.immutable();
        camp.setDirty();
        spawnIlsa(level, camp.ilsaHome);
    }

    private static void spawnIlsa(ServerLevel level, BlockPos home) {
        VaelNpc npc = AgarthaEntities.VAEL_NPC.get().create(level);
        if (npc == null) return;
        npc.setProfile(ILSA);
        npc.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        npc.restrictTo(home, VaelNpc.HOME_RADIUS);
        level.addFreshEntity(npc);
    }

    /**
     * A dry, solid spot with headroom on the surface around the hub Maw, outside its opening:
     * tried at growing distances in the eight compass directions.
     */
    private static @Nullable BlockPos findSpot(ServerLevel level, BlockPos hub) {
        for (int r = RING_MIN; r <= RING_MAX; r += 2) {
            for (int k = 0; k < 8; k++) {
                double angle = Math.PI / 4 * k;
                int x = hub.getX() + (int) Math.round(Math.cos(angle) * r);
                int z = hub.getZ() + (int) Math.round(Math.sin(angle) * r);
                level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, true);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                // Well above the Maw's return platform, so never down the shaft.
                if (y <= level.getMinBuildHeight() + PolarMawFeature.RETURN_PLATFORM_BLOCK_OFFSET + 20 || y >= level.getMaxBuildHeight() - 3 || !level(level, x, z, y)) continue;
                BlockPos feet = new BlockPos(x, y, z);
                BlockPos floor = feet.below();
                if (level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above())
                        && level.getFluidState(feet).isEmpty() && level.getFluidState(floor).isEmpty()
                        && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                    return feet;
                }
            }
        }
        return null;
    }

    /** Ground within two blocks of {@code y} two blocks out on every side: no rim or rift edge. */
    private static boolean level(ServerLevel level, int x, int z, int y) {
        for (int[] d : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + d[0], z + d[1]);
            if (Math.abs(h - y) > 2) return false;
        }
        return true;
    }
}
