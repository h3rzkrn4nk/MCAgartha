package dev.agartha.world.structure;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Empty-hand travel between the two installed lodestones of a floating site: the High Archive or a Keeper Library. */
public final class ArchiveLift {
    static final ResourceKey<Structure> ARCHIVE =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "seeker_observatory"));
    static final BlockPos TERRACE = new BlockPos(42, 77, 34);
    private static final BlockPos TERRACE_LODESTONE = new BlockPos(39, 77, 33);

    /** A floating site with a lift: where its upper lodestone stands and where riders arrive, in template coordinates. */
    private record Site(ResourceKey<Structure> key, BlockPos arrival, BlockPos lodestone) {}

    /** The Keeper Library's south terrace (generate_keeper_library.py). */
    public static final BlockPos LIBRARY_TERRACE = new BlockPos(20, 9, 37);
    private static final List<Site> SITES = List.of(
            new Site(ARCHIVE, TERRACE, TERRACE_LODESTONE),
            new Site(key("keeper_library_canopy"), LIBRARY_TERRACE, new BlockPos(18, 9, 38)),
            new Site(key("keeper_library_frost"), LIBRARY_TERRACE, new BlockPos(18, 9, 38)));

    private static ResourceKey<Structure> key(String name) {
        return ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name));
    }

    private ArchiveLift() {}

    static BlockPos onTerrace(PoolElementStructurePiece piece, BlockPos local) {
        return piece.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
    }

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        ServerLevel level = player.serverLevel();
        BlockPos at = event.getPos();
        if (!level.getBlockState(at).is(Blocks.LODESTONE)) return;
        BlockPos destination = null;
        for (Site site : SITES) {
            var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(site.key()).orElse(null);
            if (holder == null) continue;
            var start = level.structureManager().getStructureWithPieceAt(at, holder.value());
            if (!start.isValid() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece top)) continue;
            var lift = start.getPieces().stream().filter(ArchiveLiftPiece.class::isInstance)
                    .map(ArchiveLiftPiece.class::cast).findFirst().orElse(null);
            if (lift == null) continue;
            if (at.equals(lift.lodestone())) {
                destination = onTerrace(top, site.arrival());
            } else if (at.equals(onTerrace(top, site.lodestone()))) {
                destination = lift.lodestone();
            }
            if (destination != null) break;
        }
        if (destination == null) return;

        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
        BlockPos arrival = FactionHubs.safeLanding(level, destination);
        if (arrival == null || !player.teleportTo(level, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5,
                Set.of(), player.getYRot(), player.getXRot())) {
            player.displayClientMessage(Component.translatable("message.agartha.archive_lift.blocked"), true);
            return;
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        level.playSound(null, arrival, AgarthaSounds.cue("block.atlantis.lift"), SoundSource.PLAYERS, 1F, 1F);
    }
}
