package dev.agartha.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.compat.C2meTerrainOpenCl;
import it.unimi.dsi.fastutil.objects.Reference2IntLinkedOpenHashMap;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.ishland.c2me.opts.accel.opencl.common.gen.CLDataUtil", remap = false)
abstract class C2meOpenClDataMixin {
    // The first two calls size the offset table. The third is the iteration over its keys.
    @ModifyExpressionValue(method = "worldgen_data_root$createForArea", at = @At(value = "INVOKE",
            target = "Lcom/ishland/c2me/opts/accel/opencl/common/compiler/GeneratedCLSource;getGlobalDynamicDataOffsets()Lit/unimi/dsi/fastutil/objects/Reference2IntLinkedOpenHashMap;",
            ordinal = 2))
    private static Reference2IntLinkedOpenHashMap<Object> agartha$areaColumns(
            Reference2IntLinkedOpenHashMap<Object> fields,
            @Local(argsOnly = true) ChunkPos origin, @Local(argsOnly = true) int chunks) {
        return C2meTerrainOpenCl.prepareColumns(fields, origin, chunks, 1);
    }

    @ModifyExpressionValue(method = "worldgen_data_root$createForFlatCacheOnly", at = @At(value = "INVOKE",
            target = "Lcom/ishland/c2me/opts/accel/opencl/common/compiler/GeneratedCLSource;getGlobalDynamicDataOffsets()Lit/unimi/dsi/fastutil/objects/Reference2IntLinkedOpenHashMap;",
            ordinal = 2))
    private static Reference2IntLinkedOpenHashMap<Object> agartha$surfaceColumns(
            Reference2IntLinkedOpenHashMap<Object> fields,
            @Local(argsOnly = true) ChunkPos origin, @Local(argsOnly = true) int chunks) {
        return C2meTerrainOpenCl.prepareColumns(fields, origin, chunks, 4);
    }
}
