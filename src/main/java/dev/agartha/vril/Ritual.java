package dev.agartha.vril;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * A ritual, loaded from the {@code agartha:ritual} datapack registry
 * ({@code data/<namespace>/agartha/ritual/<name>.json}). Server-only.
 *
 * <p>An Offering Bowl is the ritual's focus: it holds the offering and checks the circle around
 * it (lit candles and Vril Crystal within {@link #RADIUS} blocks). The caster starts it with a
 * focus; it runs for {@code duration} ticks and pauses while its chunk is unloaded.
 *
 * @param offering the item that must lie in the bowl; consumed on success
 * @param candles lit candle blocks required in the circle (each candle in a block counts)
 * @param crystals Vril Crystal blocks required in the circle
 * @param vrilCost Vril taken from the caster when the ritual starts
 * @param duration ticks from start to completion
 * @param minLeyline the leyline strength (0..1) the bowl must stand in; 0 for none
 * @param attunement attunement granted to the caster on success
 * @param result what the ritual does on success
 */
public record Ritual(
        Ingredient offering,
        int candles,
        int crystals,
        float vrilCost,
        int duration,
        float minLeyline,
        int attunement,
        Result result
) {
    /** Horizontal reach of the ritual circle around the bowl, in blocks. */
    public static final int RADIUS = 3;

    public static final Codec<Ritual> CODEC = RecordCodecBuilder.create(i -> i.group(
            Ingredient.CODEC.fieldOf("offering").forGetter(Ritual::offering),
            Codec.intRange(0, 32).optionalFieldOf("candles", 0).forGetter(Ritual::candles),
            Codec.intRange(0, 32).optionalFieldOf("crystals", 0).forGetter(Ritual::crystals),
            Codec.floatRange(0, 1000).optionalFieldOf("vril_cost", 0F).forGetter(Ritual::vrilCost),
            Codec.intRange(1, 72000).fieldOf("duration").forGetter(Ritual::duration),
            Codec.floatRange(0, 1).optionalFieldOf("min_leyline", 0F).forGetter(Ritual::minLeyline),
            Codec.intRange(0, 1000).optionalFieldOf("attunement", 0).forGetter(Ritual::attunement),
            Result.CODEC.fieldOf("result").forGetter(Ritual::result)
    ).apply(i, Ritual::new));

    public enum Result implements StringRepresentable {
        /** Relight the dormant Wayshrine beneath the bowl (the Kindling). */
        KINDLE_WAYSHRINE("kindle_wayshrine");

        public static final Codec<Result> CODEC = StringRepresentable.fromEnum(Result::values);

        private final String name;

        Result(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
