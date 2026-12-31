package dev.agartha.world;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/**
 * The blocks of one palm, relative to the block its trunk stands in. Planned without a world, so that
 * {@link TropicalPalmFeature} can check every block before it writes any.
 *
 * @param trunk  the logs and the way each one lies
 * @param crown  the leaves; some may fall on logs, which win
 * @param fruit  where coconut clusters hang, each right under a leaf
 */
record PalmShape(Kind kind, Crown style, Map<BlockPos, Direction.Axis> trunk, Set<BlockPos> crown, Set<BlockPos> fruit) {
    /** No block lies further than this from the trunk's foot, so a palm stays within the chunks a feature may write to. */
    static final int REACH = 16;

    /** Trunks, with their weights inland, on the shore and from a planted sapling. */
    enum Kind {
        STRAIGHT(16, 8, 18),
        /** Leans the same way from the foot up. */
        LEANING(14, 14, 18),
        /** Straight at first, then curving over. */
        BENT(12, 12, 16),
        /** Leans towards a corner. */
        DIAGONAL(10, 10, 14),
        /** Leans one way and back again. */
        S_CURVE(10, 10, 14),
        /** Runs out low over the ground, then turns up. */
        SWEEPING(0, 18, 10),
        /** Forks a little above the ground. */
        TWIN(8, 6, 0),
        /** Two or three trunks of different heights from one root. */
        CLUMP(8, 10, 10),
        /** Tall and straight under a double crown. */
        ROYAL(10, 0, 0),
        YOUNG(7, 6, 0),
        /** Hardly any trunk. */
        DWARF(5, 6, 0);

        private final int inland, shore, planted;

        Kind(int inland, int shore, int planted) {
            this.inland = inland;
            this.shore = shore;
            this.planted = planted;
        }

        private int weight(boolean isInland, boolean isPlanted) {
            return isPlanted ? planted : isInland ? inland : shore;
        }

        static Kind pick(RandomSource random, boolean inland, boolean planted) {
            int total = 0;
            for (Kind kind : values()) total += kind.weight(inland, planted);
            int roll = random.nextInt(total);
            for (Kind kind : values()) if ((roll -= kind.weight(inland, planted)) < 0) return kind;
            throw new IllegalStateException();
        }
    }

    enum Crown {
        /** Fronds that rise at the stem and arch over. */
        ARCH,
        /** Long fronds that hang down. */
        DROOPING,
        /** A short, level fan with a tuft. */
        FAN,
        /** Long fronds to the side the trunk leans to, short ones behind. */
        WINDSWEPT,
        /** Fronds that all curl the same way round. */
        PINWHEEL,
        /** Five or six hanging fronds with gaps between them. */
        SPARSE,
        /** An upper tier that stands up and a lower one that hangs. */
        DOUBLE
    }

    private static final Crown[] SINGLE = {Crown.ARCH, Crown.DROOPING, Crown.FAN, Crown.WINDSWEPT, Crown.PINWHEEL, Crown.SPARSE};
    /** The eight ways round, in order. The even ones run along an axis. */
    static final int[][] AROUND = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    /**
     * @param big   half again as tall, as near leylines
     * @param lean  the way the trunk leans, as an even index into {@link #AROUND}
     */
    static PalmShape plan(RandomSource random, boolean inland, boolean planted, boolean big, int lean) {
        return plan(Kind.pick(random, inland, planted), random, inland, big, lean);
    }

    static PalmShape plan(Kind kind, RandomSource random, boolean inland, boolean big, int lean) {
        int height = switch (kind) {
            case DWARF -> 2 + random.nextInt(2);
            case YOUNG -> 4 + random.nextInt(3);
            case ROYAL -> 15 + random.nextInt(6);
            case SWEEPING -> 4 + random.nextInt(4);
            case TWIN, CLUMP -> (inland ? 8 : 6) + random.nextInt(4);
            default -> inland ? 8 + random.nextInt(8) : 5 + random.nextInt(6);
        };
        if (big) height += height / 2;
        Trunk trunk = new Trunk();
        List<BlockPos> tops = new ArrayList<>();
        BlockPos foot = BlockPos.ZERO;
        switch (kind) {
            case STRAIGHT, YOUNG, DWARF, ROYAL -> tops.add(trunk.grow(foot, height, step -> -1));
            case LEANING -> {
                int every = 3 + random.nextInt(2);
                tops.add(trunk.grow(foot, height, i -> i > 0 && (i - 1) % every == 0 ? lean : -1));
            }
            case BENT -> {
                int from = height / 2;
                tops.add(trunk.grow(foot, height, i -> i >= from && (i - from) % 2 == 0 ? lean : -1));
            }
            case DIAGONAL -> {
                int side = turn(lean, random.nextBoolean() ? 2 : -2);
                int from = 1 + random.nextInt(2);
                tops.add(trunk.grow(foot, height, i -> i >= from && (i - from) % 2 == 0 ? (i - from) % 4 == 0 ? lean : side : -1));
            }
            case S_CURVE -> {
                int turn = height / 2;
                tops.add(trunk.grow(foot, height, i -> i > 0 && i % 2 == 0 ? i <= turn ? lean : turn(lean, 4) : -1));
            }
            case SWEEPING -> {
                BlockPos out = trunk.sweep(foot, 3 + random.nextInt(3), lean);
                tops.add(trunk.grow(out.above(), height, i -> i == 2 ? lean : -1));
            }
            case TWIN -> {
                int fork = 2 + random.nextInt(2);
                BlockPos split = trunk.grow(foot, fork, i -> -1).above();
                tops.add(trunk.grow(split, height - fork, i -> i > 0 && (i - 1) % 3 == 0 ? lean : -1));
                tops.add(trunk.grow(split, height - fork - 1 - random.nextInt(2), i -> i > 0 && (i - 1) % 3 == 0 ? turn(lean, 4) : -1));
            }
            case CLUMP -> {
                tops.add(trunk.grow(foot, height, i -> -1));
                int others = 1 + random.nextInt(2);
                int side = random.nextBoolean() ? 2 : -2;
                for (int other = 0; other < others; other++) {
                    int way = turn(lean, other * side);
                    int length = Math.max(3, height * (other == 0 ? 5 : 3) / 8 - random.nextInt(2));
                    tops.add(trunk.grow(foot, length, i -> i == 1 || i > 2 && (i - 1) % 3 == 0 ? way : -1));
                }
            }
        }

        Crown style = switch (kind) {
            case YOUNG -> Crown.FAN;
            case DWARF -> random.nextBoolean() ? Crown.ARCH : Crown.FAN;
            case ROYAL -> Crown.DOUBLE;
            default -> SINGLE[random.nextInt(SINGLE.length)];
        };
        boolean small = kind == Kind.TWIN || kind == Kind.CLUMP || kind == Kind.DWARF;
        int size = (inland && kind != Kind.YOUNG ? 1 : 0) - (small ? 1 : 0);
        Set<BlockPos> crown = new LinkedHashSet<>();
        for (BlockPos top : tops) {
            // In a clump only the tallest trunk has a full crown; more would run into one ball of leaves.
            crown(crown, top, kind == Kind.CLUMP && top != tops.getFirst() ? Crown.FAN : style, size, lean, random);
        }
        // A drooping frond may not lie in the ground around a low palm.
        crown.removeIf(leaf -> leaf.getY() < 0 || trunk.logs.containsKey(leaf));

        // Fruit varies per tree: bare, a few, or a heavy ring.
        int chance = kind == Kind.YOUNG || kind == Kind.DWARF ? 0 : new int[]{0, 5, 3, 2}[random.nextInt(4)];
        Set<BlockPos> fruit = new LinkedHashSet<>();
        if (chance > 0) for (BlockPos top : tops) for (int[] way : AROUND) {
            if (random.nextInt(chance) != 0) continue;
            for (int down = 0; down <= 2; down++) {
                BlockPos at = top.offset(way[0], -down, way[1]);
                if (crown.contains(at) || trunk.logs.containsKey(at) || !crown.contains(at.above())) continue;
                fruit.add(at);
                break;
            }
        }
        return new PalmShape(kind, style, trunk.logs, crown, fruit);
    }

    private static int turn(int way, int by) {
        return Math.floorMod(way + by, 8);
    }

    private static final class Trunk {
        final Map<BlockPos, Direction.Axis> logs = new LinkedHashMap<>();

        /** So many logs upwards from {@code foot}. Where {@code steps} names a way, the trunk first moves over: one
         *  log goes right beside the last, so that they share a face. Returns the top log. */
        BlockPos grow(BlockPos foot, int length, java.util.function.IntUnaryOperator steps) {
            BlockPos at = foot;
            for (int i = 0; i < length; i++) {
                int way = steps.applyAsInt(i);
                if (way >= 0 && i > 0) {
                    at = at.offset(AROUND[way][0], -1, AROUND[way][1]);
                    logs.putIfAbsent(at, Direction.Axis.Y);
                    at = at.above();
                }
                logs.putIfAbsent(at, Direction.Axis.Y);
                if (i < length - 1) at = at.above();
            }
            return at;
        }

        /** A log to stand on, then so many lying ones, rising by one after every second. Returns the last log. */
        BlockPos sweep(BlockPos foot, int length, int way) {
            Direction.Axis along = AROUND[way][0] != 0 ? Direction.Axis.X : Direction.Axis.Z;
            BlockPos at = foot;
            logs.put(at, Direction.Axis.Y);
            at = at.above();
            logs.put(at, Direction.Axis.Y);
            for (int i = 1; i <= length; i++) {
                at = at.offset(AROUND[way][0], 0, AROUND[way][1]);
                logs.put(at, along);
                if (i % 2 == 0 && i < length) {
                    at = at.above();
                    logs.put(at, along);
                }
            }
            return at;
        }
    }

    private static void crown(Set<BlockPos> crown, BlockPos top, Crown style, int size, int lean, RandomSource random) {
        crown.add(top.above());
        if (style == Crown.FAN || style == Crown.DOUBLE) crown.add(top.above(2));
        int curl = style == Crown.PINWHEEL ? random.nextBoolean() ? 1 : -1 : 0;
        int gap = random.nextInt(8);
        for (int way = 0; way < 8; way++) {
            boolean corner = way % 2 != 0;
            switch (style) {
                case ARCH -> frond(crown, top, way, 3 + size + random.nextInt(3), 0, step -> step / 2, true);
                case DROOPING -> frond(crown, top, way, 4 + size + random.nextInt(3), 0, step -> step * 2 / 3, true);
                case FAN -> frond(crown, top, way, 2 + size + random.nextInt(2) - (corner ? 1 : 0), 0,
                        step -> step == 1 ? -1 : step / 3, false);
                case WINDSWEPT -> {
                    int away = Math.min(turn(way, -lean), turn(lean, -way));  // 0 with the wind, 4 against it
                    if (away <= 1) frond(crown, top, way, 5 + size + random.nextInt(2), 0, step -> step / 3, true);
                    else frond(crown, top, way, (away == 2 ? 3 : 2) + size + random.nextInt(2), 0, step -> step / 2, away == 2);
                }
                case PINWHEEL -> frond(crown, top, way, 4 + size + random.nextInt(2), curl, step -> step / 2, true);
                case SPARSE -> {
                    if (way != gap && way != turn(gap, 3) && (way != turn(gap, 6) || random.nextBoolean()))
                        frond(crown, top, way, 3 + size + random.nextInt(3), 0, step -> step * 2 / 3, true);
                }
                case DOUBLE -> {
                    frond(crown, top, way, 4 + size + random.nextInt(2) - (corner ? 1 : 0), 0, step -> step <= 2 ? -1 : step - 4, false);
                    frond(crown, top, way, 3 + random.nextInt(2) - (corner ? 1 : 0), 0, step -> step <= 2 ? 1 : step - 1, false);
                }
            }
        }
    }

    /** One frond: {@code drop} is how far below the top log each step lies. A curl turns it aside after two steps. */
    private static void frond(Set<BlockPos> crown, BlockPos top, int way, int length, int curl,
                              java.util.function.IntUnaryOperator drop, boolean hangingTip) {
        length = Math.max(2, length);
        int x = 0, z = 0;
        for (int step = 1; step <= length; step++) {
            int[] towards = AROUND[step > 2 ? turn(way, curl) : way];
            x += towards[0];
            z += towards[1];
            crown.add(top.offset(x, -drop.applyAsInt(step), z));
        }
        if (hangingTip) crown.add(top.offset(x, -drop.applyAsInt(length) - 1, z));
    }
}
