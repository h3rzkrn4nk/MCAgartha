package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.entity.SkyWhale;
import dev.agartha.entity.WhaleDeckPhysics;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class WhaleVisibilityMixin {
    /** A flying whale and its riders can cross empty sections before the terrain renderer marks them ready. */
    @ModifyExpressionValue(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiledAndVisible(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean agartha$keepWhaleVisible(boolean ready, @Local Entity entity) {
        return ready || entity instanceof SkyWhale || agartha$aboard(entity);
    }

    /** The detached view can be farther from the rider than the player's normal render distance. */
    @ModifyExpressionValue(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z"))
    private boolean agartha$keepRiderVisible(boolean visible, @Local Entity entity, @Local(argsOnly = true) Camera camera) {
        return visible || camera.isDetached() && entity == camera.entity() && agartha$aboard(entity);
    }

    private static boolean agartha$aboard(Entity entity) {
        return entity.getVehicle() instanceof SkyWhale || entity instanceof Player && WhaleDeckPhysics.under(entity) != null;
    }
}
