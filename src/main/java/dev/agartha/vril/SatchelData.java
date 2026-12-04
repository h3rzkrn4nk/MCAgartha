package dev.agartha.vril;

import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

/**
 * The Wayfarer's Satchel (design §6): a Vril-bound pack stored on the player, kept on death.
 * It always holds {@link VrilBalance#SATCHEL_MAX_SLOTS} slots; the menu shows as many as the
 * player's Wayfarer tier opens ({@link VrilBalance#satchelSlots}). Items in slots a lower tier
 * hides stay stored and come back when the tier does. Server only; never synced.
 */
public final class SatchelData implements ValueIOSerializable {
    private final NonNullList<ItemStack> items = NonNullList.withSize(VrilBalance.SATCHEL_MAX_SLOTS, ItemStack.EMPTY);

    public NonNullList<ItemStack> items() {
        return items;
    }

    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public void serialize(ValueOutput output) {
        ContainerHelper.saveAllItems(output, items);
    }

    @Override
    public void deserialize(ValueInput input) {
        for (int i = 0; i < items.size(); i++) items.set(i, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
    }
}
