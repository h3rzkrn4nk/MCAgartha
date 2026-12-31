package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaMagic;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Leylines on the surface (see {@link Leylines}): along a line, glowing flora grows thicker
 * (Vril crystal is placed later, by {@link LeylineOvergrowthFeature}, once vegetation stands);
 * at a node, a standing-stone ring rises around a Vril well rimmed with sun inlays, the only
 * place sun inlays generate, with a dormant Wayshrine beside the well (the Kindling ritual
 * relights it). Runs once per
 * chunk; writes stay within one block of the chunk except the ring, which stays within 8.
 */
public final class LeylineFeature extends Feature<NoneFeatureConfiguration> {
    private static final int RING_RADIUS = 7;
    /** Chance per column, times the line's strength, of a healing herb or (one in three) a glow
     *  fungus, on top of the biome's own plants: about one in every 40 blocks of soil. */
    private static final double FLORA_CHANCE = 0.06;
    /** Blocks east of the node centre where the ring's Wayshrine stands. */
    public static final int SHRINE_OFFSET = 3;

    /** The ring in the stone of its climate, by the biome tags the shrine sites use (generate_shrine_climates.py):
     *  the standing stones, the block that crowns each, and the well's bed and footing. */
    private record RingStone(TagKey<Biome> climate, Supplier<BlockState> stone, Supplier<BlockState> crown, Supplier<BlockState> bed) {
        static RingStone of(String climate, Supplier<? extends Block> stone, Supplier<? extends Block> crown, Supplier<? extends Block> bed) {
            return new RingStone(TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "shrine_climate/" + climate)),
                    () -> stone.get().defaultBlockState(), () -> crown.get().defaultBlockState(), () -> bed.get().defaultBlockState());
        }

        static RingStone at(WorldGenLevel level, BlockPos pos) {
            var biome = level.getBiome(pos);
            for (RingStone ring : CLIMATES) if (biome.is(ring.climate)) return ring;
            return TEMPERATE;
        }
    }

    private static final RingStone TEMPERATE = RingStone.of("temperate", AgarthaBlocks.MAW_STANDING_STONE,
            AgarthaBlocks.MAW_STANDING_STONE, () -> Blocks.CALCITE);
    private static final List<RingStone> CLIMATES = List.of(
            RingStone.of("cold", AgarthaBlocks.AGARTHA_STONE_BLUE_GREY, () -> Blocks.PACKED_ICE, () -> Blocks.CALCITE),
            RingStone.of("arid", () -> Blocks.CUT_SANDSTONE, () -> Blocks.CHISELED_SANDSTONE, () -> Blocks.SMOOTH_SANDSTONE),
            RingStone.of("volcanic", () -> Blocks.POLISHED_BASALT, () -> Blocks.CHISELED_POLISHED_BLACKSTONE, () -> Blocks.SMOOTH_BASALT),
            RingStone.of("tropical", AgarthaBlocks.VAEL_STONE_MOSSY, () -> Blocks.MOSS_BLOCK, () -> Blocks.CALCITE),
            RingStone.of("misty", AgarthaBlocks.AGARTHA_COBBLE_BLUE_GREY, AgarthaBlocks.VAEL_CARVED_STONE, () -> Blocks.CALCITE),
            RingStone.of("swamp", () -> Blocks.MOSSY_COBBLESTONE, () -> Blocks.MOSS_BLOCK, () -> Blocks.MUD_BRICKS));

    public LeylineFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        if (!LeylineGrowth.mayHaveStrength(level, context.origin())) return false;
        Leylines lines = Leylines.forSeed(level.getSeed());
        RandomSource random = context.random();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        boolean placed = false;

        Leylines.Node node = lines.nodeNear(x0 + 8, z0 + 8, 11.3);
        if (node != null && Math.floor(node.x()) >= x0 && Math.floor(node.x()) < x0 + 16
                && Math.floor(node.z()) >= z0 && Math.floor(node.z()) < z0 + 16) {
            placed |= ring(level, random, (int) Math.floor(node.x()), (int) Math.floor(node.z()));
        }

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz;
                double s = lines.strength(x + 0.5, z + 0.5);
                if (s < 0.3) continue;
                BlockPos top = surface(level, x, z);
                if (top == null) continue;
                BlockPos ground = top.below();
                if (random.nextDouble() < FLORA_CHANCE * s && level.getBlockState(ground).is(BlockTags.DIRT)
                        && lines.nodeNear(x + 0.5, z + 0.5, LeylineGrowth.WELL_CLEARING) == null) {
                    BlockState flora = random.nextInt(3) == 0
                            ? AgarthaBlocks.GLOW_FUNGI.get().defaultBlockState()
                            : AgarthaBlocks.HEALING_HERBS.get().defaultBlockState();
                    if (flora.canSurvive(level, top)) {
                        level.setBlock(top, flora, 2);
                        placed = true;
                    }
                }
            }
        }
        return placed;
    }

    /** First air block above solid, dry ground; null on water or an unsuitable top. */
    private static BlockPos surface(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        BlockPos top = new BlockPos(x, y, z);
        if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 8) return null;
        BlockState below = level.getBlockState(top.below());
        if (!below.getFluidState().isEmpty() || !below.isSolidRender(level, top.below())) return null;
        return level.getBlockState(top).isAir() ? top : null;
    }

    /** Standing stones in a ring around a small Vril well: a crystal spire in a shallow pool. */
    private static boolean ring(WorldGenLevel level, RandomSource random, int cx, int cz) {
        RingStone material = RingStone.at(level, new BlockPos(cx, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx, cz), cz));
        Set<Long> ring = new HashSet<>();
        BlockPos centre = surface(level, cx, cz);
        if (centre == null) {
            // On water or an odd top block: build the well and shrine on a raised footing at
            // the surface instead, so every node still gets its shrine.
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx, cz);
            if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 8) return false;
            centre = new BlockPos(cx, y, cz);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz <= 5) foundation(level, centre.offset(dx, -1, dz), material.bed.get());
            }
        }
        int stones = 8;
        double phase = random.nextDouble() * Math.PI;
        for (int i = 0; i < stones; i++) {
            double a = phase + i * Math.PI * 2 / stones;
            BlockPos base = surface(level, cx + (int) Math.round(Math.cos(a) * RING_RADIUS),
                    cz + (int) Math.round(Math.sin(a) * RING_RADIUS));
            if (base == null) continue;
            int h = 2 + random.nextInt(2);
            for (int y = -1; y < h; y++) {
                level.setBlock(base.above(y), (y == h - 1 ? material.crown : material.stone).get(), 2);
            }
            ring.add(ChunkPos.asLong(base.getX(), base.getZ()));
        }
        // The well: inlay rim, water ring, crystal spire, on level ground with open air above
        // (higher terrain is cut back, gaps under the rim filled), so nothing covers the rim.
        BlockPos floor = centre.below();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int d2 = dx * dx + dz * dz;
            if (d2 > 5) continue;
            BlockPos p = floor.offset(dx, 0, dz);
            for (int y = 1; y <= 4; y++) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), 2);
            if (d2 >= 4) {
                for (int y = 1; y <= 3 && !level.getBlockState(p.below(y)).isSolidRender(level, p.below(y)); y++)
                    level.setBlock(p.below(y), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(p, AgarthaBlocks.SUN_INLAY.get().defaultBlockState(), 2);
            } else if (d2 > 0) {
                level.setBlock(p.below(), material.bed.get(), 2);
                level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
            }
        }
        level.setBlock(floor, material.bed.get(), 2);
        for (int y = 0; y < 4; y++) level.setBlock(centre.above(y), AgarthaBlocks.VRIL_CRYSTAL.get().defaultBlockState(), 2);
        // A dormant Wayshrine beside the well: close enough that the well's crystal spire
        // counts toward a Kindling circle (Ritual.RADIUS) around a bowl set on the shrine.
        shrine(level, centre.offset(SHRINE_OFFSET, 0, 0), ring);
        return true;
    }

    /**
     * The node's Wayshrine at {@code pos}, level with the well, on a small terrace that always
     * holds it: the 3x3 around it (outside the well) is cut back to open air for four blocks
     * and given solid footing. {@link LeylineOvergrowthFeature} sets it again after vegetation
     * ({@link #restoreShrine}), and vegetation keeps clear of it ({@link LeylineGrowth#nearShrine}).
     */
    private static void shrine(WorldGenLevel level, BlockPos pos, Set<Long> ring) {
        BlockPos node = pos.offset(-SHRINE_OFFSET, 0, 0);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos p = pos.offset(dx, 0, dz);
            int wx = p.getX() - node.getX(), wz = p.getZ() - node.getZ();
            if (wx * wx + wz * wz <= 5) continue; // the well and its rim
            for (int y = 0; y <= 3; y++) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), 2);
            foundation(level, p.below(), Blocks.DIRT.defaultBlockState());
        }
        smoothShrineEdge(level, pos, node, ring);
        level.setBlock(pos, AgarthaMagic.WAYSHRINE.get().defaultBlockState(), 2);
    }

    /**
     * Blend the shrine's terrace into the surrounding ground. At the terrace edge the terrain
     * is at most two blocks above or below the floor, then the permitted difference grows by
     * two blocks per column. The well, its inlays and the standing stones are left intact.
     */
    private static void smoothShrineEdge(WorldGenLevel level, BlockPos shrine, BlockPos node, Set<Long> ring) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int floor = shrine.getY() - 1;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int distance = Math.max(Math.abs(dx), Math.abs(dz)) - 1;
            if (distance <= 0) continue;
            int x = shrine.getX() + dx, z = shrine.getZ() + dz;
            int wellX = x - node.getX(), wellZ = z - node.getZ();
            if (wellX * wellX + wellZ * wellZ <= 5) continue;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
            int ground = top;
            while (ground > level.getMinBuildHeight()) {
                BlockState state = level.getBlockState(cursor.set(x, ground, z));
                if (!state.isAir() && !state.canBeReplaced() && state.getFluidState().isEmpty()
                        && !(state.getBlock() instanceof net.minecraft.world.level.block.BushBlock)
                        && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)) break;
                ground--;
            }
            if (ground <= level.getMinBuildHeight()) continue;
            BlockState surface = level.getBlockState(cursor.set(x, ground, z));
            // Do not bury or remove parts of the standing-stone ring or another structure.
            if (ring.contains(ChunkPos.asLong(x, z))
                    || surface.is(AgarthaBlocks.SUN_INLAY.get())
                    || surface.hasBlockEntity()) continue;
            int high = floor + 2 * distance;
            int low = floor - 2 * distance;
            if (ground > high) {
                for (int y = top; y > high; y--) level.setBlock(cursor.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(cursor.set(x, high, z), surface, 2);
                VegetationGround.clearUnsupported(level, x, z, high + 1, top + 3);
            } else if (ground < low) {
                for (int y = ground + 1; y < low; y++) level.setBlock(cursor.set(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(cursor.set(x, low, z), surface, 2);
            }
        }
    }

    /** Fills {@code pos} and the gap under it (air, fluid, plants) with {@code fill}, up to 24
     *  blocks deep, so what stands on it has solid ground. Solid blocks are kept. */
    private static void foundation(WorldGenLevel level, BlockPos pos, BlockState fill) {
        BlockPos.MutableBlockPos p = pos.mutable();
        for (int i = 0; i < 24 && p.getY() > level.getMinBuildHeight(); i++, p.move(0, -1, 0)) {
            BlockState state = level.getBlockState(p);
            if (state.isSolidRender(level, p) && state.getFluidState().isEmpty()) return;
            level.setBlock(p, fill, 2);
        }
    }

    /**
     * Sets the node's Wayshrine again if anything replaced it, once vegetation has grown, for
     * the node whose shrine column lies in the chunk at ({@code x0}, {@code z0}). Its height is
     * read from the well's crystal spire (the shrine stands level with the spire's base).
     */
    static boolean restoreShrine(WorldGenLevel level, Leylines lines, int x0, int z0) {
        Leylines.Node node = lines.nodeNear(x0 + 8 - SHRINE_OFFSET, z0 + 8, 11.3);
        if (node == null) return false;
        int nx = (int) Math.floor(node.x()), nz = (int) Math.floor(node.z());
        int sx = nx + SHRINE_OFFSET;
        if (sx < x0 || sx >= x0 + 16 || nz < z0 || nz >= z0 + 16) return false;
        BlockState crystal = AgarthaBlocks.VRIL_CRYSTAL.get().defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(nx, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, nx, nz), nz);
        while (p.getY() > level.getMinBuildHeight() && !level.getBlockState(p).is(crystal.getBlock())) p.move(0, -1, 0);
        if (p.getY() <= level.getMinBuildHeight()) return false; // no well here: the ring never generated
        while (level.getBlockState(p.below()).is(crystal.getBlock())) p.move(0, -1, 0);
        BlockPos pos = new BlockPos(sx, p.getY(), nz);
        boolean changed = false;
        if (!level.getBlockState(pos).is(AgarthaMagic.WAYSHRINE.get())) {
            level.setBlock(pos, AgarthaMagic.WAYSHRINE.get().defaultBlockState(), 2);
            changed = true;
        }
        // Room on top for the Offering Bowl and the player.
        for (int y = 1; y <= 2; y++) {
            if (!level.getBlockState(pos.above(y)).isAir()) {
                level.setBlock(pos.above(y), Blocks.AIR.defaultBlockState(), 2);
                changed = true;
            }
        }
        foundation(level, pos.below(), Blocks.DIRT.defaultBlockState());
        return changed;
    }
}
