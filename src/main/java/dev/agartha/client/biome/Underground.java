package dev.agartha.client.biome;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;

/** Tells a cave from a cellar, the sea floor and the shade of a floating island. */
public final class Underground {
    /** Blocks between the listener and the open ground above. Cellars and houses are shallower. */
    static final int DEPTH = 12;
    /** How far up to look for the cave's roof. The shade under a floating island has none this close. */
    static final int ROOF = 48;

    private Underground() {
    }

    public static boolean isIn(Player player) {
        Level level = player.level();
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, eye.getX(), eye.getZ());
        return isDeep(level.getBrightness(LightLayer.SKY, eye), eye.getY(), surface, player.isUnderWater()) && hasRoof(level, eye);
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
