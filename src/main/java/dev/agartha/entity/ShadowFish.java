package dev.agartha.entity;

import dev.agartha.quest.QuestEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;

/**
 * A fish that is only its shadow: at night it glides over the stone, roofs and ground, with
 * nothing above to cast it. Step into one and it is gone ("Shadows on the Stone").
 */
public final class ShadowFish extends Entity {
    private static final int LIFETIME = 1800;
    private static final double SPEED = 0.07;

    private int age;

    public ShadowFish(EntityType<? extends ShadowFish> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (++age > LIFETIME) {
            discard();
            return;
        }
        // A lazy, winding course.
        setYRot(getYRot() + (float) Math.sin(age * 0.03 + getId()) * 1.5F);
        double yaw = Math.toRadians(getYRot());
        double x = getX() - Math.sin(yaw) * SPEED, z = getZ() + Math.cos(yaw) * SPEED;
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        setPos(x, y, z);
        if (age < 40) return;
        for (var player : level.players()) {
            double dx = player.getX() - x, dz = player.getZ() - z;
            if (dx * dx + dz * dz < 2.5 && Math.abs(player.getY() - y) < 3 && !player.isSpectator()) {
                touched(level, player);
                return;
            }
        }
    }

    public void touched(ServerLevel level, ServerPlayer player) {
        level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.2, getZ(), 24, 1.2, 0.1, 1.2, 0.01);
        level.playSound(null, blockPosition(), SoundEvents.AMBIENT_UNDERWATER_ENTER, SoundSource.AMBIENT, 1.0F, 0.6F);
        discard();
        var met = dev.agartha.crossing.AgarthaAttachments.SHADOWS_MET;
        player.setData(met, player.getData(met) + 1);
        QuestEvents.fire(player, QuestEvents.SHADOW_TOUCHED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        age = input.getIntOr("age", 0);
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        output.putInt("age", age);
    }
}
