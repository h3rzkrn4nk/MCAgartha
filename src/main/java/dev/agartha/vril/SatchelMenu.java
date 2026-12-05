package dev.agartha.vril;

import dev.agartha.registry.AgarthaMagic;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Wayfarer's Satchel menu: one to three rows of the player's {@link SatchelData}, laid out
 * like a chest so the vanilla chest background fits. Its slots refuse items that may not go
 * inside container items (shulker boxes), as a bundle does.
 */
public final class SatchelMenu extends AbstractContainerMenu {
    private final Container satchel;
    private final int rows;

    /** Client side: the rows come from the opening packet. */
    public static SatchelMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf extra) {
        int rows = Math.clamp(extra.readVarInt(), 1, VrilBalance.SATCHEL_MAX_SLOTS / 9);
        return new SatchelMenu(containerId, inventory, new SimpleContainer(rows * 9), rows);
    }

    public SatchelMenu(int containerId, Inventory inventory, Container satchel, int rows) {
        super(AgarthaMagic.SATCHEL_MENU.get(), containerId);
        checkContainerSize(satchel, rows * 9);
        this.satchel = satchel;
        this.rows = rows;
        satchel.startOpen(inventory.player);
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < 9; x++) {
                addSlot(new SatchelSlot(satchel, x + y * 9, 8 + x * 18, 18 + y * 18));
            }
        }
        int invTop = 18 + rows * 18 + 13;
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 9; x++) {
                addSlot(new net.minecraft.world.inventory.Slot(inventory, x + y * 9 + 9, 8 + x * 18, invTop + y * 18));
            }
        }
        for (int x = 0; x < 9; x++) {
            addSlot(new net.minecraft.world.inventory.Slot(inventory, x, 8 + x * 18, invTop + 58));
        }
    }

    public int rows() {
        return rows;
    }

    @Override
    public boolean stillValid(Player player) {
        return satchel.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            int satchelEnd = rows * 9;
            if (slotIndex < satchelEnd) {
                if (!moveItemStackTo(stack, satchelEnd, slots.size(), true)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 0, satchelEnd, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return moved;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        satchel.stopOpen(player);
    }

    /** A satchel slot: anything that could go inside a bundle or shulker box, nothing else. */
    static final class SatchelSlot extends Slot {
        SatchelSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.canFitInsideContainerItems();
        }
    }
}
