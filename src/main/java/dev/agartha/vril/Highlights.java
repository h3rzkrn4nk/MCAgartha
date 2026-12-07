package dev.agartha.vril;

import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Outlines blocks through walls for a while (Sense, Reveal, Truesight): a glowing block display
 * the shape of each block, removed when its time is up. Displays left behind by a server stop are
 * refused when their chunk loads again.
 */
public final class Highlights {
    public static final String TAG = "agartha_highlight";
    private static final int MAX_PER_CAST = 64;
    private static Method setBlockState;

    private Highlights() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (e.loadedFromDisk() && e.getEntity().entityTags().contains(TAG)) e.setCanceled(true);
        });
    }

    /** Outlines up to 64 of {@code blocks} for {@code ticks}. Returns how many were outlined. */
    public static int show(ServerLevel level, List<BlockPos> blocks, int ticks) {
        int shown = 0;
        for (BlockPos pos : blocks) {
            if (shown >= MAX_PER_CAST) break;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level, EntitySpawnReason.COMMAND);
            if (display == null || !setState(display, state)) continue;
            display.setPos(pos.getX() + 0.001, pos.getY() + 0.001, pos.getZ() + 0.001);
            display.setGlowingTag(true);
            display.addTag(TAG);
            if (!level.addFreshEntity(display)) continue;
            SpellScheduler.after(level, ticks, display::discard);
            shown++;
        }
        return shown;
    }

    private static boolean setState(Display.BlockDisplay display, BlockState state) {
        try {
            if (setBlockState == null) {
                setBlockState = Display.BlockDisplay.class.getDeclaredMethod("setBlockState", BlockState.class);
                setBlockState.setAccessible(true);
            }
            setBlockState.invoke(display, state);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
