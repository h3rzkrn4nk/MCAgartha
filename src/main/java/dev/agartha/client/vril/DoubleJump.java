package dev.agartha.client.vril;

import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.network.VrilActionPayload;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Wayfarer tier 4, Double jump (Paths and Progression): press jump again in mid-air, once per
 * jump, for 2 Vril. The client owns its player's movement, so it jumps here and tells the server,
 * which takes the Vril ({@link VrilActionPayload#DOUBLE_JUMP}).
 */
final class DoubleJump {
    private static boolean jumpWasDown, used;

    private DoubleJump() {
    }

    static void tick(Minecraft minecraft, LocalPlayer player) {
        boolean down = minecraft.options.keyJump.isDown();
        boolean pressed = down && !jumpWasDown;
        jumpWasDown = down;
        if (player.onGround() || player.isInWater() || player.isPassenger() || player.getAbilities().flying
                || player.onClimbable()) {
            used = false;
            return;
        }
        if (!pressed || used || minecraft.screen != null || player.isFallFlying()) return;
        VrilData data = player.getData(AgarthaAttachments.VRIL);
        if (data.activeTier(VrilPath.WAYFARER) < 4) return;
        if (!player.getAbilities().instabuild && data.vril() < VrilBalance.DOUBLE_JUMP_VRIL) return;
        // Only once the first jump is well under way, so a held key doesn't fire it at once.
        if (player.getDeltaMovement().y > 0.3) return;
        used = true;
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x, VrilBalance.DOUBLE_JUMP_SPEED, v.z);
        player.fallDistance *= VrilBalance.DOUBLE_JUMP_FALL;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            minecraft.level.addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, player.getX() + Math.cos(a) * 0.4,
                    player.getY(), player.getZ() + Math.sin(a) * 0.4, Math.cos(a) * 0.05, 0, Math.sin(a) * 0.05);
        }
        ClientPacketDistributor.sendToServer(new VrilActionPayload(VrilActionPayload.DOUBLE_JUMP, 0));
    }
}
