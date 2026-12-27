package dev.agartha.item;

import dev.agartha.registry.AgarthaItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Two-handed weapons (King's Executioner, Sunblade) keep the offhand empty while wielded, including
 * between inventory updates. The offhand item is stowed in the inventory, and goes back to the offhand
 * once the weapon is put away, if it is still where it was stowed.
 */
public final class ExecutionerHands {
    private ExecutionerHands() {}

    /** Where the stowed offhand item went: its slot and item, to find it again. */
    private static final String STOWED = "agartha_stowed_offhand";

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(PlayerTickEvent.Pre.class, event -> {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            if (occupied(player)) stow(player);
            else if (!twoHanded(player.getMainHandItem())) restore(player);
        });
        bus.addListener(EventPriority.HIGHEST, AttackEntityEvent.class, event -> {
            if (!occupied(event.getEntity())) return;
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player)
                player.displayClientMessage(Component.translatable("message.agartha.executioner.full",
                        player.getMainHandItem().getHoverName()), true);
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickItem.class, e -> {
            if (blocked(e)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, e -> {
            if (blocked(e)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteract.class, e -> {
            if (blocked(e)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteractSpecific.class, e -> {
            if (blocked(e)) e.setCanceled(true);
        });
    }

    public static boolean twoHanded(ItemStack stack) {
        return stack.is(AgarthaItems.KINGS_EXECUTIONER.get()) || stack.is(AgarthaItems.SUNBLADE.get());
    }

    private static boolean blocked(PlayerInteractEvent event) {
        return event.getHand() == InteractionHand.OFF_HAND && occupied(event.getEntity());
    }

    private static boolean occupied(Player player) {
        return twoHanded(player.getMainHandItem()) && !player.getOffhandItem().isEmpty();
    }

    private static void stow(ServerPlayer player) {
        if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND) player.stopUsingItem();
        int slot = stowSlot(player.getInventory());
        if (slot < 0) {
            if (player.tickCount % 40 == 0) player.displayClientMessage(Component.translatable(
                    "message.agartha.executioner.full", player.getMainHandItem().getHoverName()), true);
            return;
        }
        ItemStack held = player.getOffhandItem();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.getInventory().setItem(slot, held);
        CompoundTag stowed = new CompoundTag();
        stowed.putInt("slot", slot);
        stowed.putString("item", BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
        player.getPersistentData().put(STOWED, stowed);
        player.displayClientMessage(Component.translatable("message.agartha.executioner.stowed",
                player.getMainHandItem().getHoverName()), true);
    }

    /** Puts the stowed item back in the empty offhand, if it is still in its slot (and not the one in hand). */
    private static void restore(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(STOWED)) return;
        CompoundTag stowed = data.getCompound(STOWED);
        data.remove(STOWED);
        if (!player.getOffhandItem().isEmpty()) return;
        Inventory inventory = player.getInventory();
        int slot = stowed.contains("slot") ? stowed.getInt("slot") : -1;
        if (slot < 0 || slot >= Inventory.INVENTORY_SIZE || slot == inventory.selected) return;
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()
                .equals(stowed.getString("item"))) return;
        inventory.setItem(slot, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
    }

    /** A free slot for the offhand item: the main inventory first, so the hotbar stays as it was. */
    static int stowSlot(Inventory inventory) {
        for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++) {
            if (inventory.getItem(slot).isEmpty()) return slot;
        }
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (slot != inventory.selected && inventory.getItem(slot).isEmpty()) return slot;
        }
        return -1;
    }
}
