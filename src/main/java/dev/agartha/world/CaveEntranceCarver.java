package dev.agartha.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.carver.CarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import org.apache.commons.lang3.mutable.MutableBoolean;

/**
 * An occasional way down: a mouth in the ground, by a hillside where there is one, and a winding
 * tunnel, never too steep to walk, to a real cave. Agartha's caves keep 15 blocks of rock over
 * them ({@link GuardedCaveDensity}), so nothing else joins them to the surface.
 *
 * <p>The tunnel is planned once from the terrain's plan, before any of its chunks exist, and each chunk
 * it crosses digs its own part. No cave within reach means no entrance. Land chunks take their
 * carvers from the biome at Y0, so the cave biomes there list this one ({@code dev/generators/cave_carvers.py}).
 */
public final class CaveEntranceCarver extends WorldCarver<CarverConfiguration> {
    /** Farthest a tunnel runs from its mouth; Minecraft lets a carver cross 8 chunks. */
    static final int REACH = 100;
    private static final int NEAREST = 28, SEA_LEVEL = 105, HIGHEST_MOUTH = 190;
    /** Steepest descent, in blocks down per block along. */
    static final double STEEPEST = 0.7;
    /** Rock over the tunnel, once it is under ground; and how far along it must be. */
    private static final int COVER = 7, MOUTH = 16;
    private static final int MOUTH_TRIES = 6, REMEMBERED = 1024;

    /** One bead of the tunnel. */
    record Node(double x, double y, double z, double radius) {}

    private record Key(RandomState world, ChunkPos chunk, long seed) {}
    private static final Map<Key, List<Node>> PLANS = new ConcurrentHashMap<>();

    public CaveEntranceCarver() {
        super(CarverConfiguration.CODEC.codec());
    }

    @Override
    public boolean isStartChunk(CarverConfiguration config, RandomSource random) {
        return random.nextFloat() <= config.probability;
    }

    @Override
    public boolean carve(CarvingContext context, CarverConfiguration config, ChunkAccess chunk, Function<BlockPos, Holder<Biome>> biomes,
            RandomSource random, Aquifer aquifer, ChunkPos source, CarvingMask mask) {
        List<Node> tunnel = plan(context.randomState(), source, random.nextLong(), biomes);
        if (tunnel.isEmpty()) return false;
        // Under a structure the tunnel stays shut near the surface, so that nothing loses its footing.
        boolean built = chunk.hasAnyStructureReferences();
        double floor = tunnel.getFirst().y() - 14;
        boolean carved = false;
        for (Node node : tunnel) {
            if (built && node.y() > floor) continue;
            carved |= carveEllipsoid(context, config, chunk, biomes, aquifer, node.x(), node.y(), node.z(), node.radius(), node.radius() * 0.95,
                    mask, (c, x, y, z, worldY) -> y <= -0.65 || x * x + y * y + z * z >= 1);
        }
        return carved;
    }

    /** Digs through any rock. The aquifer has no say: its rock barriers would wall the tunnel off. Water already
     *  there stays, and trickles in where the tunnel cuts its side. */
    @Override
    protected boolean carveBlock(CarvingContext context, CarverConfiguration config, ChunkAccess chunk, Function<BlockPos, Holder<Biome>> biomes,
            CarvingMask mask, BlockPos.MutableBlockPos pos, BlockPos.MutableBlockPos beside, Aquifer aquifer, MutableBoolean grass) {
        BlockState state = chunk.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getBlock().defaultDestroyTime() < 0) return false;
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM)) grass.setTrue();
        chunk.setBlockState(pos, AIR, false);
        for (Direction side : Direction.values()) {
            beside.setWithOffset(pos, side);
            if (side != Direction.DOWN && chunk.getPos().equals(new ChunkPos(beside)) && !chunk.getBlockState(beside).getFluidState().isEmpty()) {
                chunk.markPosForPostprocessing(beside.immutable());
            }
        }
        beside.setWithOffset(pos, Direction.DOWN);
        if (grass.isTrue() && chunk.getBlockState(beside).is(Blocks.DIRT)) {
            context.topMaterial(biomes, chunk, beside, false).ifPresent(top -> chunk.setBlockState(beside, top, false));
        }
        return true;
    }

    /** The tunnel that starts in {@code source}, mouth first; empty if none fits. */
    static List<Node> plan(RandomState world, ChunkPos source, long seed, Function<BlockPos, Holder<Biome>> biomes) {
        Key key = new Key(world, source, seed);
        List<Node> known = PLANS.get(key);
        if (known != null) return known;
        List<Node> made = new Planner(world, new LegacyRandomSource(seed), biomes).make(source);
        if (PLANS.size() >= REMEMBERED) PLANS.clear();
        PLANS.put(key, made);
        return made;
    }

    private record Planner(RandomState world, RandomSource random, Function<BlockPos, Holder<Biome>> biomes) {
        private record Mouth(double x, double z, double ground, double slope, double uphill) {}
        private record Goal(double x, double y, double z, double cost, double along) {}

        private double ground(double x, double z) {
            // 1.21.1 has no 2D surface level: invert the converted density, (surface - y) / 32 + 0.390625 + 1/64
            // (tools/port_to_1_21_1.py), read at y = 0.
            return (world.router().initialDensityWithoutJaggedness().compute(new DensityFunction.SinglePointContext(Mth.floor(x), 0, Mth.floor(z)))
                    - 0.390625 - 1.0 / 64.0) * 32.0;
        }

        private boolean open(double x, double y, double z) {
            return world.router().finalDensity().compute(new DensityFunction.SinglePointContext(Mth.floor(x), Mth.floor(y), Mth.floor(z))) < 0;
        }

        List<Node> make(ChunkPos source) {
            Mouth mouth = mouth(source);
            if (mouth == null) return List.of();
            for (Goal goal : goals(mouth)) {
                Optional<List<Node>> tunnel = tunnel(mouth, goal);
                if (tunnel.isPresent()) return tunnel.get();
            }
            return List.of();
        }

        /** The steepest of a few spots, so that most mouths open into a hillside. */
        private Mouth mouth(ChunkPos source) {
            Mouth best = null;
            for (int i = 0; i < MOUTH_TRIES; i++) {
                double x = source.getMinBlockX() + random.nextInt(16) + 0.5, z = source.getMinBlockZ() + random.nextInt(16) + 0.5, ground = ground(x, z);
                if (ground < SEA_LEVEL + 5 || ground > HIGHEST_MOUTH) continue;
                double dx = (ground(x + 6, z) - ground(x - 6, z)) / 12, dz = (ground(x, z + 6) - ground(x, z - 6)) / 12, slope = Math.hypot(dx, dz);
                if (best == null || slope > best.slope()) best = new Mouth(x, z, ground, slope, slope > 0.08 ? Math.atan2(dz, dx) : random.nextDouble() * Mth.TWO_PI);
            }
            return best == null || biomes.apply(BlockPos.containing(best.x(), best.ground(), best.z()))
                    .unwrapKey().map(key -> key.location().getPath().equals("volcano")).orElse(true) ? null : best;
        }

        /** Roomy caves ahead of the mouth that a walkable slope can reach: dry ones first, then the shortest way. */
        private List<Goal> goals(Mouth mouth) {
            List<Goal> found = new ArrayList<>();
            for (int step = -4; step <= 4; step++) {
                double angle = mouth.uphill() + step * 0.3;
                for (int along = NEAREST; along <= REACH; along += 9) {
                    double x = mouth.x() + Math.cos(angle) * along, z = mouth.z() + Math.sin(angle) * along;
                    for (int y = 86; y >= 20 && mouth.ground() - y <= along * STEEPEST; y -= 5) {
                        if (!open(x, y, z) || !roomy(x, y, z)) continue;
                        // Come out on the floor, not halfway up the wall.
                        double floor = y;
                        while (floor > 12 && open(x, floor - 1, z)) floor--;
                        double wet = wetness(x, floor, z);
                        if (mouth.ground() - floor <= along * STEEPEST && wet <= 0.5) {
                            found.add(new Goal(x, floor + 1.6, z, along + Math.abs(step) * 6 + (wet > 0 ? 80 : 0), along));
                        }
                        break;
                    }
                }
            }
            found.sort(Comparator.comparingDouble(Goal::cost));
            return found;
        }

        /** How likely the aquifer ({@link Aquifer}) fills the spot: above 0 it may, by 0.5 it surely does. */
        private double wetness(double x, double y, double z) {
            double shallow = Mth.clampedMap(ground(x, z) + 8 - y, 0, 64, 1, 0);
            double flood = world.router().fluidLevelFloodednessNoise().compute(new DensityFunction.SinglePointContext(Mth.floor(x), Mth.floor(y), Mth.floor(z)));
            return Mth.clamp(flood, -1, 1) - Mth.map(shallow, 1, 0, -0.8, 0.4);
        }

        private boolean roomy(double x, double y, double z) {
            int open = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (open(x + dx * 6, y + dy * 3, z + dz * 6)) open++;
            }
            return open >= 9;
        }

        /** Beads from the mouth to the goal, winding sideways; none if the way comes out again, or under water. */
        private Optional<List<Node>> tunnel(Mouth mouth, Goal goal) {
            double dx = (goal.x() - mouth.x()) / goal.along(), dz = (goal.z() - mouth.z()) / goal.along();
            double top = mouth.ground() + 1.5, drop = (top - goal.y()) / goal.along();
            double wind = 3 + random.nextDouble() * 4, turns = 1 + random.nextInt(2), wide = 2.6 + random.nextDouble() * 0.8, swell = random.nextDouble() * Mth.TWO_PI;
            List<Node> nodes = new ArrayList<>();
            for (double along = -2; along <= goal.along(); along++) {
                double part = Math.max(0, along / goal.along()), side = wind * Math.sin(part * turns * Math.PI) * Math.min(1, part * 4);
                double x = mouth.x() + dx * along - dz * side, z = mouth.z() + dz * along + dx * side, y = top - drop * along;
                double radius = wide + 0.5 * Math.sin(along * 0.23 + swell) + Math.max(0, 1 - along / 8) * 0.8;
                double ground = ground(x, z);
                if (y > SEA_LEVEL - 25 && Math.min(ground, Math.min(ground(x - dz * 7, z + dx * 7), ground(x + dz * 7, z - dx * 7))) < SEA_LEVEL + 3) {
                    return Optional.empty();
                }
                if (along > MOUTH && y + radius + COVER > ground) return Optional.empty();
                nodes.add(new Node(x, y, z, radius));
            }
            return Optional.of(List.copyOf(nodes));
        }
    }
}
