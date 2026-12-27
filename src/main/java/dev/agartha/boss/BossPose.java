package dev.agartha.boss;

import dev.agartha.crossing.AgarthaAttachments;
import net.minecraft.world.entity.Mob;

public enum BossPose {
    // Synced by ordinal: add new poses only at the end.
    NONE, IDLE, CHARGE, DIVE, DOWN, SHROUD, ENRAGED;

    public static BossPose of(Mob mob) {
        var key = AgarthaAttachments.BOSS_POSE.get();
        return mob.hasData(key) ? mob.getData(key) : NONE;
    }

    void apply(Mob mob) {
        if (of(mob) != this) mob.setData(AgarthaAttachments.BOSS_POSE.get(), this);
    }
}
