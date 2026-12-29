package dev.agartha.registry;

import net.minecraft.world.level.block.SoundType;
import net.neoforged.neoforge.common.util.DeferredSoundType;

/** How Agartha's own materials sound underfoot and under a pickaxe. */
public final class AgarthaSoundTypes {
    public static final SoundType CRYSTAL = type("crystal");
    public static final SoundType HOLLOWED = type("hollowed");
    public static final SoundType BRONZE = type("bronze");

    private AgarthaSoundTypes() {
    }

    private static SoundType type(String material) {
        String name = "block." + material + ".";
        return new DeferredSoundType(1F, 1F, AgarthaSounds.holder(name + "break"), AgarthaSounds.holder(name + "step"),
                AgarthaSounds.holder(name + "place"), AgarthaSounds.holder(name + "hit"), AgarthaSounds.holder(name + "fall"));
    }
}
