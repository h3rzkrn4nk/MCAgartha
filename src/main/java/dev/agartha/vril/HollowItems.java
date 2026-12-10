package dev.agartha.vril;

import dev.agartha.registry.AgarthaVrilItems;
import net.minecraft.world.entity.player.Player;

/** The Hollow-touched items (Focuses and Items.md, "Hollow items"). */
public final class HollowItems {
    private HollowItems() {
    }

    /** Whether {@code player} wears the Hollowbone Charm (in the off hand). */
    public static boolean charmWorn(Player player) {
        return player.getOffhandItem().is(AgarthaVrilItems.HOLLOWBONE_CHARM.get());
    }
}
