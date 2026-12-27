package dev.agartha.climbing;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaItems;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

/**
 * Climbing gear in Overworld trades. 26.1 reads these from {@code data/agartha/villager_trade}; 1.21.1 has
 * no data-driven villager trades, so the same offers (price, stock, xp, discount) are added here.
 */
public final class ClimbingTrades {
    private ClimbingTrades() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ClimbingTrades::villagers);
        NeoForge.EVENT_BUS.addListener(ClimbingTrades::wanderer);
    }

    private static void villagers(VillagerTradesEvent event) {
        var trades = event.getTrades();
        if (event.getType() == VillagerProfession.TOOLSMITH) {
            trades.get(1).add(offer(2, () -> AgarthaBlocks.IRON_PITON.get(), 4, 12, 2, 0.2F));
            trades.get(2).add(offer(6, AgarthaItems.ICE_AXE, 1, 3, 10, 0.2F));
            trades.get(3).add(offer(6, AgarthaItems.ROPE_BRAKE, 1, 3, 10, 0.2F));
            trades.get(4).add(offer(14, AgarthaItems.PAIRED_ICE_AXES, 1, 2, 15, 0.2F));
        } else if (event.getType() == VillagerProfession.SHEPHERD) {
            trades.get(1).add(offer(3, () -> AgarthaBlocks.EXPEDITION_ROPE.get(), 8, 12, 2, 0.2F));
        } else if (event.getType() == VillagerProfession.LEATHERWORKER) {
            trades.get(2).add(offer(5, AgarthaItems.CLIMBING_CLIP, 1, 3, 10, 0.2F));
        }
    }

    private static void wanderer(WandererTradesEvent event) {
        List<VillagerTrades.ItemListing> common = event.getGenericTrades();
        common.add(offer(3, () -> AgarthaBlocks.EXPEDITION_ROPE.get(), 8, 4, 1, 0.05F));
        common.add(offer(2, () -> AgarthaBlocks.IRON_PITON.get(), 4, 4, 1, 0.05F));
        event.getRareTrades().add(offer(6, AgarthaItems.CLIMBING_CLIP, 1, 1, 1, 0.05F));
    }

    private static VillagerTrades.ItemListing offer(int emeralds, Supplier<? extends ItemLike> item, int count,
            int maxUses, int xp, float discount) {
        return (trader, random) -> new MerchantOffer(new ItemCost(Items.EMERALD, emeralds),
                new ItemStack(item.get(), count), maxUses, xp, discount);
    }
}
