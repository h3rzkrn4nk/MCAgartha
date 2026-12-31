package dev.agartha.world;

import net.minecraft.core.BlockPos;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class TropicalPalmFeature extends Feature<NoneFeatureConfiguration> {
    private final Boolean inlandProfile;
    private final String saplingFamily;
    private static final ResourceKey<Biome> TROPICS = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "tropics")
    );
    private static final ResourceKey<Biome> TROPICS_BEACH = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "tropics_beach")
    );
    private static final ResourceKey<Biome> TROPICS_CLIFFS = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "tropics_cliffs")
    );
    public TropicalPalmFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        this(codec, null);
    }

    public TropicalPalmFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec, Boolean inlandProfile) {
        this(codec, inlandProfile, null);
    }

    private TropicalPalmFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec, Boolean inlandProfile, String saplingFamily) {
        super(codec);
        this.inlandProfile = inlandProfile;
        this.saplingFamily = saplingFamily;
    }

    /** The growth of a planted {@code family} sapling: palm, amber_laced_palm or vael_laced_palm. */
    public static TropicalPalmFeature fromSapling(String family) {
        return new TropicalPalmFeature(NoneFeatureConfiguration.CODEC, null, family);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        boolean cultivated = saplingFamily != null;
        if (!cultivated && !isTropicalBiome(level, origin)) {
            return reject("biome");
        }
        boolean inland = cultivated ? !level.getBiome(origin).is(TROPICS_BEACH) : level.getBiome(origin).is(TROPICS);
        if (inlandProfile != null && inlandProfile != inland) return reject("profile");

        // TreeGrower removes the sapling before placement. Use that exact position,
        // never a heightmap that could move the tree onto a roof or another tree.
        BlockPos ground = origin.below();
        BlockState soil = level.getBlockState(ground);
        if (!level.getFluidState(ground).isEmpty() || !(soil.is(BlockTags.DIRT) || soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.PODZOL) || soil.is(Blocks.MYCELIUM)
                || soil.is(Blocks.SAND) || soil.is(Blocks.RED_SAND) || soil.is(Blocks.FARMLAND))) {
            return reject("soil/"+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(soil.getBlock()));
        }

        var random = context.random();
        // Near leylines natural palms are more often laced and half again as tall; on and
        // near one, always.
        boolean leyline = !cultivated && LeylineGrowth.near(level, origin);
        boolean big = !cultivated && LeylineGrowth.big(level, origin, random);
        // Planted palms lean any way; on the shore most lean out over the water.
        int lean = random.nextInt(4) * 2;
        if (!cultivated && !inland && random.nextInt(10) < 7) lean = downhill(level, origin, lean);
        PalmShape shape = PalmShape.plan(random, inland, cultivated, big, lean);
        Map<BlockPos, Direction.Axis> trunk = new LinkedHashMap<>();
        shape.trunk().forEach((at, axis) -> trunk.put(at.offset(origin), axis));
        List<BlockPos> crown = shape.crown().stream().map(at -> at.offset(origin)).toList();
        for (BlockPos pos : crown) if (pos.getY() >= level.getMaxBuildHeight() - 1) return false;
        for (BlockPos trunkPos : trunk.keySet()) {
            if (!level.isEmptyBlock(trunkPos) || !level.getFluidState(trunkPos).isEmpty()) {
                return reject("trunk/"+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(trunkPos).getBlock()));
            }
        }

        // Natural palms keep walkable gaps: no other trunk within 5 blocks, low (dwarf and sweeping palms) or at mid-height.
        if (!cultivated) {
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                if ((dx == 0 && dz == 0) || dx * dx + dz * dz > 25) continue;
                for (int up = 0; up <= 2; up += 2) {
                    if (level.getBlockState(origin.offset(dx, up, dz)).is(BlockTags.LOGS)) return reject("spacing");
                }
            }
        }
        String family = cultivated ? saplingFamily : leyline ? lacedFamily(random) : naturalFamily(random, LeylineGrowth.lacedChance(level, origin));
        // Check the whole selected crown before writing anything. Failed growth
        // leaves TreeGrower free to restore the sapling without a partial tree.
        for (BlockPos pos : crown) {
            BlockState existing = level.getBlockState(pos);
            // replaceable_by_trees includes leaves; crowns must not interlock into a continuous grove.
            if (!level.getFluidState(pos).isEmpty() || existing.is(BlockTags.LEAVES)
                    || !(existing.isAir() || existing.is(BlockTags.REPLACEABLE_BY_TREES))) return reject("crown/"+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(existing.getBlock()));
        }
        trunk.forEach((pos, axis) -> level.setBlock(pos,
                palmState(context,family,"log").setValue(RotatedPillarBlock.AXIS, axis), 2));
        for (BlockPos pos : crown) {
            level.setBlock(pos,palmState(context,family,"leaves").setValue(LeavesBlock.PERSISTENT,true),2);
        }
        BlockState cluster = dev.agartha.registry.AgarthaFlora.block("coconut_cluster").defaultBlockState();
        for (BlockPos at : shape.fruit()) {
            BlockPos fruit = at.offset(origin);
            if (level.isEmptyBlock(fruit) && cluster.canSurvive(level,fruit)) level.setBlock(fruit,cluster,2);
        }
        return true;
    }

    /** The way the ground, or the sea floor, falls furthest within eight blocks; level ground keeps {@code lean}. */
    private static int downhill(WorldGenLevel level, BlockPos origin, int lean) {
        int best = lean, lowest = Integer.MAX_VALUE;
        for (int turn = 0; turn < 8; turn += 2) {
            int way = (lean + turn) % 8;
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,
                    origin.getX() + PalmShape.AROUND[way][0] * 8, origin.getZ() + PalmShape.AROUND[way][1] * 8);
            if (floor < lowest) {
                lowest = floor;
                best = way;
            }
        }
        return best;
    }

    /** A natural palm is laced 2 times in 5, as other laced trees are: Amber or Violet evenly. */
    static String naturalFamily(net.minecraft.util.RandomSource random) {
        return naturalFamily(random, LacedTreeFeature.LACED_CHANCE);
    }

    /** As above, laced at {@code chance} (falling with distance from the nearest leyline). */
    static String naturalFamily(net.minecraft.util.RandomSource random, double chance) {
        if (random.nextDouble() >= chance) return "palm";
        return random.nextBoolean() ? "amber_laced_palm" : "vael_laced_palm";
    }

    static String lacedFamily(net.minecraft.util.RandomSource random) {
        return random.nextBoolean() ? "amber_laced_palm" : "vael_laced_palm";
    }

    private static boolean reject(String reason){dev.agartha.validation.FeatureEvidence.record("palm_reject/"+reason,false);return false;}
    private static boolean isTropicalBiome(WorldGenLevel level, BlockPos pos) {
        var biome = level.getBiome(pos);
        return biome.is(TROPICS) || biome.is(TROPICS_BEACH) || biome.is(TROPICS_CLIFFS);
    }

    private static BlockState palmState(FeaturePlaceContext<NoneFeatureConfiguration> context, String family, String part) {
        // Match the guide's 45% crystal mix for natural and cultivated laced palms.
        String selected = !family.equals("palm") && context.random().nextInt(100)<45 ? family : "palm";
        return dev.agartha.registry.AgarthaFlora.block(selected+"_"+part).defaultBlockState();
    }
}
