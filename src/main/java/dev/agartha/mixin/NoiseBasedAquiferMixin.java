package dev.agartha.mixin;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips the aquifer search high above the terrain, as Minecraft 1.21.2 and later do.
 *
 * <p>1.21.1 searches the twelve nearest aquifer cells for every open block, including the
 * open air far above the surface. A cell whose bottom lies more than eight blocks above the
 * preliminary surface at its centre always takes the global fluid, so above the chunk's highest
 * surface every candidate cell does. When the global fluid is also the same for every
 * candidate height and is air at this block, the search can only return air. Only that case is
 * skipped, so the generated blocks are unchanged; the fluid-update flag is never read for air.
 */
@Mixin(Aquifer.NoiseBasedAquifer.class)
abstract class NoiseBasedAquiferMixin {
    /** Lowest candidate cell location below a block: two 12-block cells and the offset of one. */
    @Unique private static final int AGARTHA$CELL_REACH = 25;

    @Shadow @Final private NoiseChunk noiseChunk;
    @Shadow @Final private Aquifer.FluidPicker globalFluidPicker;
    @Shadow @Final protected int minGridX;
    @Shadow @Final protected int minGridZ;
    @Shadow @Final protected int gridSizeX;
    @Shadow @Final protected int gridSizeZ;
    @Shadow protected boolean shouldScheduleFluidUpdate;

    @Unique private int agartha$skipAboveY;
    @Unique private boolean agartha$skipReady;

    @Inject(method = "computeSubstance", at = @At("HEAD"), cancellable = true)
    private void agartha$skipAboveSurface(DensityFunction.FunctionContext context, double density,
                                          CallbackInfoReturnable<BlockState> result) {
        if (density > 0.0) {
            return;
        }
        if (!agartha$skipReady) {
            agartha$skipAboveY = agartha$computeSkipAboveY();
            agartha$skipReady = true;
        }
        int y = context.blockY();
        if (y <= agartha$skipAboveY) {
            return;
        }
        int x = context.blockX();
        int z = context.blockZ();
        Aquifer.FluidStatus global = globalFluidPicker.computeFluid(x, y, z);
        if (global != globalFluidPicker.computeFluid(x, y - AGARTHA$CELL_REACH, z)) {
            return;
        }
        BlockState state = global.at(y);
        if (!state.isAir()) {
            return;
        }
        shouldScheduleFluidUpdate = false;
        result.setReturnValue(state);
    }

    /**
     * The highest block whose candidate cells may still differ from the global fluid. Cell
     * locations span grid*16 + 0..9 horizontally; 1.21.1's grid starts one cell before the chunk.
     */
    @Unique
    private int agartha$computeSkipAboveY() {
        int chunkMinX = (minGridX + 1) << 4;
        int chunkMinZ = (minGridZ + 1) << 4;
        int firstGridX = Math.floorDiv(chunkMinX - 5, 16);
        int lastGridX = Math.floorDiv(chunkMinX + 15 - 5, 16) + 1;
        int firstGridZ = Math.floorDiv(chunkMinZ - 5, 16);
        int lastGridZ = Math.floorDiv(chunkMinZ + 15 - 5, 16) + 1;
        int maxSurface = Integer.MIN_VALUE;
        for (int blockZ = firstGridZ << 4; blockZ <= (lastGridZ << 4) + 9; blockZ += 4) {
            for (int blockX = firstGridX << 4; blockX <= (lastGridX << 4) + 9; blockX += 4) {
                maxSurface = Math.max(maxSurface, noiseChunk.preliminarySurfaceLevel(blockX, blockZ));
            }
        }
        int adjusted = maxSurface + 8;
        int skipAboveGridY = Math.floorDiv(adjusted + 12, 12) + 1;
        return skipAboveGridY * 12 + 11 - 1;
    }
}
