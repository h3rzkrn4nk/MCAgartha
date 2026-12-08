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

    /** The rower's dive input, set by the client each tick: −1 dive (sprint key), +1 rise (jump), 0 hold. */
    public static int clientDiveInput;
    /** Whether this client is steering the Skiff under water (Deep skiff). */
    private boolean diving;
    /** Inside the boat's own tick, where a boat under water throws its riders off. */
    private boolean boatTick;

    @Override
    public void tick() {
        // The rower's client moves the Skiff; the wisp's pull is part of that motion.
        if (level().isClientSide() && isLocalInstanceAuthoritative() && forward && isVehicle() && isInWater()) {
            setDeltaMovement(getDeltaMovement().add(
                    Mth.sin(-getYRot() * Mth.DEG_TO_RAD) * WISP_PULL, 0.0, Mth.cos(getYRot() * Mth.DEG_TO_RAD) * WISP_PULL));
        }
        boatTick = true;
        try {
            super.tick();
        } finally {
            boatTick = false;
        }
        if (level().isClientSide() && isLocalInstanceAuthoritative() && isVehicle()) dive();
        if (level() instanceof ServerLevel server && isUnderWater() && isVehicle()) underwater(server);
        if (level() instanceof ServerLevel server && tickCount % 40 == 0 && isSuperseded(server)) {
            dismiss(server);
            return;
        }
        if (level().isClientSide() && random.nextInt(4) == 0) {
            level().addParticle(AgarthaMagic.SPELL_LIGHT.get(), getRandomX(0.8), getY() + 0.6, getRandomZ(0.8),
                    0.0, 0.01, 0.0);
        }
    }

    /** Deep skiff (Wayfarer 2): the rower's client steers it down and up under water. Diving needs
     *  3 blocks of water below and Vril; out of Vril, it floats back up on its own. */
    private void dive() {
        if (!(getControllingPassenger() instanceof Player rower)) return;
        dev.agartha.vril.VrilData data = rower.getData(AgarthaAttachments.VRIL);
        boolean able = data.activeTier(dev.agartha.vril.VrilPath.WAYFARER) >= 2
                && (data.vril() > 0F || rower.getAbilities().instabuild);
        int input = clientDiveInput;
        if (!diving) {
            if (input < 0 && able && isInWater() && !isInLava() && waterBelow() >= dev.agartha.vril.VrilBalance.SKIFF_DIVE_MIN_DEPTH) {
                diving = true;
            } else return;
        }
        if (!isInWater() && !isUnderWater()) {
            diving = false;
            return;
        }
        double vy = !able ? 0.06 : input < 0 ? -0.06 : input > 0 ? 0.08 : 0.0;
        if (vy > 0 && !isUnderWater()) {
            diving = false; // surfaced
            return;
        }
        double speed = forward ? 0.12 * dev.agartha.vril.VrilBalance.SKIFF_DIVE_SPEED : 0.0;
        net.minecraft.world.phys.Vec3 push = new net.minecraft.world.phys.Vec3(
                Mth.sin(-getYRot() * Mth.DEG_TO_RAD) * speed, vy + 0.03, Mth.cos(getYRot() * Mth.DEG_TO_RAD) * speed);
        move(net.minecraft.world.entity.MoverType.SELF, push);
        if (random.nextInt(3) == 0) {
            level().addParticle(net.minecraft.core.particles.ParticleTypes.BUBBLE, getRandomX(1.0), getY() + 1.2,
                    getRandomZ(1.0), 0, 0.05, 0);
        }
    }

    /** Blocks of water straight below the Skiff. */
    private int waterBelow() {
        int n = 0;
        net.minecraft.core.BlockPos.MutableBlockPos p = blockPosition().mutable();
        for (int i = 0; i < 8; i++) {
            if (!level().getFluidState(p.move(0, -1, 0)).is(net.minecraft.tags.FluidTags.WATER)) break;
            n++;
        }
        return n;
    }

    /** Server side of a dive: its riders breathe in the Skiff's air bubble, and the bound player
     *  pays 0.5 Vril a second. */
    private void underwater(ServerLevel server) {
        for (var e : getPassengers()) e.setAirSupply(e.getMaxAirSupply());
        if (tickCount % 20 != 0 || owner == null) return;
        Player player = server.getServer().getPlayerList().getPlayer(owner);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp && !sp.getAbilities().instabuild) {
            dev.agartha.vril.VrilData data = dev.agartha.vril.Spells.data(sp);
            data.setVril(Math.max(0F, data.vril() - dev.agartha.vril.VrilBalance.SKIFF_DIVE_VRIL_PER_SECOND));
            dev.agartha.vril.Spells.sync(sp);
        }
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1.0, getZ(),
                4, 0.8, 0.6, 0.8, 0.02);
    }

    /** A diving Skiff keeps its riders (a boat under water would throw them off). */
    @Override
    public void ejectPassengers() {
        if (boatTick && isUnderWater() && !isRemoved() && owner != null && level() instanceof ServerLevel server) {
            Player player = server.getServer().getPlayerList().getPlayer(owner);
            if (player != null && (dev.agartha.vril.Spells.data(player).vril() > 0F || player.getAbilities().instabuild)
                    && dev.agartha.vril.Spells.data(player).activeTier(dev.agartha.vril.VrilPath.WAYFARER) >= 2) {
                return;
            }
        }
        super.ejectPassengers();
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
