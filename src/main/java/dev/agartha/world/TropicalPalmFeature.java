package dev.agartha.world;

import net.minecraft.core.BlockPos;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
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
    private static final int[][] FROND_DIRECTIONS = {
            {1, 0}, {1, 1}, {0, 1}, {-1, 1},
            {-1, 0}, {-1, -1}, {0, -1}, {1, -1}
    };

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
        int groundY = ground.getY();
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
        // Shape: 0 straight, 1 leaning, 2 bent (vertical then curving), 3 twin fork, 4 young.
        int shape = cultivated ? random.nextInt(3) : pick(random.nextInt(100), 30, 28, 20, 12);
        int height = switch (shape) {
            case 4 -> 4 + random.nextInt(3);
            case 3 -> (inland ? 8 : 6) + random.nextInt(4);
            default -> inland ? 8 + random.nextInt(8) : 5 + random.nextInt(6);
        };
        if (big) height += height / 2;
        if (groundY + height + 3 >= level.getMaxBuildHeight()) return false;
        int[] lean = FROND_DIRECTIONS[random.nextInt(4) * 2];   // cardinal only, so logs stay face-connected
        java.util.List<BlockPos> trunk = new java.util.ArrayList<>();
        java.util.List<BlockPos> tops = new java.util.ArrayList<>();
        if (shape == 3) {
            int fork = 2 + random.nextInt(2);
            BlockPos split = trunkColumn(trunk, origin.getX(), groundY + 1, origin.getZ(), fork, null, 0, 0);
            int[] other = {-lean[0], -lean[1]};
            tops.add(trunkColumn(trunk, split.getX(), split.getY() + 1, split.getZ(), height - fork, lean, 1, 3));
            tops.add(trunkColumn(trunk, split.getX(), split.getY() + 1, split.getZ(), height - fork - 1 - random.nextInt(2), other, 1, 3));
        } else {
            int start = shape == 1 ? 1 : shape == 2 ? height / 2 : height;
            int every = shape == 1 ? 3 + random.nextInt(2) : 2;
            tops.add(trunkColumn(trunk, origin.getX(), groundY + 1, origin.getZ(), height, lean, start, every));
        }
        for (BlockPos trunkPos : trunk) {
            if (!level.isEmptyBlock(trunkPos) || !level.getFluidState(trunkPos).isEmpty()) {
                return reject("trunk/"+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(trunkPos).getBlock()));
            }
        }

        // Natural palms keep walkable gaps: no other trunk within 5 blocks at mid-height.
        if (!cultivated) {
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                if ((dx == 0 && dz == 0) || dx * dx + dz * dz > 25) continue;
                BlockPos probe = new BlockPos(origin.getX() + dx, groundY + 3, origin.getZ() + dz);
                if (level.getBlockState(probe).is(BlockTags.LOGS)) return reject("spacing");
            }
        }
        String family = cultivated ? saplingFamily : leyline ? lacedFamily(random) : naturalFamily(random, LeylineGrowth.lacedChance(level, origin));
        // Crown: 0 classic arch, 1 long drooping fronds, 2 short upright fan with a tuft.
        int style = shape == 4 ? 2 : random.nextInt(3);
        Set<BlockPos> crown = new LinkedHashSet<>();
        for (BlockPos top : tops) crown(crown, top, style, inland && shape != 4, shape == 3, random);
        // Check the whole selected crown before writing anything. Failed growth
        // leaves TreeGrower free to restore the sapling without a partial tree.
        for (BlockPos pos : crown) {
            if (trunk.contains(pos)) continue;
            BlockState existing = level.getBlockState(pos);
            // replaceable_by_trees includes leaves; crowns must not interlock into a continuous grove.
            if (!level.getFluidState(pos).isEmpty() || existing.is(BlockTags.LEAVES)
                    || !(existing.isAir() || existing.is(BlockTags.REPLACEABLE_BY_TREES))) return reject("crown/"+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(existing.getBlock()));
        }
        for (BlockPos pos : trunk) level.setBlock(pos, palmState(context,family,"log"), 2);
        for (BlockPos pos : crown) {
            if (!trunk.contains(pos)) level.setBlock(pos,palmState(context,family,"leaves").setValue(LeavesBlock.PERSISTENT,true),2);
        }
        // Fruit varies per tree: bare, a few, or a heavy cluster ring.
        int fruitChance = shape == 4 ? 0 : new int[]{0, 5, 3, 2}[random.nextInt(4)];
        BlockState cluster = dev.agartha.registry.AgarthaFlora.block("coconut_cluster").defaultBlockState();
        for (BlockPos top : tops) for (int[] direction : FROND_DIRECTIONS) {
            if (fruitChance == 0 || random.nextInt(fruitChance) != 0) continue;
            BlockPos fruit = top.offset(direction[0], -1, direction[1]);
            if (level.isEmptyBlock(fruit) && cluster.canSurvive(level,fruit)) level.setBlock(fruit,cluster,2);
        }
        return true;
    }

    private static int pick(int roll, int... weights) {
        for (int i = 0; i < weights.length; i++) { if (roll < weights[i]) return i; roll -= weights[i]; }
        return weights.length;
    }

    /** Adds a trunk of {@code length} logs from (x,y,z) upwards; from the {@code start}th log on,
     *  every {@code every}th log first steps one block towards {@code lean} (the step log sits
     *  beside the previous one, keeping the trunk connected). Returns the top log. */
    private static BlockPos trunkColumn(java.util.List<BlockPos> out, int x, int y, int z, int length, int[] lean, int start, int every) {
        BlockPos pos = new BlockPos(x, y, z);
        for (int i = 0; i < length; i++) {
            if (lean != null && i >= start && i > 0 && (i - start) % every == 0) {
                pos = pos.offset(lean[0], 0, lean[1]);
                out.add(pos);
                pos = pos.above();
            }
            out.add(pos);
            if (i < length - 1) pos = pos.above();
        }
        return pos;
    }

    private static void crown(Set<BlockPos> crown, BlockPos top, int style, boolean large, boolean twin,
                              net.minecraft.util.RandomSource random) {
        crown.add(top.above());
        if (style == 2) crown.add(top.above(2));
        int base = (style == 1 ? 4 : style == 2 ? 2 : 3) + (large ? 1 : 0) - (twin ? 1 : 0);
        for (int[] direction : FROND_DIRECTIONS) {
            int length = Math.max(2, base + random.nextInt(style == 2 ? 2 : 3) - (direction[0] != 0 && direction[1] != 0 && style == 2 ? 1 : 0));
            for (int step = 1; step <= length; step++) {
                // Arch: rise one at the stem, then fall; long fronds droop faster; fans stay level.
                int drop = switch (style) {
                    case 1 -> step <= 1 ? 0 : (step * 2) / 3;
                    case 2 -> step == 1 ? -1 : step / 3;
                    default -> step / 2;
                };
                crown.add(top.offset(direction[0] * step, -drop, direction[1] * step));
            }
            int tipDrop = style == 2 ? 0 : 1;
            int lastDrop = style == 1 ? (length * 2) / 3 : style == 2 ? length / 3 : length / 2;
            crown.add(top.offset(direction[0] * length, -lastDrop - tipDrop, direction[1] * length));
        }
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
