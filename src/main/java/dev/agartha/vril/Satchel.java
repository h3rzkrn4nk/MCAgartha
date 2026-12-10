package dev.agartha.vril;

import dev.agartha.crossing.AgarthaAttachments;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Server side of the Wayfarer's Satchel ({@code Self · Satchel}): opens the caster's own pack,
 * sized by their Wayfarer tier. Closed at the corruption stage {@link VrilBalance#SATCHEL_CLOSED_STAGE}.
 */
public final class Satchel {
    private Satchel() {
    }

    public static SatchelData data(Player player) {
        return player.getData(AgarthaAttachments.SATCHEL);
    }

    /** Whether the Satchel answers this player now (corruption below Hollowing). */
    static boolean open(VrilData data) {
        return data.stage() < VrilBalance.SATCHEL_CLOSED_STAGE;
    }

    /** Opens the caster's Satchel, if their Path and corruption allow it. */
    public static void open(ServerPlayer player) {
        VrilData data = Spells.data(player);
        // Its Wayfarer tier's rows, and one more row for each Satchel special (spell levels 5 and 10).
        int slots = SpellLevels.satchelSlots(data);
        if (slots <= 0) return; // the cast already checked the tier; nothing to open
        if (!open(data)) {
            player.displayClientMessage(Component.translatable("message.agartha.satchel.closed"), true);
            return;
        }
        int rows = slots / 9;
        Container view = new View(player, data(player).items(), slots);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SatchelMenu(id, inventory, view, rows),
                Component.translatable("container.agartha.satchel")), buf -> buf.writeVarInt(rows));
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS,
                0.6F, 1.3F);
    }

    /** The first {@code size} slots of a player's Satchel, as a container for the menu. */
    private static final class View implements Container {
        private final ServerPlayer owner;
        private final NonNullList<ItemStack> items;
        private final int size;

        View(ServerPlayer owner, NonNullList<ItemStack> items, int size) {
            this.owner = owner;
            this.items = items;
            this.size = size;
        }

        @Override
        public int getContainerSize() {
            return size;
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < size; i++) if (!items.get(i).isEmpty()) return false;
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return slot >= 0 && slot < size ? items.get(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            if (slot < 0 || slot >= size) return ItemStack.EMPTY;
            return ContainerHelper.removeItem(items, slot, count);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (slot < 0 || slot >= size) return ItemStack.EMPTY;
            return ContainerHelper.takeItem(items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot >= 0 && slot < size) items.set(slot, stack);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.canFitInsideContainerItems();
        }

        @Override
        public void setChanged() {
            // Stored on the player's attachment, which is saved with the player.
        }

        /** Only its owner, alive and not Hollowing. */
        @Override
        public boolean stillValid(Player player) {
            return player == owner && owner.isAlive() && open(Spells.data(owner));
        }

        @Override
        public void clearContent() {
            for (int i = 0; i < size; i++) items.set(i, ItemStack.EMPTY);
        }
    }
}
