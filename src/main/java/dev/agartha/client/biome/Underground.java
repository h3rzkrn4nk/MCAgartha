package dev.agartha.client.biome;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;

/** Tells a cave from a cellar, the sea floor and the shade of a floating island. */
public final class Underground {
    /** Blocks between the listener and the open ground above. Cellars and houses are shallower. */
    static final int DEPTH = 12;
    /** How far up to look for the cave's roof. The shade under a floating island has none this close. */
    static final int ROOF = 48;
    /** Tallest crown to look through for the ground. */
    private static final int CANOPY = 48;

    private Underground() {
    }

    public static boolean isIn(Player player) {
        Level level = player.level();
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        int surface = surface(level, eye.getX(), eye.getZ());
        return isDeep(level.getBrightness(LightLayer.SKY, eye), eye.getY(), surface, player.isUnderWater()) && hasRoof(level, eye);
    }

    /** Height of the ground below any leaves. 1.21.1 doesn't send clients the MOTION_BLOCKING_NO_LEAVES height map
     *  (it reads as the bottom of the world there), so this starts from the one it sends. */
    private static int surface(Level level, int x, int z) {
        var pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        for (int i = 0; i < CANOPY; i++, pos.move(Direction.DOWN)) {
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof LeavesBlock) && (state.blocksMotion() || !state.getFluidState().isEmpty())) break;
        }
        return pos.getY() + 1;
    }

    static boolean isDeep(int sky, int y, int surface, boolean underWater) {
        return !underWater && sky == 0 && surface - y >= DEPTH;
    }

    private static boolean hasRoof(Level level, BlockPos eye) {
        var pos = eye.mutable();
        for (int i = 0; i < ROOF; i++) {
            if (level.getBlockState(pos.move(0, 1, 0)).blocksMotion()) return true;
        }
        return false;
    }
}
