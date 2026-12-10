package dev.agartha.mixin;

import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilPath;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Hunger-based regeneration is weaker while Hollow occupies either active Path slot. */
@Mixin(FoodData.class)
public abstract class HollowRegenerationMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;heal(F)V"), require = 2)
    private void agartha$hollowRegeneration(ServerPlayer player, float amount) {
        player.heal(Spells.data(player).active(VrilPath.HOLLOW)
                ? amount * VrilBalance.HOLLOW_NATURAL_REGEN : amount);
    }
}
