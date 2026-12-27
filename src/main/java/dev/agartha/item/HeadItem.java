package dev.agartha.item;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;

/** An item worn on the head (the Hollow Crown). 26.1 gives it an equippable component instead. */
public final class HeadItem extends Item implements Equipable {
    public HeadItem(Properties properties) {
        super(properties);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }
}
