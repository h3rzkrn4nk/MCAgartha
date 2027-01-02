package dev.agartha.entity;

import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaFlora;
import dev.agartha.world.Wind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * A galewood tumbleweed on its way: the wind rolls it over the ground, it bounces, hops over steps and swims, and after half a
 * minute or so it comes to rest and is a plant again. A blow breaks it, and it drops itself.
 */
public final class Tumbleweed extends Entity {
    public static final float RADIUS = 0.42F;
    private static final int MAX_AGE = 2400;

    /** How far it has turned, for the renderer. */
    public final Quaternionf turned = new Quaternionf(), turnedBefore = new Quaternionf();
    private int age, rest = 600, stuck;

    public Tumbleweed(EntityType<? extends Tumbleweed> type, Level level) {
        super(type, level);
    }

    /** The wind lifts the plant off the ground. */
    public static Tumbleweed loose(ServerLevel level, BlockPos pos, BlockState state) {
        Tumbleweed weed = new Tumbleweed(AgarthaEntities.TUMBLEWEED.get(), level);
        weed.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        weed.rest = 400 + level.getRandom().nextInt(600);
        weed.setDeltaMovement(Wind.at(level).add(0, 0.22, 0));
        level.setBlock(pos, state.getFluidState().createLegacyBlock(), 3);
        level.addFreshEntity(weed);
        return weed;
    }

    private static BlockState plant() {
        return AgarthaFlora.block("galewood_tumbleweed").defaultBlockState();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {}

    @Override
    protected double getDefaultGravity() {
        return 0.03;
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        boolean settling = age > rest && onGround();
        Vec3 motion = getDeltaMovement(), wind = Wind.at(level());
        if (isInWater()) {
            motion = new Vec3(motion.x * 0.95 + wind.x * 0.02, Math.min(0.08, motion.y * 0.8 + 0.04), motion.z * 0.95 + wind.z * 0.02);
        } else {
            // Rolling on, it is slowed towards the middle of a block; else the wind takes it, more so in the air.
            Vec3 aim = settling ? Vec3.atBottomCenterOf(blockPosition()).subtract(position()).multiply(0.2, 0, 0.2) : wind;
            double grip = settling ? 0.2 : onGround() ? 0.05 : 0.08;
            motion = new Vec3(Mth.lerp(grip, motion.x, aim.x), motion.y * 0.98 - getGravity(), Mth.lerp(grip, motion.z, aim.z));
        }
        setDeltaMovement(motion);
        double fall = motion.y;
        move(MoverType.SELF, motion);
        applyEffectsFromBlocks();
        if (level() instanceof ServerLevel server) roll(server, fall);
        else turn();
    }

    private void roll(ServerLevel level, double fall) {
        if (isInLava() || isOnFire() || age > MAX_AGE || getY() < level.getMinY()) {
            shatter(level, false);
            return;
        }
        boolean blocked = horizontalCollision;
        stuck = blocked ? stuck + 1 : Math.max(0, stuck - 1);
        // In a corner it soon gives up.
        if (stuck > 60) rest = Math.min(rest, age);
        if (!onGround()) return;
        if (age > rest) {
            settle(level);
            return;
        }
        double hop = blocked ? 0.3 : fall < -0.15 ? -fall * 0.5 : random.nextInt(9) == 0 ? 0.1 + random.nextDouble() * 0.12 : 0;
        if (hop == 0) return;
        setDeltaMovement(getDeltaMovement().multiply(1, 0, 1).add(0, hop, 0));
        needsSync = true;
        if (hop > 0.14 && random.nextInt(3) == 0) playSound(plant().getSoundType().getStepSound(), 0.25F, 1.3F + random.nextFloat() * 0.3F);
    }

    private void settle(ServerLevel level) {
        BlockPos pos = blockPosition();
        if (Vec3.atBottomCenterOf(pos).subtract(position()).horizontalDistanceSqr() > 0.01 && age < rest + 60) return;
        BlockState plant = plant(), here = level.getBlockState(pos);
        if (here.canBeReplaced() && here.getFluidState().isEmpty() && here.getBlock() != plant.getBlock() && plant.canSurvive(level, pos)) {
            level.setBlock(pos, plant, 3);
            // Rest for 20–40 seconds, or half as long in rain. A random tick can lift it sooner.
            int delay = 400 + random.nextInt(400);
            level.scheduleTick(pos, plant.getBlock(), level.isRaining() ? delay / 2 : delay);
            discard();
        } else {
            rest = age + 60;  // Not here: a little further.
        }
    }

    /** It rolls about the axis across its way, as far as it has come. */
    private void turn() {
        turnedBefore.set(turned);
        double x = getX() - xo, z = getZ() - zo, way = Math.sqrt(x * x + z * z);
        if (way > 1.0E-4 && way < 4) turned.premul(new Quaternionf().rotationAxis((float) (way / RADIUS), (float) (z / way), 0, (float) (-x / way))).normalize();
    }

    private void shatter(ServerLevel level, boolean drop) {
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, blockPosition(), net.minecraft.world.level.block.Block.getId(plant()));
        if (drop && level.getGameRules().get(GameRules.ENTITY_DROPS)) spawnAtLocation(level, getPickResult());
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isRemoved() || isInvulnerableToBase(source)) return false;
        shatter(level, !(source.getEntity() instanceof net.minecraft.world.entity.player.Player player && player.isCreative()));
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(plant().getBlock());
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return !isRemoved();
    }

    @Override
    public boolean causeFallDamage(double distance, float modifier, DamageSource source) {
        return false;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Age", age);
        output.putInt("Rest", rest);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        age = input.getIntOr("Age", 0);
        rest = input.getIntOr("Rest", 600);
    }
}
