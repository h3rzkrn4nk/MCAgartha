package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaItems;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.LodestoneTracker;

/**
 * Item model properties for the overrides tools/port_to_1_21_1.py writes in place of 26.1's
 * item model conditions: agartha:enchanted (enchanted Vael gear shows its laced look) and the
 * Polar Compass's angle (towards its tracked Maw, spinning without one).
 */
public final class AgarthaItemProperties {
    public static final ResourceLocation ENCHANTED = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "enchanted");

    private AgarthaItemProperties() {
    }

    /** Must run on the main thread (FMLClientSetupEvent.enqueueWork). */
    public static void register() {
        List<Supplier<? extends Item>> gear = List.of(AgarthaItems.VAEL_PICKAXE, AgarthaItems.VAEL_AXE, AgarthaItems.VAEL_SHOVEL,
                AgarthaItems.VAEL_HOE, AgarthaItems.VAEL_SWORD, AgarthaItems.VAEL_HELMET, AgarthaItems.VAEL_CHESTPLATE,
                AgarthaItems.VAEL_LEGGINGS, AgarthaItems.VAEL_BOOTS, AgarthaItems.VAEL_WINGED_CHESTPLATE);
        for (Supplier<? extends Item> item : gear) {
            ItemProperties.register(item.get(), ENCHANTED, (stack, level, entity, seed) -> stack.isEnchanted() ? 1.0F : 0.0F);
        }
        ItemProperties.register(AgarthaItems.POLAR_COMPASS.get(), ResourceLocation.withDefaultNamespace("angle"),
                new CompassItemPropertyFunction((level, stack, entity) -> {
                    LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
                    return tracker == null ? null : tracker.target().orElse(null);
                }));
    }
}
