package dev.agartha.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Brings a boss saved in a world from before its health was raised up to the new health. */
final class BossHealth {
    /** Only a mob that still has exactly the {@code old} maximum changes; it keeps its share of health. */
    static void raise(LivingEntity mob, double old, double now) {
        var attribute = mob.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null || attribute.getBaseValue() != old) return;
        float share = mob.getHealth() / mob.getMaxHealth();
        attribute.setBaseValue(now);
        mob.setHealth(share * mob.getMaxHealth());
    }

    private BossHealth() {}
}
