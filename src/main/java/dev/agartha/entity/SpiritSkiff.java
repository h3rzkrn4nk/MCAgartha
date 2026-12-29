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
    /** Extra pull the wisp adds each tick on water while the rower presses forward (a boat adds 0.04,
     *  so the Skiff tops out near 15 blocks a second against a boat's 8). */
    public static final float WISP_PULL = 0.035F;
    /** Extra pull backwards (a boat adds 0.005 in reverse, about 1 block a second; the Skiff about 4). */
    public static final float WISP_PULL_BACK = 0.015F;
    /** The top of the thwarts (dev/generators/generate_vessels.py), in blocks. */
    private static final double SEAT_HEIGHT = 0.5;
    private static final RawAnimation FLOAT = RawAnimation.begin().thenLoop("misc.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID owner;
    private boolean forward;
    private boolean backward;

    public SpiritSkiff(EntityType<? extends SpiritSkiff> type, Level level) {
        super(type, level);
    }

    public @Nullable UUID owner() {
        return owner;
    }

    /** A skiff passenger stays seated instead of switching to the swimming pose underwater. */
    @Override
    public boolean shouldRiderSit() {
        return true;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        // As a boat seats its two, but on the Skiff's own thwarts.
        float ahead = getPassengers().size() > 1 && getPassengers().indexOf(passenger) != 0 ? -0.6F : 0.2F;
        return new Vec3(0.0, SEAT_HEIGHT, ahead).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    public void setInput(boolean left, boolean right, boolean up, boolean down) {
        super.setInput(left, right, up, down);
        forward = up && !down;
        backward = down && !up;
    }

    /** The rower's dive input, set by the client each tick: −1 dive (Agartha action key), +1 rise (jump), 0 hold. */
    public static int clientDiveInput;
    /** Whether this client is steering the Skiff under water. */
    private boolean diving;
    /** Inside the boat's own tick, where a boat under water throws its riders off. */
    private boolean boatTick;
    /** Block light of the bubble's glow: it lights the riders and the water around them. */
    public static final int BUBBLE_LIGHT = 12;
    /** The waterlogged light block the bubble keeps at its riders' seat (server side; saved). */
    private @Nullable net.minecraft.core.BlockPos lightPos;

    @Override
    public void tick() {
        // The rower's client moves the Skiff; the wisp's pull is part of that motion.
        if (level().isClientSide() && isControlledByLocalInstance() && (forward || backward) && isVehicle() && isInWater()) {
            float pull = forward ? WISP_PULL : -WISP_PULL_BACK;
            setDeltaMovement(getDeltaMovement().add(
                    Mth.sin(-getYRot() * Mth.DEG_TO_RAD) * pull, 0.0, Mth.cos(getYRot() * Mth.DEG_TO_RAD) * pull));
        }
        // An empty Skiff under water hovers where it is (a boat would sink), so a thrown-off rider can swim back in.
        // Read the water directly: right after loading, the entity's own under-water flag isn't set yet.
        boolean hover = !isVehicle() && hullSubmerged() && isControlledByLocalInstance();
        double hoverY = getY();
        boatTick = true;
        try {
            super.tick();
        } finally {
            boatTick = false;
        }
        if (hover && !isRemoved() && !isVehicle() && hullSubmerged()) {
            setPos(getX(), hoverY, getZ());
            setDeltaMovement(getDeltaMovement().multiply(0.8, 0.0, 0.8));
        }
        if (level().isClientSide() && isControlledByLocalInstance() && isVehicle()) dive();
        if (level() instanceof ServerLevel server && isUnderWater() && isVehicle()) underwater(server);
        if (level() instanceof ServerLevel && !isRemoved()) bubbleLight();
        if (level() instanceof ServerLevel server && tickCount % 40 == 0 && isSuperseded(server)) {
            dismiss(server);
            return;
        }
        if (level().isClientSide() && random.nextInt(4) == 0) {
            level().addParticle(AgarthaMagic.SPELL_LIGHT.get(), getRandomX(0.8), getY() + 0.6, getRandomZ(0.8),
                    0.0, 0.01, 0.0);
        }
    }

    /** Diving: the rower's client steers it down (Agartha action key) and up (jump) under water.
     *  Anyone can dive (no Path needed since 3.0.0.0); it needs 3 blocks of water below and Vril,
     *  and out of Vril it floats back up on its own. */
    private void dive() {
        if (!(getControllingPassenger() instanceof Player rower)) return;
        dev.agartha.vril.VrilData data = rower.getData(AgarthaAttachments.VRIL);
        boolean able = data.vril() > 0F || rower.getAbilities().instabuild;
        int input = clientDiveInput;
        if (!diving) {
            // Already under water (the world was reloaded, or the rower climbed back in after one):
            // the dive carries on; the flag lives only on this client and isn't saved.
            if (isUnderWater() || input < 0 && able && isInWater() && !isInLava()
                    && waterBelow() >= dev.agartha.vril.VrilBalance.SKIFF_DIVE_MIN_DEPTH) {
                diving = true;
            } else return;
        }
        if (!isInWater() && !isUnderWater()) {
            diving = false;
            return;
        }
        // The boat's own float keeps lifting it (up to ~0.035 a tick at the surface, ~0.005 below),
        // which a gentle push never beat: the Skiff bobbed and never went under. While diving it
        // carries no vertical speed of its own; the dive sets the climb or sink outright.
        double vy = !able ? 0.15 : input < 0 ? -0.35 : input > 0 ? 0.30 : -0.005;
        if (vy > 0 && !isUnderWater()) {
            diving = false; // surfaced
            return;
        }
        net.minecraft.world.phys.Vec3 motion = getDeltaMovement();
        setDeltaMovement(motion.x, 0.0, motion.z);
        double speed = 0.12 * dev.agartha.vril.VrilBalance.SKIFF_DIVE_SPEED * (forward ? 1.0 : backward ? -0.5 : 0.0);
        net.minecraft.world.phys.Vec3 push = new net.minecraft.world.phys.Vec3(
                Mth.sin(-getYRot() * Mth.DEG_TO_RAD) * speed, vy, Mth.cos(getYRot() * Mth.DEG_TO_RAD) * speed);
        move(net.minecraft.world.entity.MoverType.SELF, push);
        if (random.nextInt(3) == 0) {
            level().addParticle(net.minecraft.core.particles.ParticleTypes.BUBBLE, getRandomX(1.0), getY() + 1.2,
                    getRandomZ(1.0), 0, 0.05, 0);
        }
    }

    /** The bubble's real light: while the hull is under water, an invisible waterlogged light block
     *  sits in the still water at the riders' seat (or the hull's own block), moving with the Skiff.
     *  It turns back into water when the Skiff surfaces, moves on, or is removed. The new light goes
     *  in before the old one goes out, so moving doesn't flicker. */
    private void bubbleLight() {
        net.minecraft.core.BlockPos at = hullSubmerged() ? lightSpot() : null;
        if (at != null && at.equals(lightPos)) return;
        net.minecraft.core.BlockPos old = lightPos;
        lightPos = null;
        if (at != null) {
            level().setBlock(at, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, BUBBLE_LIGHT)
                    .setValue(net.minecraft.world.level.block.LightBlock.WATERLOGGED, true), 3);
            lightPos = at.immutable();
        }
        if (old != null) restoreWater(old);
    }

    /** The seat's block, else the hull's: still water (a source block) or the light already there. */
    private @Nullable net.minecraft.core.BlockPos lightSpot() {
        net.minecraft.core.BlockPos seat = net.minecraft.core.BlockPos.containing(getX(), getY() + 1.0, getZ());
        for (net.minecraft.core.BlockPos spot : new net.minecraft.core.BlockPos[]{seat, blockPosition()}) {
            if (spot.equals(lightPos)) return spot;
            var state = level().getBlockState(spot);
            if (state.is(net.minecraft.world.level.block.Blocks.WATER) && state.getFluidState().isSource()) return spot;
        }
        return null;
    }

    /** Turns this Skiff's light block back into still water. */
    private void restoreWater(net.minecraft.core.BlockPos pos) {
        var state = level().getBlockState(pos);
        if (state.is(net.minecraft.world.level.block.Blocks.LIGHT)) {
            level().setBlock(pos, state.getValue(net.minecraft.world.level.block.LightBlock.WATERLOGGED)
                    ? net.minecraft.world.level.block.Blocks.WATER.defaultBlockState()
                    : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** Destroyed, dismissed or broken: the light goes with it. Unloading keeps it (its position is saved). */
    @Override
    public void onRemovedFromLevel() {
        RemovalReason reason = getRemovalReason();
        if (!level().isClientSide() && reason != null && reason.shouldDestroy() && lightPos != null) {
            restoreWater(lightPos);
            lightPos = null;
        }
        super.onRemovedFromLevel();
    }

    /** Whether water stands above the Skiff's hull, read from the blocks rather than the entity's flags. */
    private boolean hullSubmerged() {
        return level().getFluidState(net.minecraft.core.BlockPos.containing(getX(), getY() + getBbHeight() + 0.1, getZ()))
                .is(net.minecraft.tags.FluidTags.WATER);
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
     *  pays {@link dev.agartha.vril.VrilBalance#SKIFF_DIVE_VRIL_PER_SECOND} Vril a second. When the
     *  bound player runs out of Vril (or is gone), the bubble bursts and the
     *  riders are thrown off where they are. */
    private void underwater(ServerLevel server) {
        if (!ownerCanDive(server)) {
            ejectPassengers();
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE, getX(), getY() + 1.0, getZ(),
                    30, 0.9, 0.7, 0.9, 0.05);
            return;
        }
        for (var e : getPassengers()) {
            e.setAirSupply(e.getMaxAirSupply());
            if (e instanceof net.minecraft.server.level.ServerPlayer rider) {
                dev.agartha.quest.QuestEvents.fire(rider, dev.agartha.quest.QuestEvents.SKIFF_DIVED);
            }
        }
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

    /** Whether the bound player is online and has Vril left (or is in creative). */
    private boolean ownerCanDive(ServerLevel server) {
        if (owner == null) return false;
        Player player = server.getServer().getPlayerList().getPlayer(owner);
        if (player == null) return false;
        dev.agartha.vril.VrilData data = dev.agartha.vril.Spells.data(player);
        return data.vril() > 0F || player.getAbilities().instabuild;
    }

    /** A diving Skiff keeps its riders (a boat under water would throw them off) while its owner can dive. */
    @Override
    public void ejectPassengers() {
        if (boatTick && isUnderWater() && !isRemoved() && level() instanceof ServerLevel server && ownerCanDive(server)) return;
        super.ejectPassengers();
    }

    /** A boat under water for 3 seconds refuses riders; a Skiff takes them back under water —
     *  but only while it can keep its bubble. With the bound player out of Vril (or Deep skiff),
     *  a submerged Skiff takes no riders: boarding there would drop them into open water. */
    @Override
    public net.minecraft.world.InteractionResult interact(Player player, net.minecraft.world.InteractionHand hand) {
        net.minecraft.world.InteractionResult result = super.interact(player, hand);
        if (result != net.minecraft.world.InteractionResult.PASS || player.isSecondaryUseActive() || !isInWater()
                || !canAddPassenger(player)) return result;
        if (level().isClientSide()) return net.minecraft.world.InteractionResult.SUCCESS;
        if (level() instanceof ServerLevel server && hullSubmerged() && !ownerCanDive(server)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        return player.startRiding(this) ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.PASS;
    }

    /** A boat takes no riders while its hull is under water; the Skiff does, so a diver can get back in. */
    @Override
    protected boolean canAddPassenger(net.minecraft.world.entity.Entity passenger) {
        return getPassengers().size() < getMaxPassengers();
    }

    /** The wisp pulls the Skiff: no oars, so no rowing sound. */
    @Override
    protected @Nullable net.minecraft.sounds.SoundEvent getPaddleSound() {
        return null;
    }

    /** Broken: the wisp flies off and nothing drops. The binding calls a new Skiff. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (!(level() instanceof ServerLevel level)) return false;
        level.sendParticles(AgarthaMagic.SPELL_LIGHT.get(), getX(), getY() + 0.5, getZ(), 24, 0.6, 0.3, 0.6, 0.04);
        level.playSound(null, blockPosition(), dev.agartha.registry.AgarthaSounds.voice("spirit_skiff", "vanish"), SoundSource.NEUTRAL, 0.7F, 1.0F);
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
        output.storeNullable("light_pos", net.minecraft.core.BlockPos.CODEC, lightPos);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        Optional<UUID> saved = input.read("owner", UUIDUtil.CODEC);
        owner = saved.orElse(null);
        lightPos = input.read("light_pos", net.minecraft.core.BlockPos.CODEC).orElse(null);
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
