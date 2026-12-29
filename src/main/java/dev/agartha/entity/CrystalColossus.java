package dev.agartha.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import dev.agartha.boss.DangerZone;
import dev.agartha.boss.DangerZones;
import dev.agartha.registry.AgarthaWilds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Sleeps in the heart of the largest crystal caverns until someone comes close. Arrows glance off
 * it and pickaxes bite; every few seconds it raises its fists and slams the ground, which hurts
 * everyone standing near and nobody who is in the air.
 */
public final class CrystalColossus extends Monster implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle"), WALK = RawAnimation.begin().thenLoop("move.walk"),
            STRIKE = RawAnimation.begin().thenPlay("attack.strike"), SLAM = RawAnimation.begin().thenPlay("attack.slam");
    public static final int MAX_HEALTH = 300;
    private static final double SLAM_RADIUS = 6, WAKES_AT = 9;
    /** Ticks from raised fists to the blow. */
    private static final int SLAM_WINDUP = 24, SLAM_COOLDOWN = 110;
    private static final float SLAM_DAMAGE = 11, ARROW_SHARE = 0.25F, PICKAXE_SHARE = 1.75F;

    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_6);
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int cooldown = 60, windup;

    public CrystalColossus(EntityType<? extends CrystalColossus> type, Level level) {
        super(type, level);
        xpReward = 60;
        setPersistenceRequired();
        // Shown by the fight alone: a colossus that is tracked but not ticking never gets to hide it.
        bar.setVisible(false);
        bar.setPlayBossMusic(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH).add(Attributes.ARMOR, 8)
                .add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.ATTACK_KNOCKBACK, 1.2).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.STEP_HEIGHT, 1.2);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        BossHealth.raise(this, 160, MAX_HEALTH);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, true) {
            @Override
            public boolean canUse() {
                return windup == 0 && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return windup == 0 && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                (target, level) -> target.distanceToSqr(this) < WAKES_AT * WAKES_AT));
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
        triggerAnim("act", "strike");
        return super.doHurtTarget(level, target);
    }

    /** Stone and crystal: points slide off, picks do not. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)) damage *= ARROW_SHARE;
        else if (source.getDirectEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.PICKAXES)) damage *= PICKAXE_SHARE;
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setVisible(getTarget() != null);
        if (windup > 0) {
            getNavigation().stop();
            ring(level, SLAM_RADIUS * (1 - (windup - 1) / (double) SLAM_WINDUP));
            if (--windup == 0) slam(level);
            return;
        }
        LivingEntity target = getTarget();
        if (cooldown > 0) cooldown--;
        else if (target != null && onGround() && distanceToSqr(target) < SLAM_RADIUS * SLAM_RADIUS) {
            windup = SLAM_WINDUP;
            // Wounded, it slams more often.
            cooldown = getHealth() < getMaxHealth() / 2 ? SLAM_COOLDOWN / 2 : SLAM_COOLDOWN;
            triggerAnim("act", "slam");
            playSound(AgarthaWilds.COLOSSUS_AMBIENT.get(), 1.6F, 1.5F);
            new DangerZones(level, getId()).mark(DangerZone.disc(DangerZone.Kind.JUMP, getX(), getY(), getZ(), SLAM_RADIUS, SLAM_WINDUP));
        }
    }

    private void ring(ServerLevel level, double radius) {
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * i / 12;
            level.sendParticles(ParticleTypes.END_ROD, getX() + radius * Math.cos(angle), getY() + 0.15, getZ() + radius * Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    private void slam(ServerLevel level) {
        playSound(AgarthaWilds.COLOSSUS_SLAM.get(), 1.6F, 0.8F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), getX(), getY() + 0.2, getZ(),
                160, SLAM_RADIUS / 2, 0.2, SLAM_RADIUS / 2, 0.15);
        for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_RADIUS, 1, SLAM_RADIUS))) {
            if (hit == this || !hit.onGround() || distanceToSqr(hit) > SLAM_RADIUS * SLAM_RADIUS || !hasLineOfSight(hit)) continue;
            if (!hit.hurtServer(level, damageSources().mobAttack(this), SLAM_DAMAGE)) continue;
            Vec3 away = hit.position().subtract(position()).multiply(1, 0, 1).normalize();
            hit.push(away.x * 0.7, 0.55, away.z * 0.7);
            hit.hurtMarked = true;
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return AgarthaWilds.COLOSSUS_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return AgarthaWilds.COLOSSUS_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return AgarthaWilds.COLOSSUS_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(dev.agartha.registry.AgarthaSounds.voice("crystal_colossus", "step"), 0.8F, 1.0F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<CrystalColossus>("move", 5, test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<CrystalColossus>("act", 2, test -> PlayState.STOP)
                .triggerableAnim("strike", STRIKE).triggerableAnim("slam", SLAM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
