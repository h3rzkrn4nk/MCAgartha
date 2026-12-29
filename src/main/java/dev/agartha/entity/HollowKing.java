package dev.agartha.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** The throne hall seats the King and the fight drives him. Sync only action changes, including their start for late viewers. */
public final class HollowKing extends HollowedCaster {
    public enum Action { RISE, WATCH, SUMMON, SIPHON, QUAKE, BOLT, FORK, CLEAVE, STRIKE, SWEEP, SIT }

    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(HollowKing.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(HollowKing.class, EntityDataSerializers.LONG);

    public HollowKing(EntityType<? extends HollowKing> type, Level level) {
        super(type, level);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, Action.WATCH.ordinal());
        builder.define(START, 0L);
    }

    public void animate(Action action) {
        if (entityData.get(ACTION) == action.ordinal()) return;
        entityData.set(ACTION, action.ordinal());
        entityData.set(START, level().getGameTime());
    }

    /** He waits on his throne in every difficulty; the hall and the fight decide when he goes. */
    @Override public void checkDespawn() {}

    public Action action() { return Action.values()[entityData.get(ACTION)]; }
    public long actionAge() { return level().getGameTime() - entityData.get(START); }

    @Override
    protected String voiceName() {
        return "hollow_king";
    }
}
