package dev.agartha.mixin;

import dev.agartha.compat.SkipOnPlace;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Skips the placed block's onPlace during a {@link SkipOnPlace} placement (26.1 UPDATE_SKIP_ON_PLACE). */
@Mixin(LevelChunk.class)
public abstract class SkipOnPlaceChunkMixin {
    @Redirect(method = "setBlockState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;onPlace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"))
    private void agartha$skipScriptedOnPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!SkipOnPlace.active()) state.onPlace(level, pos, old, moving);
    }
}
