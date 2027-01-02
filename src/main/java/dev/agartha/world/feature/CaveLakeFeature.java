package dev.agartha.world.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A still lake under a wide, low vault. Its basin is sealed, so it never drains into the caves
 * beside it; the vault above the water breaks into whatever cave it meets.
 */
public final class CaveLakeFeature extends Feature<NoneFeatureConfiguration> {
    private static final int COVER = 12;

    public CaveLakeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        double rx = 8 + random.nextDouble() * 4.5, rz = 8 + random.nextDouble() * 4.5, vault = 4.5 + random.nextDouble() * 3,
                depth = 4 + random.nextDouble() * 4;
        BlockPos centre = Caves.middle(context.origin());
        if (centre.getY() - depth - 4 < level.getMinBuildHeight() || centre.getY() + vault + COVER
                > level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, centre.getX(), centre.getZ())) return false;

        int reach = (int) Math.ceil(Math.max(rx, rz)) + 2;
        if (Caves.overlapsWarren(level, centre, reach)) return false;
        double phase = random.nextDouble() * 6.3;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            double shore = Math.sqrt(x * x / (rx * rx) + z * z / (rz * rz)) + 0.07 * Math.sin(x * 0.7 + phase) + 0.07 * Math.sin(z * 0.8 - phase);
            for (int y = -(int) depth - 2; y <= (int) vault + 1; y++) {
                double tall = y > 0 ? vault : depth, d = Math.sqrt(shore * shore + y * y / (tall * tall));
                if (d > 1.32) continue;
                pos.setWithOffset(centre, x, y, z);
                BlockState there = level.getBlockState(pos);
                if (there.is(Blocks.BEDROCK) || there.hasBlockEntity()) continue;
                if (d < 1) {
                    level.setBlock(pos, (y > 0 ? Blocks.CAVE_AIR : Blocks.WATER).defaultBlockState(), 2);
                } else if (y <= 0) {
                    // The basin: whole all round, with a soft bed.
                    if (d < 1.15 && y < 0) level.setBlock(pos, (random.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.CLAY).defaultBlockState(), 2);
                    else if (!there.isSolidRender(level, pos)) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
                } else if (!there.getFluidState().isEmpty()) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
        dress(level, random, centre, reach, (int) depth, (int) vault);
        return true;
    }

    /** Light and life: glow lichen on the vault, weed on the bed. */
    private static void dress(WorldGenLevel level, RandomSource random, BlockPos centre, int reach, int depth, int vault) {
        for (int i = 0; i < 70; i++) {
            BlockPos p = centre.offset(random.nextInt(2 * reach + 1) - reach, 0, random.nextInt(2 * reach + 1) - reach);
            if (level.getBlockState(p).is(Blocks.WATER)) {
                BlockPos bed = p;
                while (bed.getY() > centre.getY() - depth - 1 && level.getBlockState(bed.below()).is(Blocks.WATER)) bed = bed.below();
                if (bed.getY() < centre.getY() && level.getBlockState(bed.below()).isFaceSturdy(level, bed.below(), Direction.UP)) {
                    level.setBlock(bed, (random.nextInt(4) == 0 ? Blocks.SEA_PICKLE : Blocks.SEAGRASS).defaultBlockState(), 2);
                }
            }
            BlockPos roof = p.above();
            while (roof.getY() < centre.getY() + vault + 1 && level.getBlockState(roof).isAir()) roof = roof.above();
            if (i % 2 == 0 && level.getBlockState(roof.below()).isAir() && level.getBlockState(roof).isFaceSturdy(level, roof, Direction.DOWN)) {
                level.setBlock(roof.below(), Blocks.GLOW_LICHEN.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(Direction.UP), true), 2);
            }
        }
    }
}
