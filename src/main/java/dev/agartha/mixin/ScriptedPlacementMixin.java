package dev.agartha.mixin;

import dev.agartha.compat.SkipOnPlace;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Marks a {@link SkipOnPlace#FLAG} placement for the length of {@code Level.setBlock}. */
@Mixin(Level.class)
public abstract class ScriptedPlacementMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"))
    private void agartha$enterScriptedPlacement(BlockPos pos, BlockState state, int flags, int recursionLeft,
                                                CallbackInfoReturnable<Boolean> cir) {
        SkipOnPlace.enter(flags);
    }

    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("RETURN"))
    private void agartha$exitScriptedPlacement(BlockPos pos, BlockState state, int flags, int recursionLeft,
                                               CallbackInfoReturnable<Boolean> cir) {
        SkipOnPlace.exit(flags);
    }
}
