package dev.agartha.world.feature;

import dev.agartha.Agartha;
import dev.agartha.entity.CrystalColossus;
import dev.agartha.registry.AgarthaWilds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A chamber walled in crystal and ore, with great spikes growing in from its sides. One in four is
 * a larger one, where a {@link CrystalColossus} sleeps. Everything stays within 14 blocks of the
 * middle of its chunk, inside what a feature may write.
 */
public final class CrystalCavernFeature extends Feature<NoneFeatureConfiguration> {
    /** Rock left between the chamber and the ground above. */
    private static final int COVER = 12;
    private static final int COLOSSUS_ONE_IN = 4;

    public CrystalCavernFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        boolean heart = random.nextInt(COLOSSUS_ONE_IN) == 0;
        double rx = (heart ? 10 : 6.5) + random.nextDouble() * 2.5, rz = (heart ? 10 : 6.5) + random.nextDouble() * 2.5,
                ry = (heart ? 7 : 5) + random.nextDouble() * 1.5;
        BlockPos centre = Caves.middle(context.origin());
        if (centre.getY() - ry - 4 < level.getMinY() || centre.getY() + ry + COVER
                > level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, centre.getX(), centre.getZ())) return false;

        List<BlockState> ores = List.of(block("agartha_stone_grey_diamond_ore"), block("agartha_stone_grey_vael_ore"),
                block("agartha_stone_grey_emerald_ore"), block("vril_crystal"));
        int reach = (int) Math.ceil(Math.max(rx, rz)) + 2, up = (int) Math.ceil(ry) + 2;
        if (Caves.overlapsWarren(level, centre, reach)) return false;
        double phase = random.nextDouble() * 6.3;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) for (int y = -up; y <= up; y++) {
            double bumps = 0.09 * Math.sin(x * 0.9 + phase) + 0.09 * Math.sin(z * 0.8 - phase) + 0.05 * Math.sin(y * 1.1);
            double d = Math.sqrt(x * x / (rx * rx) + y * y / (ry * ry) + z * z / (rz * rz)) + bumps;
            if (d > 1.26) continue;
            pos.setWithOffset(centre, x, y, z);
            BlockState there = level.getBlockState(pos);
            if (there.is(Blocks.BEDROCK) || there.hasBlockEntity()) continue;
            if (d < 1) level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), 2);
            // Open caves stay open, so that some caverns can be walked into; water is walled out.
            else if (!there.isAir()) level.setBlock(pos, wall(random, d, ores), 2);
        }
        for (int i = heart ? 9 : 5; i > 0; i--) spike(level, random, centre, rx, ry, rz);
        buds(level, random, centre, reach, up);
        if (heart) wake(level, random, centre, (int) Math.ceil(ry) + 1);
        return true;
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name)).defaultBlockState();
    }

    private static BlockState wall(RandomSource random, double depth, List<BlockState> ores) {
        if (depth > 1.14) return (random.nextInt(3) == 0 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT).defaultBlockState();
        int roll = random.nextInt(100);
        if (roll < 3) return ores.get(random.nextInt(ores.size()));
        if (roll < 6) return Blocks.BUDDING_AMETHYST.defaultBlockState();
        return (roll < 62 ? Blocks.AMETHYST_BLOCK : roll < 90 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT).defaultBlockState();
    }

    /** A tapering crystal from somewhere on the wall toward the middle of the chamber. */
    private static void spike(WorldGenLevel level, RandomSource random, BlockPos centre, double rx, double ry, double rz) {
        double yaw = random.nextDouble() * Math.PI * 2, pitch = (random.nextDouble() - 0.5) * 2.6;
        double dx = Math.cos(yaw) * Math.cos(pitch), dy = Math.sin(pitch), dz = Math.sin(yaw) * Math.cos(pitch);
        double length = 0.3 + 0.35 * random.nextDouble(), thick = 1.1 + random.nextDouble() * 0.7;
        Block crystal = random.nextInt(4) == 0 ? Blocks.CALCITE : Blocks.AMETHYST_BLOCK;
        for (double t = 0; t <= 1; t += 0.05) {
            double at = 1.05 - length * t, wide = thick * (1 - t) + 0.35;
            double x = centre.getX() + 0.5 + dx * rx * at, y = centre.getY() + 0.5 + dy * ry * at, z = centre.getZ() + 0.5 + dz * rz * at;
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(x - wide, y - wide, z - wide), BlockPos.containing(x + wide, y + wide, z + wide))) {
                if (p.distToCenterSqr(x, y, z) <= wide * wide && level.getBlockState(p).isAir()) level.setBlock(p, crystal.defaultBlockState(), 2);
            }
        }
    }

    private static void buds(WorldGenLevel level, RandomSource random, BlockPos centre, int reach, int up) {
        for (int i = 0; i < 160; i++) {
            BlockPos p = centre.offset(random.nextInt(2 * reach + 1) - reach, random.nextInt(2 * up + 1) - up, random.nextInt(2 * reach + 1) - reach);
            if (!level.getBlockState(p).isAir()) continue;
            Direction out = Direction.getRandom(random);
            BlockState host = level.getBlockState(p.relative(out.getOpposite()));
            if (!host.is(Blocks.AMETHYST_BLOCK) && !host.is(Blocks.BUDDING_AMETHYST)) continue;
            Block bud = switch (random.nextInt(4)) {
                case 0 -> Blocks.MEDIUM_AMETHYST_BUD;
                case 1 -> Blocks.LARGE_AMETHYST_BUD;
                default -> Blocks.AMETHYST_CLUSTER;
            };
            level.setBlock(p, bud.defaultBlockState().setValue(AmethystClusterBlock.FACING, out), 2);
        }
    }

    /** Clears a floor for the Colossus and sets it there. */
    private static void wake(WorldGenLevel level, RandomSource random, BlockPos centre, int down) {
        BlockPos floor = centre;
        while (floor.getY() > centre.getY() - down && level.getBlockState(floor.below()).isAir()) floor = floor.below();
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-2, 0, -2), floor.offset(2, 4, 2))) {
            level.setBlock(p, Blocks.CAVE_AIR.defaultBlockState(), 2);
        }
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-2, -1, -2), floor.offset(2, -1, 2))) {
            level.setBlock(p, Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
        }
        CrystalColossus colossus = AgarthaWilds.CRYSTAL_COLOSSUS.get().create(level.getLevel(), EntitySpawnReason.CHUNK_GENERATION);
        if (colossus == null) return;
        colossus.snapTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5, random.nextFloat() * 360, 0);
        level.addFreshEntity(colossus);
    }
}
