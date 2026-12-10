package dev.agartha.entity;

import dev.agartha.vril.SpellCast;
import dev.agartha.vril.Spells;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import javax.annotation.Nullable;

/**
 * A spell that stays in the world for a while (Rune, Linger zone, Barrier, Gate): it carries its
 * caster, Effect, strength and Modifiers, counts down and fades. Drawn by particles only.
 */
public abstract class SpellConstruct extends Entity {
    private static final EntityDataAccessor<String> EFFECT =
            SynchedEntityData.defineId(SpellConstruct.class, EntityDataSerializers.STRING);
    protected @Nullable UUID caster;
    protected float magnitude;
    protected int mods;
    protected int ticksLeft;

    protected SpellConstruct(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void setup(SpellCast cast, float magnitude, int ticks) {
        caster = cast.casterId();
        entityData.set(EFFECT, cast.effect());
        this.magnitude = magnitude;
        mods = cast.mods();
        ticksLeft = ticks;
    }

    public String effect() {
        return entityData.get(EFFECT);
    }

    public @Nullable UUID caster() {
        return caster;
    }

    /** The cast this construct carries, rebuilt for {@code form}. */
    protected SpellCast cast(ServerLevel level, String form) {
        ServerPlayer player = caster == null ? null : level.getServer().getPlayerList().getPlayer(caster);
        return new SpellCast(level, player, caster == null ? new UUID(0, 0) : caster, form, effect(), magnitude, mods);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(EFFECT, "");
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            clientTick();
            return;
        }
        if (--ticksLeft <= 0) {
            fade();
            return;
        }
        serverTick((ServerLevel) level());
    }

    protected void clientTick() {
        if (tickCount % 2 == 0) {
            level().addParticle(Spells.particleFor(effect()), getRandomX(0.6), getY() + 0.1 + random.nextDouble() * 0.6,
                    getRandomZ(0.6), 0, 0.03, 0);
        }
    }

    protected abstract void serverTick(ServerLevel level);

    /** Ends the construct (time up, dispelled or shattered). */
    public void fade() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            level.sendParticles(Spells.particleFor(effect()), getX(), getY() + 0.5, getZ(), 30, 0.45, 0.45, 0.45, 0.05);
        }
        discard();
    }

    @Override
    public boolean hurt( DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        output.storeNullable("caster", UUIDUtil.CODEC, caster);
        output.putString("effect", effect());
        output.putFloat("magnitude", magnitude);
        output.putInt("mods", mods);
        output.putInt("ticks_left", ticksLeft);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        caster = input.read("caster", UUIDUtil.CODEC).orElse(null);
        entityData.set(EFFECT, input.getStringOr("effect", ""));
        magnitude = input.getFloatOr("magnitude", 0F);
        mods = input.getIntOr("mods", 0);
        ticksLeft = input.getIntOr("ticks_left", 0);
    }
}
