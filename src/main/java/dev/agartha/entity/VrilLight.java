package dev.agartha.entity;

import dev.agartha.registry.AgarthaMagic;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * Lantern Glow (design §6): a floating Vril light that follows its caster, or hangs where a
 * Projectile-form Light landed. Real block light comes from an invisible {@code minecraft:light}
 * block kept under it (caves and temples use block light only, §4); the entity owns that block
 * and removes it when it fades, is killed or discarded. Unloading keeps both.
 */
public final class VrilLight extends Entity {
    public static final int LIGHT_LEVEL = 14, WISP_LIGHT_LEVEL = 10;
    private static final double FOLLOW_HEIGHT = 0.6;
    private static final double FOLLOW_SIDE = 0.7;

    private @Nullable UUID owner;
    private int ticksLeft;
    private @Nullable BlockPos lightPos;
    /** Light Mastery I: one level brighter, and it keeps up twice as closely. */
    private boolean bright;

    public VrilLight(EntityType<? extends VrilLight> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static VrilLight following(ServerLevel level, Player owner, int ticks) {
        VrilLight light = new VrilLight(AgarthaMagic.VRIL_LIGHT.get(), level);
        light.owner = owner.getUUID();
        light.ticksLeft = ticks;
        light.setPos(followPoint(owner));
        return light;
    }

    public static VrilLight fixed(ServerLevel level, Vec3 at, int ticks) {
        VrilLight light = new VrilLight(AgarthaMagic.VRIL_LIGHT.get(), level);
        light.ticksLeft = ticks;
        light.setPos(at);
        return light;
    }

    public void setBright(boolean bright) {
        this.bright = bright;
    }

    /** A bound wisp (the Binding): light 10, and it lives as long as it is renewed. */
    private boolean wisp;

    public void setWisp(boolean wisp) {
        this.wisp = wisp;
    }

    public boolean wisp() {
        return wisp;
    }

    /** Keeps the light alive at least {@code ticks} more. */
    public void extend(int ticks) {
        ticksLeft = Math.max(ticksLeft, ticks);
    }

    /** Whether this light follows the player with {@code id}. */
    public boolean follows(UUID id) {
        return id.equals(owner);
    }

    private static Vec3 followPoint(Player owner) {
        Vec3 side = Vec3.directionFromRotation(0F, owner.getYRot() - 90F).scale(FOLLOW_SIDE);
        return new Vec3(owner.getX() + side.x, owner.getEyeY() + FOLLOW_HEIGHT, owner.getZ() + side.z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            if (tickCount % 3 == 0) {
                level().addParticle(AgarthaMagic.SPELL_LIGHT.get(), getX() + (random.nextDouble() - 0.5) * 0.3,
                        getY() + (random.nextDouble() - 0.5) * 0.3, getZ() + (random.nextDouble() - 0.5) * 0.3,
                        0.0, 0.01, 0.0);
            }
            return;
        }
        if (--ticksLeft <= 0) {
            discard();
            return;
        }
        if (owner != null) {
            Player player = level().getPlayerByUUID(owner);
            if (player == null || !player.isAlive() || player.isSpectator()) {
                discard();
                return;
            }
            Vec3 target = followPoint(player);
            Vec3 now = position();
            setPos(now.add(target.subtract(now).scale(bright ? 0.7 : 0.35)));
        }
        placeLight();
    }

    /** Keeps the light block at this entity's block, moving it as the entity moves. When that block
     *  is solid (a low ceiling, a tunnel wall), the light falls back to the block below, then to the
     *  owner's head and feet: light blocks have no collision, so they can share the player's space.
     *  The new light goes in before the old one goes out, so walking doesn't flicker. */
    private void placeLight() {
        BlockPos at = lightSpot();
        if (at == null || at.equals(lightPos)) return;
        BlockPos old = lightPos;
        level().setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,
                wisp ? WISP_LIGHT_LEVEL : bright ? LIGHT_LEVEL + 1 : LIGHT_LEVEL), 3);
        lightPos = at.immutable();
        if (old != null && level().getBlockState(old).is(Blocks.LIGHT)) {
            level().setBlock(old, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private @Nullable BlockPos lightSpot() {
        java.util.List<BlockPos> spots = new java.util.ArrayList<>(4);
        spots.add(blockPosition());
        spots.add(blockPosition().below());
        Player player = owner == null ? null : level().getPlayerByUUID(owner);
        if (player != null) {
            spots.add(BlockPos.containing(player.getEyePosition()));
            spots.add(player.blockPosition());
        }
        // A bolt that struck a wall sits inside it: shine from the open block beside it instead.
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            spots.add(blockPosition().relative(side));
        }
        for (BlockPos spot : spots) {
            if (spot.equals(lightPos)) return spot;
            BlockState there = level().getBlockState(spot);
            if (there.isAir()) return spot;
        }
        return null;
    }

    private void clearLight() {
        if (lightPos != null && level().getBlockState(lightPos).is(Blocks.LIGHT)) {
            level().setBlock(lightPos, Blocks.AIR.defaultBlockState(), 3);
        }
        lightPos = null;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide() && reason.shouldDestroy()) {
            clearLight();
            // A following light that ends early (its owner left the dimension) takes its glow along.
            if (owner != null && ticksLeft > 1 && level().getServer() != null) {
                Player player = level().getServer().getPlayerList().getPlayer(owner);
                if (player != null) player.removeEffect(AgarthaMagic.LANTERN_GLOW);
            }
        }
        super.remove(reason);
    }

    @Override
    public boolean hurt(DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putInt("ticks_left", ticksLeft);
        output.storeNullable("light_pos", BlockPos.CODEC, lightPos);
        output.putBoolean("bright", bright);
        output.putBoolean("wisp", wisp);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        ticksLeft = input.getIntOr("ticks_left", 0);
        lightPos = input.read("light_pos", BlockPos.CODEC).orElse(null);
        bright = input.getBooleanOr("bright", false);
        wisp = input.getBooleanOr("wisp", false);
    }
}
