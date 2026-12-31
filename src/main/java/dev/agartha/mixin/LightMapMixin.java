package dev.agartha.mixin;

import dev.agartha.world.SharedLightMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Light updates no longer copy the light of the whole loaded world: see {@link SharedLightMap}. */
@Mixin(DataLayerStorageMap.class)
abstract class LightMapMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, require = 0)
    private static Long2ObjectOpenHashMap<DataLayer> agartha$share(Long2ObjectOpenHashMap<DataLayer> map) {
        // Another mod's own map is left alone.
        return map.getClass() == Long2ObjectOpenHashMap.class ? new SharedLightMap<>(map) : map;
    }
}
