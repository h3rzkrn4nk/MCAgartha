package dev.agartha.world.structure;

import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The precious blocks the megastructures are built of stay in their walls: the Castle in the Sky alone holds 913 blocks
 * of netherite and 3,750 of gold. Blocks in {@link #TREASURE} can't be mined, blown up or pushed out in survival where
 * the site's own template has them. The same blocks set there by players are theirs, and come away as anywhere else.
 */
public final class MegastructureTreasure {
    public static final TagKey<Block> TREASURE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "megastructure_treasure"));

    private MegastructureTreasure() {}

    public static void register() {
        // Said at the first blow, not only once the block would have come away.
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class, event -> {
            if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && event.getEntity() instanceof ServerPlayer player
                    && !player.isCreative() && builtIn(player.serverLevel(), event.getPos()))
                player.sendSystemMessage(Component.translatable("message.agartha.megastructure.treasure"), true);
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, event -> {
            if (!event.getPlayer().isCreative() && event.getLevel() instanceof ServerLevel level && builtIn(level, event.getPos()))
                event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, event -> {
            if (event.getLevel() instanceof ServerLevel level) event.getAffectedBlocks().removeIf(pos -> builtIn(level, pos));
        });
        NeoForge.EVENT_BUS.addListener(PistonEvent.Pre.class, event -> {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            var moved = event.getStructureHelper();
            if (moved != null && moved.resolve() && moved.getToPush().stream().anyMatch(pos -> builtIn(level, pos))) event.setCanceled(true);
        });
    }

    /** Whether this is a precious block that a megastructure was built with. */
    public static boolean builtIn(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!state.is(TREASURE)) return false;
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, MegastructureFatigue.MEGASTRUCTURES);
        return start.isValid() && start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().isInside(pos) && holds(level, piece, pos, state));
    }

    private static boolean holds(ServerLevel level, StructurePiece piece, BlockPos pos, BlockState state) {
        StructurePlaceSettings here = new StructurePlaceSettings().setBoundingBox(new BoundingBox(pos));
        StructureTemplate template;
        BlockPos corner;
        if (piece instanceof TileTemplatePiece tile) {
            template = tile.template(level);
            corner = tile.origin();
        } else if (piece instanceof PoolElementStructurePiece pool && pool.getElement() instanceof SinglePoolElement element) {
            template = element.getTemplate(level.getStructureManager());
            corner = pool.getPosition();
            here.setRotation(pool.getRotation());
        } else return false;
        return template != null && !template.filterBlocks(corner, here, state.getBlock()).isEmpty();
    }
}
