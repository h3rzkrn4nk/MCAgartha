package dev.agartha.world.structure;

import dev.agartha.registry.AgarthaFlora;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The High Archive's secret passage between the registry and the big tower's cellar. Using the barrel on either side
 * sinks two bookshelves into the floor, or brings them back; sneak to open the barrel itself. The shelves are moved,
 * never made, and nothing is stored: the way is open exactly when they stand in the pocket under the floor. Positions
 * are the template's (bookcase() in dev/generators/observatory_interior.py).
 */
public final class ArchiveBookcase {
    static final BlockPos SHELF = new BlockPos(36, 71, 59);
    static final BlockPos POCKET = SHELF.below(2);
    /** In the registry and in the passage. */
    public static final List<BlockPos> BARRELS = List.of(new BlockPos(37, 72, 61), new BlockPos(35, 72, 60));

    private ArchiveBookcase() {}

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isShiftKeyDown()) return;
        ServerLevel level = player.serverLevel();
        BlockPos at = event.getPos();
        if (!level.getBlockState(at).is(AgarthaFlora.block("duskwood_barrel"))) return;
        var archive = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ArchiveLift.ARCHIVE).orElse(null);
        if (archive == null) return;
        var start = level.structureManager().getStructureWithPieceAt(at, archive.value());
        if (!start.isValid() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece piece)
                || BARRELS.stream().noneMatch(barrel -> at(piece, barrel).equals(at))) return;

        BlockPos shelf = at(piece, SHELF), pocket = at(piece, POCKET);
        boolean opening = isBookcase(level, shelf) && isEmpty(level, pocket);
        // An older observatory without the passage, or one somebody has rebuilt: just a barrel.
        if (!opening && !(isBookcase(level, pocket) && isEmpty(level, shelf))) return;
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!opening && !level.getEntitiesOfClass(LivingEntity.class,
                new AABB(shelf).expandTowards(0, 1, 0)).isEmpty()) return; // somebody stands in the way
        BlockPos from = opening ? shelf : pocket, to = opening ? pocket : shelf;
        for (int i = 0; i < 2; i++) {
            BlockState moved = level.getBlockState(from.above(i));
            level.setBlock(from.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(to.above(i), moved, Block.UPDATE_ALL);
        }
        // Lower than a piston's own pitch, for something this heavy.
        level.playSound(null, shelf, opening ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8F, 0.6F);
    }

    /** For validation: where a template position lies in the world. */
    public static BlockPos at(PoolElementStructurePiece piece, BlockPos local) {
        return ArchiveLift.onTerrace(piece, local);
    }

    /** For validation: whether somebody can walk through. */
    public static boolean isOpen(ServerLevel level, PoolElementStructurePiece piece) {
        return isBookcase(level, at(piece, POCKET)) && isEmpty(level, at(piece, SHELF));
    }

    private static boolean isBookcase(ServerLevel level, BlockPos foot) {
        Block shelf = AgarthaFlora.block("duskwood_bookshelf");
        return level.getBlockState(foot).is(shelf) && level.getBlockState(foot.above()).is(shelf);
    }

    private static boolean isEmpty(ServerLevel level, BlockPos foot) {
        return level.getBlockState(foot).isAir() && level.getBlockState(foot.above()).isAir();
    }
}
