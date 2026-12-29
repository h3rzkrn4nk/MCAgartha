package dev.agartha.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.agartha.Agartha;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * One failed light update no longer freezes the world. Minecraft marks an update as scheduled and clears the mark after
 * it has run. If the update throws, the mark stays, no light update runs again, and every chunk that waits for light
 * waits for good. Here the error is logged and the next update carries on: tasks are taken off the list only once they
 * are done, and doing the finished ones again changes nothing.
 */
@Mixin(ThreadedLevelLightEngine.class)
public abstract class ThreadedLevelLightEngineMixin {
    /** An error that comes back this often in a row won't go away: then it is left to Minecraft. */
    @Unique private static final int AGARTHA$MAX_FAILURES = 100;
    @Unique private int agartha$failures;

    @WrapMethod(method = "runUpdate", require = 0)
    private void agartha$surviveFailure(Operation<Void> original) {
        try {
            original.call();
            agartha$failures = 0;
        } catch (RuntimeException e) {
            if (++agartha$failures > AGARTHA$MAX_FAILURES) throw e;
            Agartha.LOGGER.error("A light update failed ({} in a row) and is tried again", agartha$failures, e);
        }
    }
}
