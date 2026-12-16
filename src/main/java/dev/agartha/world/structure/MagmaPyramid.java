package dev.agartha.world.structure;

import dev.agartha.Agartha;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** A vanilla desert pyramid piece built as the Magma Monument: the same building in volcanic stone.
 *  Mixed into {@code DesertPyramidPiece}; the mark is saved with the piece, so a monument finished
 *  after a restart keeps its stone. */
public interface MagmaPyramid {
    ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "chests/magma_monument"));

    boolean agartha$isMagma();

    void agartha$setMagma(boolean magma);

    Map<Block, Block> PALETTE = Map.ofEntries(
            Map.entry(Blocks.SANDSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS),
            Map.entry(Blocks.CUT_SANDSTONE, Blocks.POLISHED_BLACKSTONE),
            Map.entry(Blocks.CHISELED_SANDSTONE, Blocks.CHISELED_POLISHED_BLACKSTONE),
            Map.entry(Blocks.SANDSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS),
            Map.entry(Blocks.SANDSTONE_SLAB, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB),
            Map.entry(Blocks.SAND, Blocks.MAGMA_BLOCK),
            Map.entry(Blocks.ORANGE_TERRACOTTA, Blocks.MAGMA_BLOCK),
            Map.entry(Blocks.BLUE_TERRACOTTA, Blocks.GILDED_BLACKSTONE),
            Map.entry(Blocks.STONE_PRESSURE_PLATE, Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE));

    /** The block in the monument's stone, keeping facing, half and the like. */
    static BlockState remap(BlockState state) {
        Block to = PALETTE.get(state.getBlock());
        return to == null ? state : to.withPropertiesOf(state);
    }
}
