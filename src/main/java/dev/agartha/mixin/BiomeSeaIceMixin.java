package dev.agartha.mixin;

import dev.agartha.world.AgarthaBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
public abstract class BiomeSeaIceMixin {
    @Unique
    private static final ResourceKey<NormalNoise.NoiseParameters> AGARTHA_ICE_EDGE =
            ResourceKey.create(Registries.NOISE, ResourceLocation.fromNamespaceAndPath("agartha", "sea_ice_edge"));

    @Inject(method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z",
            at = @At("RETURN"), cancellable = true)
    private void agartha$brokenSeaIce(LevelReader level, BlockPos pos, boolean checkNeighbors,
            CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        ServerLevel server = level instanceof WorldGenRegion region ? region.getLevel()
                : level instanceof ServerLevel serverLevel ? serverLevel : null;
        if (server == null) return;
        var source = server.getChunkSource();
        var generator = source.getGenerator();
        if (!(generator.getBiomeSource() instanceof AgarthaBiomeSource) || pos.getY() != generator.getSeaLevel() - 1) return;

        int x = pos.getX(), z = pos.getZ();
        var randomState = source.randomState();
        double continentalness = randomState.router().continents().compute(new DensityFunction.SinglePointContext(x, pos.getY(), z));
        if (continentalness >= -0.35) return;

        int depth = generator.getSeaLevel() - level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        // Keep the main ice sheet in deep water and break it up across the shallow shelf.
        if (depth >= 14) return;
        var noise = randomState.getOrCreateNoise(AGARTHA_ICE_EDGE);
        if (depth + noise.getValue(x, 0, z) * 10 < 6) cir.setReturnValue(false);
    }
}
