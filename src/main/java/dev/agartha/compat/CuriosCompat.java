package dev.agartha.compat;

import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;

/**
 * Curios support, loaded only when Curios is ({@link dev.agartha.item.VrilGauntletItem#worn}).
 * Curios is never required: nothing else names its classes.
 */
public final class CuriosCompat {
    private CuriosCompat() {
    }

    /** The first stack of {@code item} worn in any of the player's Curios slots. */
    public static Optional<SlotResult> find(Player player, Item item) {
        var inventory = CuriosApi.getCuriosInventory(player);
        if (inventory.isEmpty()) return Optional.empty();
        // Every slot, cosmetic ones excepted: a Gauntlet worn only for looks casts nothing.
        for (var entry : inventory.get().getCurios().entrySet()) {
            var stacks = entry.getValue().getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                if (!inventory.get().isSlotActive(entry.getKey(), i)) continue;
                ItemStack stack = stacks.getStackInSlot(i);
                if (stack.is(item)) return Optional.of(new SlotResult(new SlotContext(entry.getKey(), player, i, false, true), stack));
            }
        }
        return Optional.empty();
    }

    public static ItemStack stack(Player player, Item item) {
        return find(player, item).map(SlotResult::stack).orElse(ItemStack.EMPTY);
    }

    /** Validation: puts {@code stack} into the player's first {@code slot} Curios slot. Returns "" or why it could not. */
    public static String equip(Player player, String slot, ItemStack stack) {
        var inventory = CuriosApi.getCuriosInventory(player);
        if (inventory.isEmpty()) return "no Curios inventory; player slots " + CuriosApi.getPlayerSlots(player.level()).keySet();
        // A fake player never joins the world, which is when Curios lays out a player's slots.
        if (inventory.get().getCurios().isEmpty()) inventory.get().reset();
        if (inventory.get().getStacksHandler(slot).isEmpty()) return "no " + slot + " slot; has " + inventory.get().getCurios().keySet();
        inventory.get().setEquippedCurio(slot, 0, stack);
        return find(player, stack.getItem()).isPresent() ? "" : "set, but not found in the slot";
    }

    /** Whether the functional slot accepts this stack under Curios' actual validators. */
    public static boolean canEquip(Player player, String slot, ItemStack stack) {
        return CuriosApi.getCuriosInventory(player).flatMap(inventory -> inventory.getStacksHandler(slot))
                .map(handler -> handler.getStacks().getSlots() > 0 && handler.getStacks().isItemValid(0, stack)).orElse(false);
    }

    /** Wears the worn stack by {@code amount}; a break plays as a broken curio. */
    public static void hurt(ServerPlayer player, Item item, int amount) {
        find(player, item).ifPresent(result -> result.stack().hurtAndBreak(amount, (ServerLevel) player.level(), player,
                broken -> CuriosApi.broadcastCurioBreakEvent(result.slotContext())));
    }
}
