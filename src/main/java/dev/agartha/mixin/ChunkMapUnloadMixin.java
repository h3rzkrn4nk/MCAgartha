package dev.agartha.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stop obsolete unload retries when a new ticket has reclaimed the chunk. */
@Mixin(ChunkMap.class)
abstract class ChunkMapUnloadMixin {
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;

    // In 1.21.1 a completed save future does not imply a zero generation refcount.
    // If updateChunkScheduling reclaims the holder before the unload queue drains,
    // the callback can keep re-enqueuing itself against the same completed future.
    // Both calls to scheduleUnload run on the server thread. Apply vanilla's final
    // pendingUnloads.remove(pos, holder) ownership check before queuing more work.
    // A later unload gets its own request from processUnloads.
    @Inject(method = "scheduleUnload", at = @At("HEAD"), cancellable = true)
    private void agartha$skipObsoleteUnload(long pos, ChunkHolder holder, CallbackInfo ci) {
        if (pendingUnloads.get(pos) != holder) ci.cancel();
    }
}
