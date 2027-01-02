package dev.agartha.world.feature;

import dev.agartha.world.structure.HollowedWarrenStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;

final class Caves {
    private Caves() {
    }

    /** Both the vault and its outer shell can reach a neighbouring chunk. */
    static boolean overlapsWarren(WorldGenLevel level, BlockPos centre, int reach) {
        for (int x = (centre.getX()-reach)>>4; x <= (centre.getX()+reach)>>4; x++)
            for (int z = (centre.getZ()-reach)>>4; z <= (centre.getZ()+reach)>>4; z++)
                for (var structure : level.getChunk(x,z).getAllReferences().keySet())
                    if (structure instanceof HollowedWarrenStructure) return true;
        return false;
    }

    /** The middle of the chunk {@code pos} is in, at its height: as far as can be from what a feature may not write. */
    static BlockPos middle(BlockPos pos) {
        return new BlockPos((pos.getX() & ~15) + 8, pos.getY(), (pos.getZ() & ~15) + 8);
    }
}
