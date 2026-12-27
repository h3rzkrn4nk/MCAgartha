package dev.agartha.mixin;

import dev.agartha.entity.WhaleDeckPhysics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A whale's deck is solid underfoot for the player walking it (see {@link WhaleDeckPhysics}). */
@Mixin(Entity.class)
abstract class EntityDeckCollisionMixin {
    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void agartha$whaleDeck(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
        Vec3 deck = WhaleDeckPhysics.collide((Entity) (Object) this, cir.getReturnValue());
        if (deck != cir.getReturnValue()) cir.setReturnValue(deck);
    }
}
