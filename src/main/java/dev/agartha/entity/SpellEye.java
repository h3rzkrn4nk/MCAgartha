package dev.agartha.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Far Eye's point of view: an unseen eye the caster looks through until the vision ends. */
public final class SpellEye extends SpellConstruct {
    /** The caster keeps walking while looking through this eye (the Seeker lesson). */
    private static final EntityDataAccessor<Boolean> FREE_BODY =
            SynchedEntityData.defineId(SpellEye.class, EntityDataSerializers.BOOLEAN);

    public SpellEye(EntityType<? extends SpellEye> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FREE_BODY, false);
    }

    public void freeTheBody() {
        entityData.set(FREE_BODY, true);
    }

    public boolean freeBody() {
        return entityData.get(FREE_BODY);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        // The vision itself is kept by GlyphEvents; the eye only waits out its time.
    }

    @Override
    protected void clientTick() {
    }
}
