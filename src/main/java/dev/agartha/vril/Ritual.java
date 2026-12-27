package dev.agartha.vril;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/**
 * A ritual, loaded from the {@code agartha:ritual} datapack registry
 * ({@code data/<namespace>/agartha/ritual/<name>.json}). See docs/magic/Rituals.md.
 *
 * <p>An Offering Bowl is the ritual's focus: it holds the offering and checks the circle around
 * it (lit candles and Vril Crystal within {@link #RADIUS} blocks). The caster starts it with a
 * focus; it runs for {@code duration} ticks and pauses while its chunk is unloaded.
 *
 * @param offering any one of these must lie in the bowl ({@link Extra#offeringCount} of it); consumed on success
 * @param candles lit candle blocks required in the circle (each candle in a block counts)
 * @param crystals Vril Crystal blocks required in the circle
 * @param vrilCost Vril taken from the caster when the ritual starts
 * @param duration ticks from start to completion
 * @param minLeyline the Vril field (0..1) the bowl must stand in; 0 for none
 * @param attunement attunement granted to the caster on success
 * @param result what the ritual does on success
 * @param extra the phase 6 fields, all optional (Rituals.md, "Ritual data")
 */
public record Ritual(
        Optional<Ingredient> offering,
        int candles,
        int crystals,
        float vrilCost,
        int duration,
        float minLeyline,
        int attunement,
        Result result,
        Extra extra
) {
    /** Horizontal reach of the ritual circle around the bowl, in blocks. */
    public static final int RADIUS = 3;

    public static final Codec<Ritual> CODEC = RecordCodecBuilder.create(i -> i.group(
            Ingredient.CODEC.optionalFieldOf("offering").forGetter(Ritual::offering),
            Codec.intRange(0, 32).optionalFieldOf("candles", 0).forGetter(Ritual::candles),
            Codec.intRange(0, 32).optionalFieldOf("crystals", 0).forGetter(Ritual::crystals),
            Codec.floatRange(0, 1000).optionalFieldOf("vril_cost", 0F).forGetter(Ritual::vrilCost),
            Codec.intRange(1, 72000).fieldOf("duration").forGetter(Ritual::duration),
            Codec.floatRange(0, 1).optionalFieldOf("min_leyline", 0F).forGetter(Ritual::minLeyline),
            Codec.intRange(0, 1000).optionalFieldOf("attunement", 0).forGetter(Ritual::attunement),
            Result.CODEC.fieldOf("result").forGetter(Ritual::result),
            Extra.MAP_CODEC.forGetter(Ritual::extra)
    ).apply(i, Ritual::new));

    /** Whether {@code stacks} (the bowl's contents) hold everything this ritual's offering asks. */
    public boolean offeringMatches(List<ItemStack> stacks) {
        if (offering.isPresent() && count(stacks, offering.get()) < extra.offeringCount()) return false;
        for (Part part : extra.offeringAll()) {
            if (count(stacks, part.item()) < part.count()) return false;
        }
        return offering.isPresent() || !extra.offeringAll().isEmpty();
    }

    /** Whether everything in {@code stacks} belongs to this ritual's offering: the start of it, or all of
     *  it. One item the offering doesn't ask for (or a ritual that takes no offering) answers false. */
    public boolean offeringPart(List<ItemStack> stacks) {
        List<java.util.function.Predicate<ItemStack>> parts = new java.util.ArrayList<>();
        offering.ifPresent(parts::add);
        for (Part part : extra.offeringAll()) parts.add(part.item());
        return allBelong(stacks.stream().filter(s -> !s.isEmpty()).toList(), parts);
    }

    /** Whether there is at least one item and each one matches some part. */
    static <T> boolean allBelong(List<T> items, List<? extends java.util.function.Predicate<T>> parts) {
        if (items.isEmpty() || parts.isEmpty()) return false;
        for (T item : items) {
            if (parts.stream().noneMatch(p -> p.test(item))) return false;
        }
        return true;
    }

    /** How many items in {@code stacks} match {@code ingredient}. */
    public static int count(List<ItemStack> stacks, Ingredient ingredient) {
        int n = 0;
        for (ItemStack s : stacks) if (!s.isEmpty() && ingredient.test(s)) n += s.getCount();
        return n;
    }

    /** One part of an {@code offering_all}, or of {@code extra_blocks}. */
    public record Part(Ingredient item, int count) {
        public static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.CODEC.fieldOf("item").forGetter(Part::item),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Part::count)
        ).apply(i, Part::new));
    }

    public record BlockPart(HolderSet<Block> block, int count) {
        public static final Codec<BlockPart> CODEC = RecordCodecBuilder.create(i -> i.group(
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("block").forGetter(BlockPart::block),
                Codec.intRange(1, 32).optionalFieldOf("count", 1).forGetter(BlockPart::count)
        ).apply(i, BlockPart::new));
    }

    /** A gate: a Path at a tier (active), and/or a standing with that Path's faction. */
    public record Requires(VrilPath path, int tier, Optional<Faction.Level> standing) {
        public static final Codec<Requires> CODEC = RecordCodecBuilder.create(i -> i.group(
                VrilPath.CODEC.fieldOf("path").forGetter(Requires::path),
                Codec.intRange(0, 5).optionalFieldOf("tier", 0).forGetter(Requires::tier),
                Faction.Level.CODEC.optionalFieldOf("standing").forGetter(Requires::standing)
        ).apply(i, Requires::new));
    }

    /** Keeps a ritual from becoming a farm: per player, or per place (the bowl's position). */
    public record Cooldown(boolean place, int ticks) {
        public static final Codec<Cooldown> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap("place"::equals, b -> b ? "place" : "player")
                        .optionalFieldOf("scope", false).forGetter(Cooldown::place),
                Codec.intRange(1, 24000 * 30).fieldOf("ticks").forGetter(Cooldown::ticks)
        ).apply(i, Cooldown::new));
    }

    /**
     * The optional fields, all defaulting so that {@code kindling.json} stays valid as it is.
     *
     * @param offeringCount how many of {@code offering} the bowl must hold
     * @param offeringAll more items, all needed and consumed together (Cleansing)
     * @param focus where the bowl must stand
     * @param candlesUnlit unlit candles required in the circle; any lit candle then breaks it (the Feeding)
     * @param lanterns lit lanterns or soul lanterns required in the circle (the Waymarking)
     * @param extraBlocks more circle blocks within {@link #RADIUS} (Dead Vael Roots, an amethyst cluster)
     * @param minCorruptionField the corruption field the bowl must stand in (the Feeding)
     * @param healthCost health taken from the caster over the ritual; at 1 health it falters
     * @param travel blocks the caster must have travelled since the last time (the Waymarking)
     * @param openSky whether the shrine below needs sky light 15
     * @param aligned whether the Star Lens below must be turned the right way
     * @param corruption corruption added to the caster on success
     * @param cooldown its cooldown, if any
     * @param requires a Path, tier and standing the caster needs
     * @param standing standing changes on success
     */
    public record Extra(
            int offeringCount,
            List<Part> offeringAll,
            Focus focus,
            int candlesUnlit,
            int lanterns,
            List<BlockPart> extraBlocks,
            float minCorruptionField,
            float healthCost,
            float travel,
            boolean openSky,
            boolean aligned,
            float corruption,
            Optional<Cooldown> cooldown,
            Optional<Requires> requires,
            Map<Faction, Integer> standing
    ) {
        public static final Extra NONE = new Extra(1, List.of(), Focus.WAYSHRINE_DORMANT, 0, 0, List.of(), 0F, 0F, 0F,
                false, false, 0F, Optional.empty(), Optional.empty(), Map.of());

        public static final MapCodec<Extra> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 64).optionalFieldOf("offering_count", 1).forGetter(Extra::offeringCount),
                Part.CODEC.listOf().optionalFieldOf("offering_all", List.of()).forGetter(Extra::offeringAll),
                Focus.CODEC.optionalFieldOf("focus", Focus.WAYSHRINE_DORMANT).forGetter(Extra::focus),
                Codec.intRange(0, 32).optionalFieldOf("candles_unlit", 0).forGetter(Extra::candlesUnlit),
                Codec.intRange(0, 32).optionalFieldOf("lanterns", 0).forGetter(Extra::lanterns),
                BlockPart.CODEC.listOf().optionalFieldOf("extra_blocks", List.of()).forGetter(Extra::extraBlocks),
                Codec.floatRange(0, 1).optionalFieldOf("min_corruption_field", 0F).forGetter(Extra::minCorruptionField),
                Codec.floatRange(0, 19).optionalFieldOf("health_cost", 0F).forGetter(Extra::healthCost),
                Codec.floatRange(0, 100_000).optionalFieldOf("travel", 0F).forGetter(Extra::travel),
                Codec.BOOL.optionalFieldOf("open_sky", false).forGetter(Extra::openSky),
                Codec.BOOL.optionalFieldOf("aligned", false).forGetter(Extra::aligned),
                Codec.floatRange(-1, 1).optionalFieldOf("corruption", 0F).forGetter(Extra::corruption),
                Cooldown.CODEC.optionalFieldOf("cooldown").forGetter(Extra::cooldown),
                Requires.CODEC.optionalFieldOf("requires").forGetter(Extra::requires),
                Codec.unboundedMap(Faction.CODEC, Codec.intRange(-100, 100)).optionalFieldOf("standing", Map.of())
                        .forGetter(Extra::standing)
        ).apply(i, Extra::new));
    }

    /** Where the bowl must stand. */
    public enum Focus implements StringRepresentable {
        WAYSHRINE_DORMANT("wayshrine_dormant"),
        WAYSHRINE_LIT("wayshrine_lit"),
        WAYSHRINE_EXHAUSTED("wayshrine_exhausted"),
        ALTAR_DORMANT("altar_dormant"),
        ALTAR_LIT("altar_lit"),
        WAYSTONE_DORMANT("waystone_dormant"),
        WAYSTONE_LIT("waystone_lit"),
        LENS_DORMANT("lens_dormant"),
        LENS_LIT("lens_lit"),
        /** On any solid block. */
        ANY("any"),
        /** Within {@link VrilBalance#RETURN_MAW_RANGE} blocks of a Maw. */
        NEAR_MAW("near_maw"),
        /** Within {@link VrilBalance#SIGIL_NODE_RANGE} blocks of a leyline node. */
        NODE("node");

        public static final Codec<Focus> CODEC = StringRepresentable.fromEnum(Focus::values);

        private final String name;

        Focus(String name) {
            this.name = name;
        }

        /** The dormant shrine of {@code type} this focus wakes, or null if it wakes none. */
        public static Focus waking(ShrineType type) {
            return switch (type) {
                case WAYSHRINE -> WAYSHRINE_DORMANT;
                case HOLLOW_ALTAR -> ALTAR_DORMANT;
                case WAYSTONE -> WAYSTONE_DORMANT;
                case STAR_LENS -> LENS_DORMANT;
            };
        }

        /** The shrine this focus wakes, or null. */
        public ShrineType wakes() {
            return switch (this) {
                case WAYSHRINE_DORMANT -> ShrineType.WAYSHRINE;
                case ALTAR_DORMANT -> ShrineType.HOLLOW_ALTAR;
                case WAYSTONE_DORMANT -> ShrineType.WAYSTONE;
                case LENS_DORMANT -> ShrineType.STAR_LENS;
                default -> null;
            };
        }

        /** The awake shrine that must hold the bowl, or null for a different kind of focus. */
        public ShrineType litShrine() {
            return switch (this) {
                case WAYSHRINE_LIT -> ShrineType.WAYSHRINE;
                case ALTAR_LIT -> ShrineType.HOLLOW_ALTAR;
                case WAYSTONE_LIT -> ShrineType.WAYSTONE;
                case LENS_LIT -> ShrineType.STAR_LENS;
                default -> null;
            };
        }

        public String key() {
            return "message.agartha.ritual.focus." + name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public enum Result implements StringRepresentable {
        /** Wake the dormant shrine beneath the bowl: the Kindling, the Feeding, the Waymarking, the Alignment. */
        KINDLE_WAYSHRINE("kindle_wayshrine"),
        /** −25% corruption for whoever stands nearest the bowl. */
        CLEANSE("cleanse"),
        /** Bond a wisp, or change the Steed's form, by what lies in the bowl. */
        BIND("bind"),
        /** Vril rain for 5 minutes around the bowl. */
        RAIN("rain"),
        /** A Dream Door beside the bowl, to the other side (or home, with a bed in the circle). */
        DREAM_DOOR("dream_door"),
        /** One Turning Sigil. */
        MAKE_SIGIL("make_sigil"),
        /** An Exhausted Wayshrine returns, dormant, with 1–3 new Kindlings. */
        REKINDLE("rekindle"),
        /** Every mastery rank removed, all spent Insight returned; the shrine goes dormant. */
        UNLEARN("unlearn"),
        /** One-way travel from an awake shrine to its faction hub. */
        FACTION_PASSAGE("faction_passage");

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
