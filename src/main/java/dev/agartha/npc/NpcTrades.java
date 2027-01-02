package dev.agartha.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.vril.Faction;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.trading.ItemCost;

/**
 * What an NPC barters (datapack registry {@code agartha:npc_trades}, server only), in emeralds: offers
 * whose result is emeralds are what the NPC buys, the rest what it sells. Every offer is out every day
 * unless the table is {@code rotating} (a wandering trader's few wares). Each offer may ask for a
 * standing with the NPC's faction, which only counts while reputation is on.
 */
public record NpcTrades(List<Offer> offers, boolean rotating) {
    public static final Codec<NpcTrades> CODEC = RecordCodecBuilder.create(i -> i.group(
            Offer.CODEC.listOf(1, 32).fieldOf("offers").forGetter(NpcTrades::offers),
            Codec.BOOL.optionalFieldOf("rotating", false).forGetter(NpcTrades::rotating)
    ).apply(i, NpcTrades::new));

    /** Price steps from demand: each day an offer sells out it costs a quarter more, up to half again. */
    public static final int MAX_DEMAND = 2;

    /** The dearest price: a trade slot holds no more than one stack. */
    public static final int MAX_PRICE = 64;

    /** An offer's price at this demand. Single items stay single; the NPC's own payments never shrink. */
    public static int price(int base, int demand) {
        if (base <= 1) return base;
        return Math.clamp(Math.round(base * (1 + 0.25F * Math.clamp(demand, 0, MAX_DEMAND))), 1, MAX_PRICE);
    }

    /** Tomorrow's demand: up after a sold-out day, back down after one with stock left. */
    public static int nextDemand(int demand, boolean soldOut) {
        return Math.clamp(demand + (soldOut ? 1 : -1), 0, MAX_DEMAND);
    }

    /** Kept as an item and a count: a vanilla item cost reads item components, which aren't bound yet
     *  while datapack registries load. */
    public record Cost(Holder<Item> id, int count) {
        public static final Codec<Cost> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("id").forGetter(Cost::id),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Cost::count)
        ).apply(i, Cost::new));

        /** The vanilla cost, with {@code amount} of the item. */
        ItemCost of(int amount) {
            return new ItemCost(id, amount, DataComponentExactPredicate.EMPTY);
        }
    }

    public record Offer(Cost cost, Optional<Cost> costB, ItemStackTemplate result, int maxUses,
            Faction.Level standing, Optional<net.minecraft.resources.Identifier> quest) {
        public static final Codec<Offer> CODEC = RecordCodecBuilder.create(i -> i.group(
                Cost.CODEC.fieldOf("cost").forGetter(Offer::cost),
                Cost.CODEC.optionalFieldOf("cost_b").forGetter(Offer::costB),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(Offer::result),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("max_uses", 4).forGetter(Offer::maxUses),
                Faction.Level.CODEC.optionalFieldOf("standing", Faction.Level.NEUTRAL).forGetter(Offer::standing),
                net.minecraft.resources.Identifier.CODEC.optionalFieldOf("quest").forGetter(Offer::quest)
        ).apply(i, Offer::new));
    }
}
