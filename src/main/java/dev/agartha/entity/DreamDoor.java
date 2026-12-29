package dev.agartha.entity;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.crossing.AgarthaCrossing;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;

/**
 * The Return ritual's Dream Door (Rituals.md, "Return"): open beside the bowl for a minute.
 * Stepping in starts the return crossing to the paired Maw, as falling into the Maw would; anyone
 * can follow while it is open. Its second form leads home instead: to the walker's spawn point.
 */
public final class DreamDoor extends SpellConstruct {
    private static final String COOLDOWN = "agartha.dream_door_cooldown";
    private boolean home;

    public DreamDoor(EntityType<? extends DreamDoor> type, Level level) {
        super(type, level);
    }

    public static DreamDoor open(ServerLevel level, BlockPos at, ServerPlayer opener, boolean home, int ticks) {
        DreamDoor door = new DreamDoor(AgarthaMagic.DREAM_DOOR.get(), level);
        door.caster = opener.getUUID();
        door.ticksLeft = ticks;
        door.home = home;
        door.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(door);
        level.playSound(null, at, AgarthaSounds.cue("dream.enter"), SoundSource.BLOCKS, 0.6F, 1F);
        return door;
    }

    public boolean home() {
        return home;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        long now = level.getGameTime();
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox(),
                p -> p.isAlive() && !p.isPassenger() && !p.isSpectator())) {
            if ((p.getPersistentData().contains(COOLDOWN, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? p.getPersistentData().getLong(COOLDOWN) : 0L) > now) continue;
            p.getPersistentData().putLong(COOLDOWN, now + 100);
            level.playSound(null, blockPosition(), AgarthaSounds.cue("dream.enter"), SoundSource.PLAYERS, 0.4F, 1.15F);
            if (home) {
                DimensionTransition to = p.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
                p.changeDimension(to);
            } else if (!AgarthaCrossing.crossFromHere(p)) {
                p.displayClientMessage(Component.translatable("message.agartha.ritual.door_shut"), true);
            }
        }
    }

    @Override
    protected void clientTick() {
        for (int i = 0; i < 4; i++) {
            level().addParticle(ParticleTypes.PORTAL, getRandomX(0.5), getY() + random.nextDouble() * 2.2,
                    getRandomZ(0.5), (random.nextDouble() - 0.5) * 0.4, 0, (random.nextDouble() - 0.5) * 0.4);
        }
        if (tickCount % 3 == 0) {
            double a = tickCount * 0.2;
            level().addParticle(ParticleTypes.END_ROD, getX() + Math.cos(a) * 0.55, getY() + 1.1 + Math.sin(a) * 1.05,
                    getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.putBoolean("home", home);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        home = input.getBooleanOr("home", false);
    }
}
