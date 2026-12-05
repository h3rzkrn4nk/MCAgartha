package dev.agartha.entity;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaMagic;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import javax.annotation.Nullable;

/**
 * The Spirit Skiff (design §8): a light hull carried by a bound wisp, the reward for chapter 3.
 * It handles like a boat for two, but the wisp pulls it faster across water; on land it barely
 * moves. Called (never placed) with its {@link dev.agartha.item.SpiritSkiffItem binding}, which
 * sends any earlier Skiff of the same owner away, so a Skiff is never lost. Breaking it releases
 * the wisp and drops nothing.
 */
public final class SpiritSkiff extends Boat implements GeoEntity {
    /** Extra pull the wisp adds each tick on water while the rower presses forward (a boat adds 0.04). */
    public static final float WISP_PULL = 0.02F;
    private static final RawAnimation FLOAT = RawAnimation.begin().thenLoop("misc.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID owner;
    private boolean forward;

    public SpiritSkiff(EntityType<? extends SpiritSkiff> type, Level level) {
        super(type, level);
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        return new Vec3(0.0, dimensions.height() / 3.0F, 0.0);
    }

    @Override
    public void setInput(boolean left, boolean right, boolean up, boolean down) {
        super.setInput(left, right, up, down);
        forward = up && !down;
    }

    @Override
    public void tick() {
        // The rower's client moves the Skiff; the wisp's pull is part of that motion.
        if (level().isClientSide() && isControlledByLocalInstance() && forward && isVehicle() && isInWater()) {
            setDeltaMovement(getDeltaMovement().add(
                    Mth.sin(-getYRot() * Mth.DEG_TO_RAD) * WISP_PULL, 0.0, Mth.cos(getYRot() * Mth.DEG_TO_RAD) * WISP_PULL));
        }
        super.tick();
        if (level() instanceof ServerLevel server && tickCount % 40 == 0 && isSuperseded(server)) {
            dismiss(server);
            return;
        }
        if (level().isClientSide() && random.nextInt(4) == 0) {
            level().addParticle(AgarthaMagic.SPELL_LIGHT.get(), getRandomX(0.8), getY() + 0.6, getRandomZ(0.8),
                    0.0, 0.01, 0.0);
        }
    }

    /** Broken: the wisp flies off and nothing drops. The binding calls a new Skiff. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (!(level() instanceof ServerLevel level)) return false;
        level.sendParticles(AgarthaMagic.SPELL_LIGHT.get(), getX(), getY() + 0.5, getZ(), 24, 0.6, 0.3, 0.6, 0.04);
        level.playSound(null, blockPosition(), SoundEvents.ALLAY_DEATH, SoundSource.NEUTRAL, 0.7F, 1.2F);
        kill();
        return true;
    }

    /** Whether its owner, online, has called a newer Skiff since (this one was in an unloaded chunk). */
    private boolean isSuperseded(ServerLevel level) {
        if (owner == null) return false;
        Player player = level.getServer().getPlayerList().getPlayer(owner);
        return player != null && !getStringUUID().equals(player.getData(AgarthaAttachments.ACTIVE_SKIFF));
    }

    /** Sends this Skiff away (a newer one was called). */
    public void dismiss(ServerLevel level) {
        level.sendParticles(AgarthaMagic.SPELL_LIGHT.get(), getX(), getY() + 0.5, getZ(), 16, 0.6, 0.3, 0.6, 0.04);
        ejectPassengers();
        discard();
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        Optional<UUID> saved = input.read("owner", UUIDUtil.CODEC);
        owner = saved.orElse(null);
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SpiritSkiff>(this, "float", 0, test -> test.setAndContinue(FLOAT)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
