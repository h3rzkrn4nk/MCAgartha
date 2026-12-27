package dev.agartha.npc;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTraderSpawner;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.item.trading.TradeSets;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ModifyCustomSpawnersEvent;

/**
 * Wandering Traders in Agartha: they come as rarely as in the Overworld and obey the same game rule, on a clock of
 * their own, and carry what grows or lies only in the Overworld. Their wares are the trade sets under
 * {@code data/agartha/trade_set/overworld_trader}, filled by the {@code agartha:overworld_trader/*} trade tags.
 */
public final class OverworldTraders {
    /** What a trader in Agartha offers, in order; what he buys is vanilla's. */
    public static final List<ResourceKey<TradeSet>> WARES = List.of(TradeSets.WANDERING_TRADER_BUYING,
            set("saplings"), set("plants"), set("materials"));

    private OverworldTraders() {
    }

    private static ResourceKey<TradeSet> set(String name) {
        return ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "overworld_trader/" + name));
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(OverworldTraders::onSpawners);
    }

    private static void onSpawners(ModifyCustomSpawnersEvent event) {
        if (event.getLevel().dimension().equals(Agartha.AGARTHA_LEVEL)) {
            event.addCustomSpawner(new WanderingTraderSpawner(event.getLevel().getDataStorage()));
        }
    }
}
