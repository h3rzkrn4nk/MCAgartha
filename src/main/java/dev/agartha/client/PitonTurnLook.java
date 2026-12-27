package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.climbing.IronPitonItem;
import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Screwing an Iron Piton in, in first person: the piton swings round to point its tip at the spot
 * under the crosshair it is being set into,
 * and spins about its own shaft like a screw, clockwise as the player sees it, a quarter turn with
 * each click ({@link IronPitonItem#SET_TICKS} ticks, a click every four), sinking a little deeper
 * with every turn.
 *
 * <p>The item is drawn through vanilla's {@code item/generated} first-person transform after this
 * one, so the spin is worked out in that transform's output: the sprite's shaft (its diagonal, eye
 * top right, tip bottom left) is carried through the same rotation to find the axis to turn about.
 */
public final class PitonTurnLook implements IClientItemExtensions {
    private static final PitonTurnLook INSTANCE = new PitonTurnLook();

    /** {@code item/generated}'s {@code firstperson_righthand}: rotation, translation (px) and scale. */
    private static final float DISPLAY_Y = -90F, DISPLAY_Z = 25F, DISPLAY_SCALE = 0.68F;
    private static final Vector3f DISPLAY_TRANSLATION = new Vector3f(1.13F, 3.2F, 1.13F).div(16F);
    /** How far it sinks along its shaft over a full set. */
    private static final float SINK = 0.14F;

    private PitonTurnLook() {}

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(INSTANCE, AgarthaBlocks.IRON_PITON.get().asItem());
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack poses, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        if (!player.isUsingItem() || player.getUseItem() != stack) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float ticks = player.getTicksUsingItem() + partialTick;

        // Where vanilla holds an item, then in toward the middle and forward, against the wall.
        float reach = Math.min(1F, ticks / 3F);
        Vector3f hand = new Vector3f(side * (0.56F - 0.16F * reach), -0.52F + equipProcess * -0.6F + 0.1F * reach,
                -0.72F - 0.42F * reach);
        poses.translate(hand.x, hand.y, hand.z);

        // The display transform vanilla applies next (mirrored for the left hand, as vanilla does).
        Quaternionf display = new Quaternionf().rotationXYZ(0F,
                DISPLAY_Y * side * Mth.DEG_TO_RAD, DISPLAY_Z * side * Mth.DEG_TO_RAD);
        // The shaft in the sprite runs from the eye (top right) to the tip (bottom left); the left
        // hand's model is mirrored, so its shaft is too.
        Vector3f shaft = display.transform(new Vector3f(-side, -1F, 0F).normalize());
        // A point on the shaft (it passes just under the sprite's middle), where the item is drawn.
        Vector3f pivot = display.transform(new Vector3f(0F, -0.5F / 16F, 0F)).mul(DISPLAY_SCALE)
                .add(DISPLAY_TRANSLATION.x * side, DISPLAY_TRANSLATION.y, DISPLAY_TRANSLATION.z);

        // A quarter turn per click: quick at first, settling as the thread bites, never turning back.
        float quarters = ticks / 4F;
        int done = Mth.floor(quarters);
        float within = Math.min(1F, (quarters - done) / 0.7F);
        float eased = within * within * (3F - 2F * within);
        float angle = (done + eased) * 90F * Mth.DEG_TO_RAD;

        // Point the tip at the spot being screwed into. That spot is under the crosshair, so in this
        // (camera) space it lies straight ahead, at the distance from the eye to the targeted face.
        Vector3f target = new Vector3f(0F, 0F, -targetDistance(player, partialTick));
        Vector3f aim = target.sub(hand).sub(pivot).normalize();

        poses.translate(pivot.x, pivot.y, pivot.z);
        poses.scale(0.85F, 0.85F, 0.85F);
        poses.mulPose(new Quaternionf().rotationTo(shaft, aim));
        // Sink it along its shaft as it turns in.
        float sink = SINK * Math.min(1F, (done + eased) / (IronPitonItem.SET_TICKS / 4F));
        poses.translate(shaft.x * sink, shaft.y * sink, shaft.z * sink);
        // Turn it about its own shaft: positive about the tip-ward axis is clockwise from behind.
        poses.mulPose(new Quaternionf().rotationAxis(angle, shaft.x, shaft.y, shaft.z));
        poses.translate(-pivot.x, -pivot.y, -pivot.z);
        return true;
    }

    /** How far the targeted face is from the eye, or a short reach when nothing is targeted. */
    private static float targetDistance(LocalPlayer player, float partialTick) {
        var hit = Minecraft.getInstance().hitResult;
        if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            return (float) Math.max(0.6, player.getEyePosition(partialTick).distanceTo(block.getLocation()));
        }
        return 2F;
    }
}
