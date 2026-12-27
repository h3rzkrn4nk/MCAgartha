package dev.agartha.entity;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** A Hollowed worn down to the bone, which still remembers how to draw a bow. */
public final class HollowedArcher extends Hollowed implements RangedAttackMob {
    private static final RawAnimation AIM = RawAnimation.begin().thenLoop("attack.aim");

    public HollowedArcher(EntityType<? extends HollowedArcher> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Hollowed.createAttributes()
                .add(Attributes.MAX_HEALTH, 18.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ARMOR, 0.0);
    }

    /** Arms up while the bow is drawn, over the walk. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        super.registerControllers(controllers);
        controllers.add(new AnimationController<HollowedArcher>("aim", 4,
                test -> isUsingItem() ? test.setAndContinue(AIM) : PlayState.STOP)
                .triggerableAnim("release", RawAnimation.begin().thenPlay("attack.release")));
    }

    @Override
    protected Goal combatGoal() {
        return new RangedBowAttackGoal<>(this, 1.0, 30, 15.0F);
    }

    @Override
    protected void equip(RandomSource random) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(level() instanceof ServerLevel level)) return;
        ItemStack bow = getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, Items.BOW));
        ItemStack ammunition = getProjectile(bow);
        var arrow = ProjectileUtil.getMobArrow(this, ammunition, power, bow);
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dy = target.getY(1.0 / 3.0) - arrow.getY();
        Projectile.spawnProjectileUsingShoot(arrow, level, ammunition, dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz,
                1.6F, 14 - level.getDifficulty().getId() * 4);
        triggerAnim("aim", "release");
        playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (getRandom().nextFloat() * 0.4F + 0.8F));
    }
}
