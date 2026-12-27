package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.entity.VaelTidefarer;
import dev.agartha.item.DivingGear;
import dev.agartha.item.PathfinderCompassItem;
import dev.agartha.item.VaelTidefarerItem;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * For the seas: the {@link VaelTidefarer}, {@link DivingGear}, and what leads to sunken treasure and lies in it. Data and looks
 * come from {@code dev/generators/generate_vessels.py} and {@code generate_seafaring.py}.
 */
public final class AgarthaSeafaring {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Agartha.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<VaelTidefarer>> VAEL_TIDEFARER = ENTITIES.register("vael_tidefarer",
            id -> EntityType.Builder.<VaelTidefarer>of(VaelTidefarer::new, MobCategory.MISC).sized(2.8F, 1.0F).eyeHeight(1.0F)
                    .clientTrackingRange(12).noLootTable().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredItem<VaelTidefarerItem> VAEL_TIDEFARER_ITEM = AgarthaItems.ITEMS.registerItem("vael_tidefarer",
            p -> new VaelTidefarerItem(p.stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** Points to the nearest sunken treasure, and on to the next once the holder has stood over that one. */
    public static final DeferredItem<PathfinderCompassItem> TIDE_COMPASS = AgarthaItems.ITEMS.registerItem("tide_compass",
            p -> new PathfinderCompassItem(p.stacksTo(1).rarity(Rarity.UNCOMMON), "sunken_treasure", List.of("sunken_treasure"), true));
    /** Vael coin from before the sea came: worth something to every trader who remembers. */
    public static final DeferredItem<Item> DROWNED_COIN = AgarthaItems.ITEMS.registerSimpleItem("drowned_coin");

    private AgarthaSeafaring() {
    }

    public static void register(IEventBus modBus) {
        DivingGear.init();
        ENTITIES.register(modBus);
    }
}
