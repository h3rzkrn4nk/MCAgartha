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
 * What an NPC barters (datapack registry {@code agartha:npc_trades}, server only). Each offer may
 * ask for a standing with the NPC's faction; factionless traders show their neutral stock.
 */
public record NpcTrades(List<Offer> offers) {
    public static final Codec<NpcTrades> CODEC = RecordCodecBuilder.create(i -> i.group(
            Offer.CODEC.listOf(1, 32).fieldOf("offers").forGetter(NpcTrades::offers)
    ).apply(i, NpcTrades::new));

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
