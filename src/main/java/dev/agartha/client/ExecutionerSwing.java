package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

public final class ExecutionerSwing implements IClientItemExtensions {
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new ExecutionerSwing(), AgarthaItems.KINGS_EXECUTIONER.get());
    }

    // Both views use the same normalized swing clock, including haste and fatigue.
    record Pose(float lift, float extension, float follow) {
        static Pose at(float t) {
            float cut = ease(t, .14F, .40F);
            return new Pose(ease(t, 0, .14F) * (1 - cut),
                    ease(t, .12F, .28F) * (1 - ease(t, .28F, .51F)),
                    cut * (1 - ease(t, .49F, 1)));
        }

        private static float ease(float t, float start, float end) {
            float u = Math.clamp((t - start) / (end - start), 0F, 1F);
            return u * u * (3 - 2 * u);
        }
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack poses, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equip, float swing) {
        if (swing <= 0 || arm != player.getMainArm()) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        Pose p = Pose.at(swing);
        float grip = p.lift + p.follow;
        // Hold the hilt up through the cut despite vanilla's cooldown-driven hand dip.
        poses.translate(side * (.56F + .09F * p.lift - .86F * p.follow),
                -.52F - .6F * equip * (1 - grip) + .21F * p.lift + .12F * p.extension - .09F * p.follow,
                -.72F + .08F * p.lift - .46F * p.extension - .14F * p.follow);
        poses.mulPose(Axis.YP.rotationDegrees(side * (32 * p.follow - 18 * p.lift)));
        poses.mulPose(Axis.ZP.rotationDegrees(side * (62 * p.follow - 29 * p.lift)));
        poses.mulPose(Axis.XP.rotationDegrees(19 * p.lift - 36 * p.extension - 24 * p.follow));
        return true;
    }

    public static boolean poseArms(HumanoidModel<?> model, LivingEntity entity) {
        HumanoidArm mainArm = entity.getMainArm();
        HumanoidArm attackArm = entity.swingingArm == InteractionHand.MAIN_HAND ? mainArm : mainArm.getOpposite();
        if (model.attackTime <= 0 || attackArm != mainArm
                || !entity.getMainHandItem().is(AgarthaItems.KINGS_EXECUTIONER.get())) return false;
        float ageScale = model.young ? 0.5F : 1.0F;
        Pose p = Pose.at(model.attackTime);
        boolean right = mainArm == HumanoidArm.RIGHT;
        int side = right ? 1 : -1;
        float grip = p.lift + p.follow;
        float twist = side * (.4F * p.lift - .56F * p.follow);
        model.body.yRot = twist;
        model.rightArm.z = (float) Math.sin(twist) * 5 * ageScale;
        model.leftArm.z = -model.rightArm.z;
        model.rightArm.x = (float) -Math.cos(twist) * 5 * ageScale;
        model.leftArm.x = -model.rightArm.x;
        var lead = right ? model.rightArm : model.leftArm;
        var support = right ? model.leftArm : model.rightArm;
        float pitch = -2.25F * p.lift - .89F * p.follow - .33F * p.extension + model.head.xRot * .55F * grip;
        lead.xRot = lead.xRot * (1 - grip) + pitch;
        support.xRot = support.xRot * (1 - grip) + pitch + .15F * grip;
        lead.yRot = twist - side * .43F * grip;
        support.yRot = twist + side * .43F * grip;
        lead.zRot += side * .22F * grip;
        support.zRot -= side * .22F * grip;
        return true;
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused() || !player.swinging || player.swingingArm != InteractionHand.MAIN_HAND
                || mc.gameMode == null || mc.gameMode.isDestroying()) return;
        ItemStack sword = player.getMainHandItem();
        if (!sword.is(AgarthaItems.KINGS_EXECUTIONER.get())
                || player.getCooldowns().getCooldownPercent(sword.getItem(), 0) > .98F) return;

        // A narrow glint at the blade tip. The wider Sentence cone has its own effect.
        float duration = swingDuration(player);
        if (player.swingTime < Math.round(duration * .162F) || player.swingTime > Math.round(duration * .378F)) return;
        float reach = (float) player.entityInteractionRange();
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 eye = player.getEyePosition();
        Vec3 forward = player.getLookAngle();
        Vec3 up = player.getUpVector(1);
        Vec3 diagonal = forward.cross(up).scale(side).add(up.scale(.55)).normalize();
        for (int i = -6; i <= 6; i++) {
            int tick = Math.round(duration * (.27F + i * .018F));
            if (player.swingTime != tick) continue;
            double angle = i * .045;
            Vec3 tip = eye.add(forward.scale(Math.cos(angle) * reach))
                    .subtract(diagonal.scale(Math.sin(angle) * reach));
            var hit = player.level().clip(new ClipContext(eye, tip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 at = hit.getLocation();
            player.level().addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0, 0, 0);
        }
    }

    /** LivingEntity#getCurrentSwingDuration is private in 1.21.1; same rule (haste speeds it, fatigue slows it). */
    private static int swingDuration(LocalPlayer player) {
        if (net.minecraft.world.effect.MobEffectUtil.hasDigSpeed(player)) {
            return 6 - (1 + net.minecraft.world.effect.MobEffectUtil.getDigSpeedAmplification(player));
        }
        var fatigue = player.getEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN);
        return fatigue != null ? 6 + (1 + fatigue.getAmplifier()) * 2 : 6;
    }
}
