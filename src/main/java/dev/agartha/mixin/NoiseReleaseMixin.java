package dev.agartha.mixin;

import dev.agartha.Agartha;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Carving is the last step that reads a chunk's density functions, yet the chunk keeps them until it is finished, which at a
 * high render distance is a long wait for thousands of chunks. Agartha's are large, so its chunks let go of them here. Should
 * anything ask again, the chunk makes new ones.
 */
@Mixin(NoiseBasedChunkGenerator.class)
abstract class NoiseReleaseMixin {
    @Inject(method = "applyCarvers", at = @At("RETURN"))
    private void agartha$releaseNoise(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures,
            ChunkAccess chunk, GenerationStep.Carving step, CallbackInfo ci) {
        if (region.getLevel().dimension().equals(Agartha.AGARTHA_LEVEL)) ((ChunkNoiseAccessor) chunk).agartha$setNoiseChunk(null);
    }
}
