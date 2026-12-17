package dev.agartha.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.agartha.world.AgarthaBiomeSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Repeated tree, ore and vegetation reads in a single decoration pass hit the same chunks. */
@Mixin(WorldGenRegion.class)
abstract class WorldGenRegionMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ChunkStep generatingStep;
    @Unique private ChunkAccess @Nullable [] agartha$neighbors;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void agartha$prepareDecoration(CallbackInfo ci) {
        if (generatingStep.targetStatus() == ChunkStatus.FEATURES
                && level.getChunkSource().getGenerator().getBiomeSource() instanceof AgarthaBiomeSource) {
            agartha$neighbors = new ChunkAccess[16];
        }
    }

    // The region holds its dependencies for this step. Cache only successful ordinary
    // lookups, never status-specific requests or block states (which change during placement).
    @WrapMethod(method = "getChunk(II)Lnet/minecraft/world/level/chunk/ChunkAccess;")
    private ChunkAccess agartha$decorationChunk(int x, int z, Operation<ChunkAccess> original) {
        ChunkAccess[] neighbors = agartha$neighbors;
        if (neighbors == null) return original.call(x, z);
        int index = (x & 3) * 4 + (z & 3);
        ChunkAccess chunk = neighbors[index];
        if (chunk != null && chunk.getPos().x() == x && chunk.getPos().z() == z) return chunk;
        return neighbors[index] = original.call(x, z);
    }
}
