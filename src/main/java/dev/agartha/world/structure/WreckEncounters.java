package dev.agartha.world.structure;

import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import dev.agartha.entity.DrownedWarden;
import dev.agartha.vril.VrilField;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.SavedData;

/** One automatic Warden per structure start, shared by all players and both hulls of a Dreaming wreck. */
public final class WreckEncounters extends SavedData {
    private static final TagKey<Structure> WRECKS = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "wrecks"));
    static final Codec<WreckEncounters> CODEC = Codec.LONG.listOf().fieldOf("awakened")
            .xmap(WreckEncounters::new, data -> List.copyOf(data.awakened)).codec();
    private static final SavedData.Factory<WreckEncounters> FACTORY = new SavedData.Factory<>(
            () -> new WreckEncounters(List.of()),
            (tag, registries) -> CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result()
                    .orElseGet(() -> new WreckEncounters(List.of())),
            null);

    private final Set<Long> awakened;

    WreckEncounters(List<Long> starts) {
        awakened = new HashSet<>(starts);
    }

    @Override
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).result()
                .ifPresent(encoded -> tag.merge((net.minecraft.nbt.CompoundTag) encoded));
        return tag;
    }

    public static boolean visit(ServerPlayer player, BlockPos pos, boolean shell) {
        var level = player.serverLevel();
        if (!level.dimension().equals(VrilField.AGARTHA) || level.getDifficulty() == Difficulty.PEACEFUL
                || player.isSpectator() || !player.isAlive()) return false;
        var start = level.structureManager().getStructureWithPieceAt(pos, WRECKS);
        // A visitor standing on the uppermost deck can be one block above the hull.
        if (!start.isValid() && !shell && pos.equals(player.blockPosition())) {
            start = level.structureManager().getStructureWithPieceAt(pos.below(), WRECKS);
        }
        if (!start.isValid()) return false;
        return level.getDataStorage().computeIfAbsent(FACTORY, "agartha_wreck_encounters").attempt(start.getChunkPos().toLong(), shell,
                () -> DrownedWarden.summon(player));
    }

    boolean attempt(long start, boolean shell, BooleanSupplier spawn) {
        if (!shell && awakened.contains(start)) return false;
        // A blocked spawn, an unloaded neighbor or a living Warden must not spend the visit.
        if (!spawn.getAsBoolean()) return false;
        if (awakened.add(start)) setDirty();
        return true;
    }
}
