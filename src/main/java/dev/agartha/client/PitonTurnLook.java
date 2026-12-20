package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Screwing an Iron Piton in, in first person: the hand pushes it toward the wall and turns it a
 *  quarter turn at a time, ratcheting back between turns. */
public final class PitonTurnLook implements IClientItemExtensions {
    private static final PitonTurnLook INSTANCE = new PitonTurnLook();

    private PitonTurnLook() {}

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(INSTANCE, AgarthaBlocks.IRON_PITON.get().asItem());
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack poses, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        if (!player.isUsingItem() || player.getUseItem() != stack) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // Where vanilla holds an item, then in toward the middle and forward, against the wall.
        poses.translate(side * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
        float ticks = player.getTicksUsingItem() + partialTick;
        float reach = Math.min(1F, ticks / 3F);
        poses.translate(side * -0.18F * reach, 0.08F * reach, -0.2F * reach);
        // A quarter turn every four ticks: turn, then the wrist resets for the next.
        float phase = (ticks % 4F) / 4F;
        float turn = phase < 0.75F ? phase / 0.75F : 1F - (phase - 0.75F) / 0.25F;
        poses.mulPose(Axis.ZP.rotationDegrees(-side * 90F * turn));
        return true;
    }
}
