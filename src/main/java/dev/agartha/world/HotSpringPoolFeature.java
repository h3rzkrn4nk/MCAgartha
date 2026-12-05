package dev.agartha.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Irregular hot spring pools (HotSpringShape), long basins and clusters of small pools,
 * sealed in grassy and mossy banks; a lower pool in a cluster is fed from the higher one. Preflight the complete footprint before any write: no partial coastal
 * pools. Rolling ground rarely offers a flat footprint at one random point, so a few spots
 * in the origin's chunk are tried.
 */
public class HotSpringPoolFeature extends Feature<NoneFeatureConfiguration> {
    public HotSpringPoolFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) { super(codec); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var random = context.random();
        var origin = context.origin();
        Pool main = placeAt(context, origin, false, Integer.MAX_VALUE);
        for (int i = 0; main == null && i < retries(); i++) {
            BlockPos at = new BlockPos((origin.getX() & ~15) + random.nextInt(16), origin.getY(),
                    (origin.getZ() & ~15) + random.nextInt(16));
            main = placeAt(context, at, false, Integer.MAX_VALUE);
        }
        if (main == null) return false;
        // A neighbouring spring's pool close by: the higher of the two spills into the other.
        if (satellites()) {
            End other = neighbourPool(context, main);
            if (other != null) {
                End own = End.of(main);
                if (other.level() <= own.level()) channel(context, own, other, "hot_spring_channel_main");
                else channel(context, other, own, "hot_spring_channel_main");
            }
        }
        // Most springs come in clusters of small satellite pools, downhill where the ground
        // falls away: a lower pool is fed from the higher one through a stepped channel.
        if (satellites() && random.nextInt(100) < SATELLITE_PERCENT) {
            int count = 1 + random.nextInt(3);
            java.util.List<BlockPos> spots = downhill(context, main, random);
            for (int i = 0; i < count && !spots.isEmpty(); i++) {
                Pool satellite = null;
                while (satellite == null && !spots.isEmpty()) satellite = placeAt(context, spots.removeFirst(), true, main.top());
                if (satellite == null) break;
                dev.agartha.validation.FeatureEvidence.record(
                        satellite.top() < main.top() ? "hot_spring_satellite/lower" : "hot_spring_satellite/level", true);
                if (satellite.top() < main.top()) channel(context, End.of(main), End.of(satellite), "hot_spring_channel");
                // The next satellite goes elsewhere around the spring.
                BlockPos placed = satellite.centre();
                spots.removeIf(p -> p.distManhattan(placed) < 12);
            }
        }
        return true;
    }

    /** Removes blocks in the column, bottom up, that can no longer stand (plants whose ground
     *  was cut away; a tall plant's top goes with its bottom). */
    private static void clearUnsupported(net.minecraft.world.level.WorldGenLevel level, int x, int z, int fromY, int toY) {
        var pos = new BlockPos.MutableBlockPos();
        for (int y = fromY; y <= toY; y++) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (state.isAir() || !state.getFluidState().isEmpty() || state.isSolidRender(level, pos)) continue;
            // Mushrooms fail their light check before lighting exists: judge them by their footing.
            boolean stands = state.getBlock() instanceof net.minecraft.world.level.block.MushroomBlock
                    ? level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                    : state.canSurvive(level, pos);
            if (!stands) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** A placed pool: its centre column, rim level (the water surface is one below) and shape. */
    private record Pool(BlockPos centre, int top, HotSpringShape shape) {}

    /** The surface heightmap: worldgen's own during generation, the live one in a loaded level. */
    private static Heightmap.Types surfaceMap(net.minecraft.world.level.WorldGenLevel level) {
        return level instanceof net.minecraft.server.level.ServerLevel
                ? Heightmap.Types.MOTION_BLOCKING_NO_LEAVES : Heightmap.Types.WORLD_SURFACE_WG;
    }

    /** Share of springs (percent) that get satellite pools. */
    private static final int SATELLITE_PERCENT = 70;

    /**
     * Spots for satellite pools around {@code main}, lowest first: a few blocks past the main
     * pool's own shore in a dozen directions, kept to those below its rim and far enough
     * inside the feature's write area for a small pool.
     */
    private static java.util.List<BlockPos> downhill(FeaturePlaceContext<NoneFeatureConfiguration> context, Pool main,
            net.minecraft.util.RandomSource random) {
        int chunkX = context.origin().getX() & ~15, chunkZ = context.origin().getZ() & ~15;
        BlockPos centre = main.centre();
        java.util.List<BlockPos> spots = new java.util.ArrayList<>();
        java.util.Map<BlockPos, Integer> heights = new java.util.HashMap<>();
        for (int i = 0; i < 12; i++) {
            double a = (i + random.nextDouble()) * Math.PI * 2 / 12, cos = Math.cos(a), sin = Math.sin(a);
            int reach = 0;
            for (int r = 1; r <= 16; r++) {
                if (main.shape().water((int) Math.round(cos * r), (int) Math.round(sin * r))) reach = r;
            }
            double d = reach + 7 + random.nextInt(4);
            BlockPos at = centre.offset((int) Math.round(cos * d), 0, (int) Math.round(sin * d));
            if (at.getX() < chunkX - 10 || at.getX() > chunkX + 25 || at.getZ() < chunkZ - 10 || at.getZ() > chunkZ + 25) continue;
            int y = context.level().getHeight(surfaceMap(context.level()), at.getX(), at.getZ()) - 1;
            if (y >= main.top()) continue;
            heights.put(at, y);
            spots.add(at);
        }
        spots.sort(java.util.Comparator.comparingInt(heights::get));
        return spots;
    }

    /** One end of a stream: where it starts, its water surface and which columns hold its water. */
    private record End(BlockPos at, int level, java.util.function.BiPredicate<Integer, Integer> water) {
        static End of(Pool pool) {
            int cx = pool.centre().getX(), cz = pool.centre().getZ();
            return new End(pool.centre(), pool.top() - 1, (x, z) -> pool.shape().water(x - cx, z - cz));
        }
    }

    /** Share of streams (percent) that run two blocks wide. */
    private static final int WIDE_PERCENT = 50;
    /** How far (blocks, from the main pool's centre) another spring's pool may lie to be joined. */
    private static final int JOIN_REACH = 26;

    /**
     * Another spring's pool near {@code main}, already in the world: the closest column of
     * standing hot-spring water at least two deep, outside {@code main}'s own shell and within
     * the feature's write area, at most six blocks above or below its surface. Null if none.
     */
    private static End neighbourPool(FeaturePlaceContext<NoneFeatureConfiguration> context, Pool main) {
        var level = context.level();
        int chunkX = context.origin().getX() & ~15, chunkZ = context.origin().getZ() & ~15;
        int cx = main.centre().getX(), cz = main.centre().getZ();
        var map = surfaceMap(level);
        var pos = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        int bestY = 0;
        double bestDist = Double.MAX_VALUE;
        for (int x = chunkX - 14; x <= chunkX + 29; x++) {
            for (int z = chunkZ - 14; z <= chunkZ + 29; z++) {
                int dx = x - cx, dz = z - cz;
                double dist = dx * dx + dz * dz;
                if (dist > JOIN_REACH * JOIN_REACH || dist >= bestDist) continue;
                if (main.shape().footprint(dx, dz) || main.shape().water(dx, dz)) continue;
                int y = level.getHeight(map, x, z) - 1;
                if (Math.abs(y - (main.top() - 1)) > 6) continue;
                if (!level.getFluidState(pos.set(x, y, z)).isSourceOfType(net.minecraft.world.level.material.Fluids.WATER)) continue;
                if (!level.getFluidState(pos.set(x, y - 1, z)).isSourceOfType(net.minecraft.world.level.material.Fluids.WATER)) continue;
                if (!level.getBiome(pos.set(x, y, z)).is(ResourceLocation.fromNamespaceAndPath("agartha", "hot_springs"))) continue;
                best = new BlockPos(x, y, z);
                bestY = y;
                bestDist = dist;
            }
        }
        if (best == null) return null;
        int waterY = bestY;
        return new End(best, waterY, (x, z) -> level.getFluidState(new BlockPos(x, waterY, z)).is(net.minecraft.world.level.material.Fluids.WATER));
    }

    /**
     * A stream from the higher body of water down to the lower one: a 4-connected path of
     * water, one or two blocks wide, stepping down from the upper surface to the lower, with
     * a bed, banks on both sides and open air above, so the upper pool visibly spills into
     * the lower. Skipped when the path leaves the feature's write area or crosses anything
     * but terrain or a third body of water.
     */
    private boolean channel(FeaturePlaceContext<NoneFeatureConfiguration> context, End upper, End lower, String evidence) {
        var level = context.level();
        var random = context.random();
        java.util.List<BlockPos> path = new java.util.ArrayList<>();
        int ax = upper.at().getX(), az = upper.at().getZ();
        int bx = lower.at().getX(), bz = lower.at().getZ();
        int steps = Math.max(1, (Math.abs(bx - ax) + Math.abs(bz - az)) * 4);
        int px = ax, pz = az;
        boolean reached = false;
        for (int k = 1; k <= steps && !reached; k++) {
            int x = (int) Math.round(ax + (bx - ax) * (double) k / steps);
            int z = (int) Math.round(az + (bz - az) * (double) k / steps);
            if (x == px && z == pz) continue;
            // Water flows only sideways, never diagonally: turn a corner as a cell of its own.
            BlockPos[] cells = x != px && z != pz
                    ? new BlockPos[] {new BlockPos(x, 0, pz), new BlockPos(x, 0, z)} : new BlockPos[] {new BlockPos(x, 0, z)};
            px = x;
            pz = z;
            for (BlockPos cell : cells) {
                if (upper.water().test(cell.getX(), cell.getZ())) { path.clear(); continue; }
                if (lower.water().test(cell.getX(), cell.getZ())) { reached = true; break; }
                path.add(cell);
            }
        }
        if (path.isEmpty() || !reached) { dev.agartha.validation.FeatureEvidence.record(evidence, false); return false; }
        int from = upper.level(), to = lower.level();
        // Every water cell with its surface level; a wide stream adds a cell beside each
        // path cell, across the stream's main direction.
        java.util.Map<BlockPos, Integer> cells = new java.util.LinkedHashMap<>();
        boolean wide = random.nextInt(100) < WIDE_PERCENT;
        int sideX = Math.abs(bx - ax) >= Math.abs(bz - az) ? 0 : (random.nextBoolean() ? 1 : -1);
        int sideZ = sideX == 0 ? (random.nextBoolean() ? 1 : -1) : 0;
        for (int i = 0; i < path.size(); i++) {
            int wy = path.size() == 1 ? from : (int) Math.round(from + (to - from) * (double) i / (path.size() - 1));
            BlockPos c = path.get(i);
            cells.merge(c, wy, Math::min);
            if (wide) {
                BlockPos side = c.offset(sideX, 0, sideZ);
                if (!upper.water().test(side.getX(), side.getZ()) && !lower.water().test(side.getX(), side.getZ()))
                    cells.merge(side, wy, Math::min);
            }
        }
        // Writes stay within one chunk of the feature's own chunk.
        int chunkX = context.origin().getX() & ~15, chunkZ = context.origin().getZ() & ~15;
        for (BlockPos c : cells.keySet()) {
            if (c.getX() - 1 < chunkX - 16 || c.getX() + 1 > chunkX + 31 || c.getZ() - 1 < chunkZ - 16 || c.getZ() + 1 > chunkZ + 31) {
                dev.agartha.validation.FeatureEvidence.record(evidence, false);
                return false;
            }
        }
        var pos = new BlockPos.MutableBlockPos();
        // Preflight: terrain or air around the stream, no other water.
        for (var e : cells.entrySet()) {
            BlockPos c = e.getKey();
            int wy = e.getValue();
            for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
                int x = c.getX() + ox, z = c.getZ() + oz;
                boolean ownWater = upper.water().test(x, z) || lower.water().test(x, z);
                for (int y = wy - 1; y <= wy + 3; y++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if ((!state.getFluidState().isEmpty() && !ownWater)
                            || (!state.isAir() && state.getFluidState().isEmpty() && !terrain(state) && !state.canBeReplaced())) {
                        dev.agartha.validation.FeatureEvidence.record(evidence, false);
                        return false;
                    }
                }
            }
        }
        Palette palette = Palette.values()[random.nextInt(Palette.values().length)];
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (var e : cells.entrySet()) {
            BlockPos c = e.getKey();
            int wy = e.getValue();
            // Banks first, then the stream itself, so a turn's bank never covers water.
            for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
                if (cells.containsKey(c.offset(ox, 0, oz))) continue;
                for (int y = wy - 1; y <= wy; y++) {
                    pos.set(c.getX() + ox, y, c.getZ() + oz);
                    BlockState state = level.getBlockState(pos);
                    if (state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced()))
                        level.setBlock(pos, y == wy ? palette.top(random) : palette.fill(), 2);
                }
            }
            for (int y = wy - 4; y < wy - 1; y++) {
                pos.set(c.getX(), y, c.getZ());
                if (!level.getBlockState(pos).isSolidRender(level, pos)) level.setBlock(pos, palette.fill(), 2);
            }
            minX = Math.min(minX, c.getX()); maxX = Math.max(maxX, c.getX());
            minZ = Math.min(minZ, c.getZ()); maxZ = Math.max(maxZ, c.getZ());
            minY = Math.min(minY, wy); maxY = Math.max(maxY, wy);
        }
        for (var e : cells.entrySet()) {
            BlockPos c = e.getKey();
            int wy = e.getValue();
            level.setBlock(pos.set(c.getX(), wy - 1, c.getZ()), palette.floor(random), 2);
            level.setBlock(pos.set(c.getX(), wy, c.getZ()), Blocks.WATER.defaultBlockState(), 2);
            for (int y = wy + 1; y <= wy + 3; y++) {
                pos.set(c.getX(), y, c.getZ());
                if (level.getFluidState(pos).isEmpty()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++)
                clearUnsupported(level, c.getX() + ox, c.getZ() + oz, wy, wy + 6);
        }
        WorldgenFluids.activate(level, minX - 1, minY, minZ - 1, maxX + 1, maxY + 1, maxZ + 1);
        dev.agartha.validation.FeatureEvidence.record(evidence, true);
        if (wide) dev.agartha.validation.FeatureEvidence.record(evidence + "/wide", true);
        return true;
    }

    /** Places a pool at {@code origin}; a satellite must sit no higher than {@code maxTop}. */
    private Pool placeAt(FeaturePlaceContext<NoneFeatureConfiguration> context, BlockPos origin, boolean satellite, int maxTop) {
        var level = context.level();
        var random = context.random();
        if (!level.getBiome(origin).is(ResourceLocation.fromNamespaceAndPath("agartha", "hot_springs"))) return null;
        int cx = origin.getX(), cz = origin.getZ();
        var surfaceMap=surfaceMap(level);
        int top = level.getHeight(surfaceMap, cx, cz) - 1;
        if (top <= 106 || top >= level.getMaxBuildHeight() - 3) return null;
        if (top > maxTop) return null;
        boolean basin = !satellite && random.nextInt(4) == 0;
        HotSpringShape shape = satellite ? HotSpringShape.create(random, false, 0, 6.0)
                : HotSpringShape.create(random, basin, extraRadius(random));
        int extent = shape.extent;
        // Writes stay within one chunk of the feature's own chunk.
        int chunkX = context.origin().getX() & ~15, chunkZ = context.origin().getZ() & ~15;
        if (cx - extent < chunkX - 16 || cx + extent > chunkX + 31 || cz - extent < chunkZ - 16 || cz + extent > chunkZ + 31) return null;
        int bottom = top - shape.maxDepth - 1;
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -extent; dx <= extent; dx++) {
            for (int dz = -extent; dz <= extent; dz++) {
                if (!shape.footprint(dx, dz)) continue;
                int surface = level.getHeight(surfaceMap, cx + dx, cz + dz) - 1;
                // Lower shore columns are built up to the waterline and higher ones cut back, so
                // springs settle into rolling ground.
                if (surface <= 105 || Math.abs(surface - top) > 6) return null;
                for (int y = bottom; y <= surface; y++) {
                    pos.set(cx + dx, y, cz + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty() || level.getBlockEntity(pos) != null
                            || !terrain(state)) return null;
                }
                // No water just outside the shell either: neighbouring pools never merge.
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    for (int y = bottom; y <= top; y++) {
                        if (!level.getFluidState(pos.set(cx + dx + dir.getStepX(), y, cz + dz + dir.getStepZ())).isEmpty()) return null;
                    }
                }
            }
        }
        Palette palette = Palette.values()[random.nextInt(Palette.values().length)];
        for (int dx = -extent; dx <= extent; dx++) {
            for (int dz = -extent; dz <= extent; dz++) {
                if (!shape.footprint(dx, dz)) continue;
                boolean interior = shape.water(dx, dz);
                int waterBottom = top - shape.depth(dx, dz);
                int surface = level.getHeight(surfaceMap, cx + dx, cz + dz) - 1;
                for (int y = bottom; y <= Math.max(top, surface); y++) {
                    pos.set(cx + dx, y, cz + dz);
                    BlockState state = interior && y >= waterBottom && y < top
                            ? Blocks.WATER.defaultBlockState()
                            : interior && y >= top ? Blocks.AIR.defaultBlockState()
                            : y == top ? palette.top(random)
                            : y > top ? Blocks.AIR.defaultBlockState()
                            // A bank raised above the old ground shows its side: moss, not bare dirt.
                            : !interior && y > surface ? Blocks.MOSS_BLOCK.defaultBlockState()
                            : interior && y == waterBottom - 1 ? palette.floor(random) : palette.fill();
                    level.setBlock(pos, state, 2);
                }
                // Plants that stood on ground cut back for the spring would float: remove them.
                clearUnsupported(level, cx + dx, cz + dz, top, Math.max(top, surface) + 3);
            }
        }
        finishPool(level, new BlockPos(cx, top - shape.depth(0, 0) - 1, cz));
        int[] b = shape.waterBounds();
        WorldgenFluids.activate(level, cx + b[0], top - shape.maxDepth, cz + b[1], cx + b[2], top - 1, cz + b[3]);
        return new Pool(origin, top, shape);
    }

    /** Rim and floor materials, one per spring: grassy, mossy or mixed banks over dirt. */
    private enum Palette {
        GRASSY, MOSSY, MIXED;

        BlockState top(net.minecraft.util.RandomSource r) {
            int moss = switch (this) { case GRASSY -> 2; case MOSSY -> 8; case MIXED -> 5; };
            return r.nextInt(10) < moss ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        }

        BlockState floor(net.minecraft.util.RandomSource r) {
            return switch (this) {
                case GRASSY -> r.nextInt(3) == 0 ? Blocks.CLAY.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                case MOSSY -> Blocks.MOSS_BLOCK.defaultBlockState();
                case MIXED -> r.nextBoolean() ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
            };
        }

        BlockState fill() {
            return Blocks.DIRT.defaultBlockState();
        }
    }
    /** Further spots in the origin's chunk tried when the first one is not flat enough. */
    protected int retries() { return 6; }
    /** Whether small satellite pools may cluster around this spring. */
    protected boolean satellites() { return true; }
    protected void finishPool(net.minecraft.world.level.WorldGenLevel level, BlockPos floor) {}
    /** Added to both pool radii; geysers sit in wider sinter basins. */
    protected int extraRadius(net.minecraft.util.RandomSource random) { return 0; }
    private static boolean terrain(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.CALCITE) || state.is(Blocks.TUFF)
                || state.is(dev.agartha.registry.AgarthaBlocks.VAEL_STONE) || state.is(BlockTags.SAND)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SNOW)
                || state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.PACKED_MUD);
    }
}
