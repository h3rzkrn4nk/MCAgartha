package dev.agartha.npc;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerTrades.ItemListing;
import net.minecraft.world.entity.npc.WanderingTraderSpawner;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ModifyCustomSpawnersEvent;

/**
 * Wandering Traders in Agartha: they come as rarely as in the Overworld and obey the same game rule, on a clock of
 * their own, and carry what grows or lies only in the Overworld. 26.1 reads their wares from trade sets
 * ({@code data/agartha/trade_set/overworld_trader}); 1.21.1 has none, so the same offers are written here, without
 * the plants and the resin that 1.21.1 doesn't have.
 */
public final class OverworldTraders {
    /** Offers of which a trader carries {@code count}, picked at random. */
    public record Wares(ItemListing[] offers, int count) {}

    /** What he buys is vanilla's: the first set of its reworked trader. */
    private static final Wares BUYING = new Wares(VillagerTrades.EXPERIMENTAL_WANDERING_TRADER_TRADES.getFirst().getLeft(),
            VillagerTrades.EXPERIMENTAL_WANDERING_TRADER_TRADES.getFirst().getRight());
    static final Wares SAPLINGS = new Wares(new ItemListing[] {
            offer(5, Items.OAK_SAPLING, 1, 8), offer(5, Items.BIRCH_SAPLING, 1, 8), offer(5, Items.SPRUCE_SAPLING, 1, 8),
            offer(5, Items.JUNGLE_SAPLING, 1, 8), offer(5, Items.ACACIA_SAPLING, 1, 8), offer(5, Items.DARK_OAK_SAPLING, 1, 8),
            offer(5, Items.CHERRY_SAPLING, 1, 8), offer(5, Items.MANGROVE_PROPAGULE, 1, 8)}, 3);
    static final Wares PLANTS = new Wares(new ItemListing[] {
            offer(1, Items.BLUE_ORCHID, 1, 8), offer(1, Items.SMALL_DRIPLEAF, 2, 5), offer(3, Items.AZALEA, 1, 8),
            offer(1, Items.SUNFLOWER, 1, 12), offer(1, Items.PINK_PETALS, 4, 8), offer(6, Items.TORCHFLOWER_SEEDS, 1, 3),
            offer(6, Items.PITCHER_POD, 1, 3)}, 3);
    static final Wares MATERIALS = new Wares(new ItemListing[] {
            offer(8, Items.SPONGE, 1, 3), offer(6, Items.TURTLE_SCUTE, 1, 5), offer(8, Items.BREEZE_ROD, 1, 4),
            offer(6, Items.AXOLOTL_BUCKET, 1, 2), offer(32, Items.SNIFFER_EGG, 1, 1)}, 2);
    /** What a trader in Agartha offers, in order. */
    public static final List<Wares> WARES = List.of(BUYING, SAPLINGS, PLANTS, MATERIALS);

    private OverworldTraders() {
    }

    private static ItemListing offer(int emeralds, ItemLike item, int count, int maxUses) {
        return (trader, random) -> new MerchantOffer(new ItemCost(Items.EMERALD, emeralds), new ItemStack(item, count), maxUses, 1, 0.05F);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(OverworldTraders::onSpawners);
    }

    private static void onSpawners(ModifyCustomSpawnersEvent event) {
        if (event.getLevel().dimension().equals(Agartha.AGARTHA_LEVEL)) {
            event.addCustomSpawner(new WanderingTraderSpawner((ServerLevelData) event.getLevel().getLevelData()));
        }
    }
}
