package dev.agartha.world.structure;

import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;

/** A settlement's own masonry. Mining it gives ordinary Vael stone, which a raid can never change. */
public final class HamletWallBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty CRACKED = BooleanProperty.create("cracked");
    public HamletWallBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(CRACKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, CRACKED);
    }

    /** Only world generation marks these blocks. Never infer ownership from a matching material in a save. */
    static void place(WorldGenLevel level, PoolElementStructurePiece piece, BoundingBox chunk, ResourceLocation pool) {
        var site = VaelSettlement.find(pool);
        if (site == null) return;
        int span = site == VaelSettlement.OUTPOST ? 0 : 1;
        for (BlockPos inlay : site.lights) {
            for (int dx = -span; dx <= span; dx++) {
                BlockPos pos = piece.getPosition().offset(inlay.offset(dx, 0, 0).rotate(piece.getRotation()));
                if (chunk.isInside(pos) && level.getBlockState(pos).is(AgarthaBlocks.VAEL_STONE))
                    level.setBlock(pos, AgarthaBlocks.HAMLET_WALL.get().defaultBlockState().setValue(LIT, dx == 0), 2);
            }
        }
    }

    public static void update(ServerLevel level, VaelSettlement site, BlockPos center, Rotation rotation, boolean warning, boolean damaged) {
        int span = site == VaelSettlement.OUTPOST ? 0 : 1;
        for (BlockPos inlay : site.lights) {
            for (int dx = -span; dx <= span; dx++) {
                BlockPos pos = center.offset(inlay.offset(dx, 0, 0).subtract(site.yard).rotate(rotation));
                BlockState state = level.getBlockState(pos);
                if (state.is(AgarthaBlocks.HAMLET_WALL)) {
                    level.setBlock(pos, state.setValue(LIT, dx == 0 && !warning && !damaged).setValue(CRACKED, damaged),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
