package dev.agartha.mixin;

import dev.agartha.climbing.Climbing;
import dev.agartha.climbing.RopeClip;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Climbing gear (see {@link Climbing}): rope lets go of a player with no stamina left, and a
 *  rope has dedicated climbing controls. Runs on both sides alike. (Ice-axe
 *  climbing is not ladder physics: see {@link Climbing#trySwing}.) */
@Mixin(LivingEntity.class)
abstract class LivingEntityClimbingMixin {
    @org.spongepowered.asm.mixin.Shadow
    protected boolean jumping;

    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void agartha$spentLetsGo(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (cir.getReturnValueZ() && Climbing.ropeSpent(self)) cir.setReturnValue(false);
    }

    @ModifyVariable(method = "handleOnClimbable", at = @At("HEAD"), argsOnly = true)
    private Vec3 agartha$limitHarnessMovement(Vec3 movement) {
        return (Object) this instanceof net.minecraft.world.entity.player.Player player
                ? RopeClip.limitAirMovement(player, movement) : movement;
    }

    /** On expedition rope (not a vanilla ladder), at the head where {@code delta} is still the
     *  unclamped movement: no input holds still; sneak slides down; the ladder's horizontal limit stays. */
    @Inject(method = "handleOnClimbable", at = @At("HEAD"), cancellable = true)
    private void agartha$ropeControls(Vec3 delta, CallbackInfoReturnable<Vec3> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof net.minecraft.world.entity.player.Player player) || !self.onClimbable()) return;
        // Climbing turned off, expedition rope is an ordinary ladder for movement, but catching it out
        // of a fall still hurts: the toggle must not switch off its impact damage.
        if (!Climbing.onRope(self)) {
            if (Climbing.isRope(self.getInBlockState())) Climbing.catchFall(player);
            return;
        }
        Climbing.acquireSupport(player, Climbing.FallImpactPolicy.NORMAL);
        double y = self.isShiftKeyDown()
                ? Math.max(delta.y, -0.15)
                : Math.max(delta.y, 0.0);
        cir.setReturnValue(new Vec3(Mth.clamp(delta.x, -0.15, 0.15), y, Mth.clamp(delta.z, -0.15, 0.15)));
    }

    /** On expedition rope only jump climbs: walking into something (a ladder's way up) does not. */
    @Inject(method = "handleRelativeFrictionAndCalculateMovement", at = @At("RETURN"), cancellable = true)
    private void agartha$onlyJumpClimbs(Vec3 input, float friction, CallbackInfoReturnable<Vec3> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        Vec3 movement = cir.getReturnValue();
        if (!jumping && self.horizontalCollision && movement.y == 0.2 && self instanceof net.minecraft.world.entity.player.Player
                && Climbing.onRope(self) && self.onClimbable()) {
            // Vanilla replaces the post-move velocity with a ladder boost. Keep the
            // original velocity so leaning into a wall doesn't brake a rope slide.
            cir.setReturnValue(self.getDeltaMovement());
        }
    }
}
