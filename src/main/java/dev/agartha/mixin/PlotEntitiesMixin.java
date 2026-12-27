package dev.agartha.mixin;

import dev.agartha.entity.WhalePlots;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks in the plot of a whale's deck find the people and things on the whale: plates press, hoppers draw. */
@Mixin(Level.class)
abstract class PlotEntitiesMixin {
    @Unique
    private boolean agartha$plots() {
        return (Object) this instanceof ServerLevel level && WhalePlots.is(level);
    }

    @Inject(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            at = @At("RETURN"))
    private void agartha$whaleDeck(@Nullable Entity except, AABB box, Predicate<? super Entity> selector,
            CallbackInfoReturnable<List<Entity>> cir) {
        if (!agartha$plots()) return;
        WhalePlots.borne(box, entity -> {
            if (entity != except && selector.test(entity)) cir.getReturnValue().add(entity);
        });
    }

    @Inject(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V",
            at = @At("RETURN"))
    private <T extends Entity> void agartha$whaleDeck(EntityTypeTest<Entity, T> type, AABB box, Predicate<? super T> selector,
            List<? super T> output, int max, CallbackInfo ci) {
        if (!agartha$plots()) return;
        WhalePlots.borne(box, entity -> {
            T found = type.tryCast(entity);
            if (found != null && output.size() < max && selector.test(found)) output.add(found);
        });
    }

    @Inject(method = "hasEntities", at = @At("RETURN"), cancellable = true)
    private <T extends Entity> void agartha$whaleDeck(EntityTypeTest<Entity, T> type, AABB box, Predicate<? super T> selector,
            CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || !agartha$plots()) return;
        WhalePlots.borne(box, entity -> {
            T found = type.tryCast(entity);
            if (found != null && selector.test(found)) cir.setReturnValue(true);
        });
    }
}
