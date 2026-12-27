package dev.agartha.world.feature;

import net.minecraft.core.BlockPos;

final class Caves {
    private Caves() {
    }

    /** The middle of the chunk {@code pos} is in, at its height: as far as can be from what a feature may not write. */
    static BlockPos middle(BlockPos pos) {
        return new BlockPos((pos.getX() & ~15) + 8, pos.getY(), (pos.getZ() & ~15) + 8);
    }
}
