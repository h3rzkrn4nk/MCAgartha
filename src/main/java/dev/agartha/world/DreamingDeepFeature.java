package dev.agartha.world;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.world.structure.HollowedWarrenStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class DreamingDeepFeature extends Feature<NoneFeatureConfiguration> {
    private static final int DREAMING_DEEP_MIN_Y = 5;
    private static final int DREAMING_DEEP_MAX_Y = 92;
    private static final int MAX_DECORATION_RADIUS = 4;
    private static final ResourceKey<Biome> DREAMING_DEEP = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "dreaming_deep")
    );

    public DreamingDeepFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        if (!level.getBiome(context.origin()).is(DREAMING_DEEP)) {
            return false;
        }

        CaveSpace cave = findCaveSpace(level, context.origin(), context.random());
        if (cave == null || level instanceof WorldGenRegion region && intersectsWarren(region, cave)) {
            return false;
        }

        return switch (context.random().nextInt(4)) {
            case 0, 1 -> placePearlcap(level, cave, context.random());
            case 2 -> placeFloatingIsland(level, cave, context.random())
                || placeInvertedWaterfall(level, cave, context.random());
            default -> placeInvertedWaterfall(level, cave, context.random())
                || placeFloatingIsland(level, cave, context.random());
        };
    }

    /** Cave decorations are placed after the Warren and can fill its open doorways. */
    private static boolean intersectsWarren(WorldGenRegion region, CaveSpace cave) {
        BoundingBox area = new BoundingBox(cave.x() - MAX_DECORATION_RADIUS, cave.floorY(), cave.z() - MAX_DECORATION_RADIUS,
                cave.x() + MAX_DECORATION_RADIUS, cave.ceilingY() - 1, cave.z() + MAX_DECORATION_RADIUS);
        var structures = region.getLevel().structureManager().forWorldGenRegion(region);
        for (int x = area.minX() >> 4; x <= area.maxX() >> 4; x++) {
            for (int z = area.minZ() >> 4; z <= area.maxZ() >> 4; z++) {
                for (var start : structures.startsForStructure(new ChunkPos(x, z), HollowedWarrenStructure.class::isInstance)) {
                    if (start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().intersects(area))) return true;
                }
            }
        }
        return false;
    }

    private static CaveSpace findCaveSpace(
            WorldGenLevel level,
            BlockPos origin,
            net.minecraft.util.RandomSource random
    ) {
        int lowerBound = Math.max(level.getMinBuildHeight() + 1, DREAMING_DEEP_MIN_Y);
        int upperBound = Math.min(level.getMaxBuildHeight() - 2, DREAMING_DEEP_MAX_Y + 1);
        for (int attempt = 0; attempt < 20; attempt++) {
            int x = origin.getX() + random.nextInt(11) - 5;
            int z = origin.getZ() + random.nextInt(11) - 5;
            int y = Math.clamp(origin.getY() + random.nextInt(25) - 12, lowerBound, upperBound - 1);
            BlockPos start = new BlockPos(x, y, z);
            if (!isOpenAir(level, start)) {
                continue;
            }

            int floorY = y;
            BlockPos.MutableBlockPos scanPos = new BlockPos.MutableBlockPos(x, y, z);
            while (floorY > lowerBound
                    && isOpenAir(level, scanPos.setY(floorY - 1))) {
                floorY--;
            }
            int ceilingY = floorY;
            while (ceilingY < upperBound
                    && isOpenAir(level, scanPos.setY(ceilingY))) {
                ceilingY++;
            }

            BlockPos floor = new BlockPos(x, floorY - 1, z);
            // The origin column is already validated as dreaming_deep in the same chunk; the
            // +-5 block cave search stays within that contiguous biome, so the cross-column
            // getBiome is dropped (it is unsafe for adjacent chunks during the FEATURES step).
            if (ceilingY - floorY < 8
                    || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                continue;
            }
            return new CaveSpace(x, z, floorY, ceilingY);
        }
        return null;
    }

    private static boolean placePearlcap(
            WorldGenLevel level,
            CaveSpace cave,
            net.minecraft.util.RandomSource random
    ) {
        int stemHeight = Math.min(4 + random.nextInt(4), cave.height() - 4);
        int capY = cave.floorY() + stemHeight + 1;
        if (capY + 1 >= cave.ceilingY()) {
            return false;
        }

        for (int y = cave.floorY(); y <= capY + 1; y++) {
            int radius = y == capY ? 2 : y == capY + 1 ? 1 : 0;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius == 2 && dx * dx + dz * dz > 5) {
                        continue;
                    }
                    if (!isOpenAir(level, new BlockPos(cave.x() + dx, y, cave.z() + dz))) {
                        return false;
                    }
                }
            }
        }

        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        for (int y = cave.floorY(); y < capY; y++) {
            level.setBlock(new BlockPos(cave.x(), y, cave.z()), bone, 2);
        }
        BlockState cap = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz <= 5) {
                    level.setBlock(new BlockPos(cave.x() + dx, capY, cave.z() + dz), cap, 2);
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(
                        new BlockPos(cave.x() + dx, capY + 1, cave.z() + dz),
                        cap,
                        2
                );
            }
        }

        BlockPos dreamroot = new BlockPos(cave.x() + 1, cave.floorY(), cave.z());
        BlockState root = AgarthaBlocks.DREAMROOT.get().defaultBlockState();
        if (level.isEmptyBlock(dreamroot) && root.canSurvive(level, dreamroot)) {
            level.setBlock(dreamroot, root, 2);
        }
        return true;
    }

    private static boolean placeFloatingIsland(
            WorldGenLevel level,
            CaveSpace cave,
            net.minecraft.util.RandomSource random
    ) {
        int radius = 2 + random.nextInt(3);
        int centerY = cave.floorY() + Math.max(4, cave.height() / 2);
        if (centerY + 2 >= cave.ceilingY()) {
            return false;
        }

        BlockState floatingStone = AgarthaBlocks.FLOATING_STONE.get().defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState purpur = Blocks.PURPUR_BLOCK.defaultBlockState();
        boolean placed = false;
        for (int layer = -2; layer <= 2; layer++) {
            int layerRadius = switch (layer) {
                case -2 -> 0;
                case -1, 2 -> Math.max(1, radius - 2);
                default -> radius;
            };
            for (int dx = -layerRadius; dx <= layerRadius; dx++) {
                for (int dz = -layerRadius; dz <= layerRadius; dz++) {
                    if (dx * dx + dz * dz > layerRadius * layerRadius + 1) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(cave.x() + dx, centerY + layer, cave.z() + dz);
                    if (!isOpenAir(level, pos)) {
                        continue;
                    }
                    BlockState state = layer == 2
                            ? (random.nextBoolean() ? amethyst : purpur)
                            : random.nextInt(5) == 0 ? amethyst : floatingStone;
                    level.setBlock(pos, state, 2);
                    placed = true;
                }
            }
        }
        return placed;
    }

    private static boolean placeInvertedWaterfall(
            WorldGenLevel level,
            CaveSpace cave,
            net.minecraft.util.RandomSource random
    ) {
        int height = Math.min(8 + random.nextInt(7), cave.height() - 3);
        if (height < 6) {
            return false;
        }

        BlockPos source = new BlockPos(cave.x(), cave.floorY() + height, cave.z());
        for (int y = cave.floorY(); y <= source.getY(); y++) {
            if (!isOpenAir(level, new BlockPos(cave.x(), y, cave.z()))) {
                return false;
            }
        }

        for (int y = cave.floorY(); y <= source.getY(); y++) {
            level.setBlock(
                    new BlockPos(cave.x(), y, cave.z()),
                    AgarthaBlocks.INVERTED_WATERFALL.get().defaultBlockState(),
                    3
            );
        }

        BlockState basin = AgarthaBlocks.FLOATING_STONE.get().defaultBlockState();
        int basinY = source.getY();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) {
                    BlockPos basinPos = new BlockPos(cave.x() + dx, basinY, cave.z() + dz);
                    if (isOpenAir(level, basinPos)) {
                        level.setBlock(basinPos, basin, 2);
                    }
                }
            }
        }
        return true;
    }

    private static boolean isOpenAir(WorldGenLevel level, BlockPos pos) {
        return level.isEmptyBlock(pos) && level.getFluidState(pos).isEmpty();
    }

    private record CaveSpace(int x, int z, int floorY, int ceilingY) {
        private int height() {
            return ceilingY - floorY;
        }
    }
}
