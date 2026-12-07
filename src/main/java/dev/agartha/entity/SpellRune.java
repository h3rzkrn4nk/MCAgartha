package dev.agartha.entity;

import dev.agartha.vril.GlyphEffects;
import dev.agartha.vril.SpellCast;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * Rune: a spell inscribed on a block face. It goes off when a living thing the Effect may hit
 * comes within 1.5 blocks, or by itself when its time runs out, then acts as a Ring of radius 3
 * around itself at ×1.25. It fades if its caster leaves.
 */
public final class SpellRune extends SpellConstruct {
    public static final int LIFETIME = 60 * 20;
    /** Rune 10: a rune waits three minutes. */
    public static final int LIFETIME_LEVELLED = 3 * 60 * 20;
    public static final double TRIGGER = 1.5;
    /** How long a re-armed rune (Rune 5) stays quiet before it can go off again. */
    public static final int REARM_TICKS = 40;
    /** Times the rune goes off before it is spent (2 from Rune 5). */
    private int charges = 1;
    private int quietUntil;

    public SpellRune(EntityType<? extends SpellRune> type, Level level) {
        super(type, level);
    }

    public void setCharges(int charges) {
        this.charges = Math.max(1, charges);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (tickCount % 20 == 0 && (caster == null || level.getServer().getPlayerList().getPlayer(caster) == null
                || level.getServer().getPlayerList().getPlayer(caster).level() != level)) {
            fade();
            return;
        }
        if (tickCount < Math.max(10, quietUntil) || tickCount % 4 != 0) return;
        SpellCast cast = cast(level, "rune");
        boolean near = !level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TRIGGER),
                e -> e.isAlive() && !e.isSpectator() && GlyphEffects.mayHit(cast, e, true)).isEmpty();
        if (near) trigger(level);
    }

    @Override
    public void fade() {
        if (ticksLeft <= 0 && level() instanceof ServerLevel level && !isRemoved()) {
            trigger(level);
            return;
        }
        super.fade();
    }

    private void trigger(ServerLevel level) {
        if (isRemoved()) return;
        SpellCast cast = cast(level, "rune");
        if (--charges > 0 && ticksLeft > 0) {
            quietUntil = tickCount + REARM_TICKS;
        } else {
            discard();
        }
        GlyphEffects.area(cast, position().add(0, 0.5, 0), 3 * cast.radiusFactor(), magnitude, this);
        GlyphEffects.linger(cast, position());
    }

    @Override
    protected void clientTick() {
        double a = tickCount * 0.3;
        for (int k = 0; k < 3; k++) {
            double b = a + k * Math.PI * 2 / 3;
            level().addParticle(dev.agartha.vril.Spells.particleFor(effect()), getX() + Math.cos(b) * 0.5, getY() + 0.05,
                    getZ() + Math.sin(b) * 0.5, 0, 0.015, 0);
        }
    }
}
