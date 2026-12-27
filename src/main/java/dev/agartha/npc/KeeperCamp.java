package dev.agartha.npc;

import dev.agartha.Agartha;
import dev.agartha.vril.VrilField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Where Elder Ilsa used to stand: beside the hub Maw, placed on the first crossing. She now lives in
 * the Keeper Sanctum as its hub resident ({@code npc_residents/keeper_sanctum.json}, {@link NpcSpawner}).
 * This only retires the old Maw-side Ilsa in worlds that still have one: once her old spot is loaded,
 * the Ilsa homed there is removed and the saved spot forgotten.
 */
public final class KeeperCamp extends SavedData {
    public static final ResourceLocation ILSA = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "elder_ilsa");
    private static final int CHECK_INTERVAL = 200;
    private static final SavedData.Factory<KeeperCamp> FACTORY = new SavedData.Factory<>(KeeperCamp::new, KeeperCamp::load, null);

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
                retire(level);
            }
        });
    }

    private static void retire(ServerLevel level) {
        KeeperCamp camp = level.getDataStorage().computeIfAbsent(FACTORY, "agartha_keeper_camp");
        BlockPos home = camp.ilsaHome;
        if (home == null) return;
        if (!level.areEntitiesLoaded(new ChunkPos(home).toLong()) || !level.isPositionEntityTicking(home)) return;
        // Only the Ilsa homed at the old spot: the Sanctum's Ilsa may be near.
        level.getEntitiesOfClass(VaelNpc.class, new net.minecraft.world.phys.AABB(home).inflate(48.0),
                npc -> ILSA.equals(npc.profile()) && home.equals(npc.getRestrictCenter())).forEach(VaelNpc::discard);
        camp.ilsaHome = null;
        camp.setDirty();
        Agartha.LOGGER.info("Elder Ilsa left the Maw at {} for the Keeper Sanctum", home);
    }
}
