package dev.agartha.mixin;

import dev.agartha.world.GiantMushroomFeature;
import dev.agartha.world.VegetationGround;
import dev.agartha.world.structure.VaelSiteStructure;
import dev.agartha.world.structure.TiledSiteStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No vegetation grows on top of Agartha's custom trees and giant mushrooms, and no feature is
 *  placed where it could reach into a grounded tiled site (the Heart of the Sun). */
@Mixin(ConfiguredFeature.class)
public abstract class ConfiguredFeatureVegetationMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void agartha$notOnCustomTrees(WorldGenLevel level, ChunkGenerator generator, RandomSource random,
            BlockPos origin, CallbackInfoReturnable<Boolean> cir) {
        if (VegetationGround.onCustomTree(level, generator, origin)
                || agartha$treeTouchesSite(level, generator, origin)
                || TiledSiteStructure.guards(level, generator, origin)) cir.setReturnValue(false);
    }

    private boolean agartha$treeTouchesSite(WorldGenLevel level, ChunkGenerator generator, BlockPos origin) {
        if (!(level instanceof WorldGenRegion region) || !VegetationGround.agarthaVegetalStep(generator)) return false;
        Feature<?> feature = ((ConfiguredFeature<?, ?>) (Object) this).feature();
        if (feature != Feature.TREE && feature != Feature.FALLEN_TREE && feature != Feature.HUGE_RED_MUSHROOM
                && feature != Feature.HUGE_BROWN_MUSHROOM && feature != Feature.HUGE_FUNGUS
                && !(feature instanceof GiantMushroomFeature)) return false;
        var structures = region.getLevel().structureManager().forWorldGenRegion(region);
        return VaelSiteStructure.touchesClearing(structures, region.getCenter(), origin);
    }
}
