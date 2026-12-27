package dev.agartha.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.agartha.Agartha;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fire lights an obsidian frame in Agartha too. */
@Mixin(BaseFireBlock.class)
public abstract class BaseFireBlockMixin {
    @ModifyReturnValue(method = "inPortalDimension", at = @At("RETURN"))
    private static boolean agartha$portalsInAgartha(boolean original, Level level) {
        return original || level.dimension().equals(Agartha.AGARTHA_LEVEL);
    }
}
