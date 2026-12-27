package dev.agartha.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.Agartha;
import dev.agartha.crossing.NetherLinks;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.portal.PortalForcer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Portals between Agartha and the Nether. Vanilla sends everything that is not in the Nether there already;
 *  the way back follows {@link NetherLinks}. */
@Mixin(NetherPortalBlock.class)
public abstract class NetherPortalBlockMixin {
    @ModifyVariable(method = "getPortalDestination", at = @At("STORE"), ordinal = 0)
    private ResourceKey<Level> agartha$wayBack(ResourceKey<Level> destination, ServerLevel level, Entity entity, BlockPos portal) {
        return level.dimension() == Level.NETHER && destination == Level.OVERWORLD
                ? NetherLinks.destination(level, portal, entity) : destination;
    }

    @WrapOperation(method = "getExitPortal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/portal/PortalForcer;findClosestPortalPosition(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/level/border/WorldBorder;)Ljava/util/Optional;"))
    private Optional<BlockPos> agartha$ownWorldsPortal(PortalForcer forcer, BlockPos near, boolean toNether, WorldBorder border,
            Operation<Optional<BlockPos>> original, @Local(argsOnly = true) ServerLevel to, @Local(argsOnly = true) Entity entity) {
        if (!toNether) return original.call(forcer, near, toNether, border);
        Optional<BlockPos> own = NetherLinks.findClosest(to, near, border, agartha$inAgartha(entity));
        // Any portal takes a player home, so the other world's will do before a second one is built beside it.
        return own.isPresent() || NetherLinks.traveller(entity).isEmpty() ? own : original.call(forcer, near, toNether, border);
    }

    @WrapOperation(method = "getExitPortal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/portal/PortalForcer;createPortal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction$Axis;)Ljava/util/Optional;"))
    private Optional<BlockUtil.FoundRectangle> agartha$rememberWorld(PortalForcer forcer, BlockPos near, Direction.Axis axis,
            Operation<Optional<BlockUtil.FoundRectangle>> original, @Local(argsOnly = true) ServerLevel to,
            @Local(argsOnly = true) Entity entity) {
        Optional<BlockUtil.FoundRectangle> made = original.call(forcer, near, axis);
        if (to.dimension() == Level.NETHER) made.ifPresent(portal -> NetherLinks.opened(to, portal, agartha$inAgartha(entity)));
        return made;
    }

    private static boolean agartha$inAgartha(Entity entity) {
        return entity.level().dimension().equals(Agartha.AGARTHA_LEVEL);
    }
}
