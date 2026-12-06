package dev.agartha.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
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
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The Spirit Skiff (design §8): a light hull carried by a bound wisp, the reward for chapter 3.
 * It handles like a boat for two, but the wisp pulls it faster across water; on land it barely
 * moves. Called (never placed) with its {@link dev.agartha.item.SpiritSkiffItem binding}, which
 * sends any earlier Skiff of the same owner away, so a Skiff is never lost. Breaking it releases
 * the wisp and drops nothing.
 */
public final class SpiritSkiff extends AbstractBoat implements GeoEntity {
    /** Extra pull the wisp adds each tick on water while the rower presses forward (a boat adds 0.04). */
    public static final float WISP_PULL = 0.02F;
    private static final RawAnimation FLOAT = RawAnimation.begin().thenLoop("misc.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID owner;
    private boolean forward;

    public SpiritSkiff(EntityType<? extends SpiritSkiff> type, Level level) {
        super(type, level, () -> AgarthaEntities.SPIRIT_SKIFF_ITEM.get());
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    @Override
    protected double rideHeight(EntityDimensions dimensions) {
        return dimensions.height() / 3.0F;
    }

    @Override
    public void setInput(boolean left, boolean right, boolean up, boolean down) {
        super.setInput(left, right, up, down);
        forward = up && !down;
    }

    @Override
    public void tick() {
        // The rower's client moves the Skiff; the wisp's pull is part of that motion.
        if (level().isClientSide() && isLocalInstanceAuthoritative() && forward && isVehicle() && isInWater()) {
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
    protected void destroy(ServerLevel level, DamageSource source) {
        level.sendParticles(AgarthaMagic.SPELL_LIGHT.get(), getX(), getY() + 0.5, getZ(), 24, 0.6, 0.3, 0.6, 0.04);
        level.playSound(null, blockPosition(), SoundEvents.ALLAY_DEATH, SoundSource.NEUTRAL, 0.7F, 1.2F);
        kill(level);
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
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        Optional<UUID> saved = input.read("owner", UUIDUtil.CODEC);
        owner = saved.orElse(null);
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SpiritSkiff>("float", 0, test -> test.setAndContinue(FLOAT)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
