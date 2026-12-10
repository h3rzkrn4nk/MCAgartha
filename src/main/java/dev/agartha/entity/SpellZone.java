package dev.agartha.entity;

import dev.agartha.vril.GlyphEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Linger: a zone of radius 3 that applies its Effect again at 25% strength every second for 6 s. */
public final class SpellZone extends SpellConstruct {
    public static final int LIFETIME = 6 * 20;
    public static final double RADIUS = 3;

    public SpellZone(EntityType<? extends SpellZone> type, Level level) {
        super(type, level);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (tickCount % 20 != 0) return;
        GlyphEffects.area(cast(level, "zone"), position(), RADIUS, magnitude, this);
    }

    @Override
    protected void clientTick() {
        for (int i = 0; i < 5; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * RADIUS;
            level().addParticle(dev.agartha.vril.Spells.particleFor(effect()), getX() + Math.cos(a) * r, getY() + 0.1,
                    getZ() + Math.sin(a) * r, 0, 0.03, 0);
        }
    }
}
