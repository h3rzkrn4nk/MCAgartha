package dev.agartha.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Far Eye's point of view: an unseen eye the caster looks through until the vision ends. */
public final class SpellEye extends SpellConstruct {
    public SpellEye(EntityType<? extends SpellEye> type, Level level) {
        super(type, level);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        // The vision itself is kept by GlyphEvents; the eye only waits out its time.
    }

    @Override
    protected void clientTick() {
    }
}
