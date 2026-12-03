package dev.agartha.item;

import dev.agartha.registry.AgarthaItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import org.jspecify.annotations.Nullable;

/**
 * The Winged Vael Chestplate made at an anvil: a Vael chestplate on the left, an elytra on
 * the right. Like the crafting recipe, the chestplate keeps its enchantments, damage and
 * other components; the elytra is used up. The name field renames it as anvils do.
 */
public final class VaelWingAnvil {
    /** Levels for fitting the wings. */
    static final int XP_COST = 5;

    enum NameChange { KEEP, SET, CLEAR }

    private VaelWingAnvil() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VaelWingAnvil::onAnvilUpdate);
    }

    /** What the anvil's name field does to the result, as vanilla anvils decide it: a blank
     *  field clears a custom name, a changed one sets it, anything else keeps the name. */
    static NameChange nameChange(@Nullable String field, String currentName, boolean hasCustomName) {
        if (field == null) return NameChange.KEEP;
        if (StringUtil.isBlank(field)) return hasCustomName ? NameChange.CLEAR : NameChange.KEEP;
        return field.equals(currentName) ? NameChange.KEEP : NameChange.SET;
    }

    /** Levels charged: the fitting, plus one for a rename as vanilla charges. */
    static int xpCost(NameChange change) {
        return XP_COST + (change == NameChange.KEEP ? 0 : 1);
    }

    private static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (!left.is(AgarthaItems.VAEL_CHESTPLATE.get()) || !right.is(Items.ELYTRA)) return;
        ItemStack result = left.transmuteCopy(AgarthaItems.VAEL_WINGED_CHESTPLATE.get(), 1);
        NameChange change = nameChange(event.getName(), left.getHoverName().getString(),
                left.has(DataComponents.CUSTOM_NAME));
        switch (change) {
            case SET -> result.set(DataComponents.CUSTOM_NAME, Component.literal(event.getName()));
            case CLEAR -> result.remove(DataComponents.CUSTOM_NAME);
            case KEEP -> { }
        }
        event.setOutput(result);
        event.setXpCost(xpCost(change));
        event.setMaterialCost(1);
    }
}
