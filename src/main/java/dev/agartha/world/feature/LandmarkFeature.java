package dev.agartha.world.feature;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Small things worth walking over to: stone arches, the bones of giants, fallen great trees, broken
 * geodes and hermits' huts. Each stands round the middle of its chunk, on ground level enough for
 * it, and never where a structure is.
 */
public final class LandmarkFeature extends Feature<NoneFeatureConfiguration> {
    public enum Kind {
        ARCH, SKELETON, FALLEN_TREE, GEODE, HUT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final ResourceKey<LootTable> HUT_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "chests/hermit_hut"));

    private final Kind kind;

    public LandmarkFeature(Kind kind) {
        super(NoneFeatureConfiguration.CODEC);
        this.kind = kind;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        if (!level.getChunk(context.origin()).getAllReferences().isEmpty()) return false;
        BlockPos middle = Caves.middle(context.origin());
        BlockPos ground = top(level, middle.getX(), middle.getZ());
        if (!natural(level, ground)) return false;
        RandomSource random = context.random();
        Direction along = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        return switch (kind) {
            case ARCH -> arch(level, random, ground, along);
            case SKELETON -> skeleton(level, random, ground, along);
            case FALLEN_TREE -> fallenTree(level, random, ground, along);
            case GEODE -> geode(level, random, ground);
            case HUT -> hut(level, random, ground, along);
        };
    }

    /** The highest solid block of a column. */
    private static BlockPos top(WorldGenLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1, z);
    }

    private static boolean natural(WorldGenLevel level, BlockPos ground) {
        BlockState state = level.getBlockState(ground);
        return level.getFluidState(ground.above()).isEmpty() && state.isSolidRender(level, ground) && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES);
    }

    /** Whether the ground at both ends lies within {@code slope} of the middle, and is dry. */
    private static boolean level(WorldGenLevel level, BlockPos ground, Direction along, int half, int slope) {
        for (int end : new int[] {-half, half}) {
            BlockPos p = ground.relative(along, end), there = top(level, p.getX(), p.getZ());
            if (Math.abs(there.getY() - ground.getY()) > slope || !natural(level, there)) return false;
        }
        return true;
    }

    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        BlockState there = level.getBlockState(pos);
        if (!there.hasBlockEntity() && !there.is(Blocks.BEDROCK)) level.setBlock(pos, state, 2);
    }

    /** The rock beneath the soil here. */
    private static BlockState rock(WorldGenLevel level, BlockPos ground) {
        for (int down = 0; down < 12; down++) {
            BlockState state = level.getBlockState(ground.below(down));
            if (state.isSolidRender(level, ground.below(down)) && !state.is(BlockTags.DIRT) && !state.is(BlockTags.SAND) && !state.is(Blocks.GRAVEL) && !state.is(Blocks.SNOW_BLOCK)
                    && !state.is(BlockTags.ICE) && !state.is(Blocks.CLAY)) return state;
        }
        return Blocks.STONE.defaultBlockState();
    }

    private static boolean arch(WorldGenLevel level, RandomSource random, BlockPos ground, Direction along) {
        int half = 7 + random.nextInt(5), rise = 8 + random.nextInt(8);
        if (!level(level, ground, along, half, 7)) return false;
        BlockState rock = rock(level, ground);
        double lean = (random.nextDouble() - 0.5) * 5;
        Direction across = along.getClockWise();
        for (double t = -1; t <= 1; t += 0.02) {
            // Thick at the feet, thin at the crown.
            double thick = 1.3 + 1.9 * t * t, y = ground.getY() - 2 + (rise + 2) * (1 - Math.pow(Math.abs(t), 2.6)), side = lean * (1 - t * t);
            double x = ground.getX() + 0.5 + along.getStepX() * half * t + across.getStepX() * side;
            double z = ground.getZ() + 0.5 + along.getStepZ() * half * t + across.getStepZ() * side;
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(x - thick, y - thick, z - thick), BlockPos.containing(x + thick, y + thick, z + thick))) {
                if (p.distToCenterSqr(x, y, z) < thick * thick && !level.getBlockState(p).isSolidRender(level, p)) set(level, p, rock);
            }
        }
        return true;
    }

    private static boolean skeleton(WorldGenLevel level, RandomSource random, BlockPos ground, Direction along) {
        int half = 10 + random.nextInt(3);
        if (!level(level, ground, along, half, 5)) return false;
        Direction across = along.getClockWise();
        BlockState spine = bone(along.getAxis()), rib = bone(Direction.Axis.Y), arm = bone(across.getAxis());
        int back = ground.getY() + 5;
        for (int i = -half; i <= half; i++) {
            // The tail sinks into the ground; the neck bows to it.
            int drop = i < -2 ? (int) (Math.pow((-2 - i) / (double) (half - 2), 1.4) * 6) : i > half - 4 ? i - half + 4 : 0;
            BlockPos at = new BlockPos(ground.getX(), back - drop, ground.getZ()).relative(along, i);
            set(level, at, spine);
            if (i % 2 != 0 || i < -4 || i > half - 5) continue;
            int wide = i < 0 ? 3 : 4;
            for (int side : new int[] {-1, 1}) {
                if (random.nextInt(7) == 0) continue;  // Some are gone.
                for (int out = 1; out < wide; out++) set(level, at.relative(across, side * out), arm);
                BlockPos foot = at.relative(across, side * wide);
                int low = random.nextInt(4) == 0 ? 2 : 6;
                for (int down = 0; down < low; down++) set(level, foot.below(down), rib);
            }
        }
        BlockPos skull = new BlockPos(ground.getX(), back - 4, ground.getZ()).relative(along, half + 1);
        for (int f = 0; f < 5; f++) for (int s = -2; s <= 2; s++) for (int y = 0; y < 4; y++) {
            if (Math.abs(s) == 2 && (f > 2 || y == 3) || f > 2 && y > 1) continue;
            BlockPos p = skull.relative(along, f).relative(across, s).above(y);
            boolean socket = f == 1 && y == 2 && Math.abs(s) == 2 || f == 2 && y == 2 && Math.abs(s) == 1;
            set(level, p, socket ? Blocks.AIR.defaultBlockState() : rib);
        }
        return true;
    }

    private static BlockState bone(Direction.Axis axis) {
        return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static boolean fallenTree(WorldGenLevel level, RandomSource random, BlockPos ground, Direction along) {
        int half = 10 + random.nextInt(3);
        if (!level(level, ground, along, half, 3)) return false;
        Direction across = along.getClockWise();
        BlockState upright = AgarthaBlocks.GREAT_TREE_BARK.get().defaultBlockState();
        BlockState log = upright.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, along.getAxis());
        for (int i = -half; i <= half; i++) {
            double radius = 2.9 - 0.9 * (i + half) / (2.0 * half);
            BlockPos here = ground.relative(along, i);
            int base = Math.min(top(level, here.getX(), here.getZ()).getY(), ground.getY() + 1);
            for (int s = -3; s <= 3; s++) for (int y = -3; y <= 3; y++) {
                double d = Math.hypot(s, y);
                if (d > radius) continue;
                BlockPos p = new BlockPos(here.getX(), base + 2 + y, here.getZ()).relative(across, s);
                boolean hollow = d <= radius - 1.3;
                if (hollow) set(level, p, Blocks.CAVE_AIR.defaultBlockState());
                else if (random.nextInt(24) != 0) set(level, p, log);
            }
            // Moss along the top, mushrooms and the odd fern where it lies.
            BlockPos crown = new BlockPos(here.getX(), base + 3 + (int) radius, here.getZ()).relative(across, random.nextInt(3) - 1);
            if (random.nextInt(3) != 0 && level.getBlockState(crown).isAir() && level.getBlockState(crown.below()).isSolidRender(level, crown.below())) {
                set(level, crown, (random.nextInt(5) == 0 ? AgarthaBlocks.GLOW_FUNGI.get() : Blocks.MOSS_CARPET).defaultBlockState());
            }
        }
        // The torn roots stand up at the foot.
        BlockPos foot = ground.relative(along, -half - 1).above(2);
        for (int i = 0; i < 11; i++) {
            double angle = i * Math.PI * 2 / 11, reach = 3 + random.nextInt(3);
            for (double r = 0; r <= reach; r += 0.5) {
                BlockPos p = foot.relative(across, (int) Math.round(Math.cos(angle) * r)).above((int) Math.round(Math.sin(angle) * r));
                if (!level.getBlockState(p).isSolidRender(level, p)) set(level, p, upright);
            }
        }
        return true;
    }

    private static boolean geode(WorldGenLevel level, RandomSource random, BlockPos ground) {
        double radius = 4.5 + random.nextDouble() * 2;
        int reach = (int) Math.ceil(radius) + 1;
        // Its broken side opens upward and out.
        double yaw = random.nextDouble() * Math.PI * 2, ox = Math.cos(yaw) * 0.75, oz = Math.sin(yaw) * 0.75;
        BlockPos centre = ground.above();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-reach, -reach, -reach), centre.offset(reach, reach, reach))) {
            double x = p.getX() - centre.getX(), y = p.getY() - centre.getY(), z = p.getZ() - centre.getZ(), d = Math.sqrt(x * x + y * y + z * z);
            if (d > radius) continue;
            boolean open = x * ox + y * 0.65 + z * oz > radius * 0.38;
            if (d <= radius - 2.4 || open) {
                if (y >= 0 || d <= radius - 2.4) set(level, p, Blocks.AIR.defaultBlockState());
                continue;
            }
            Block shell = d > radius - 0.9 ? Blocks.SMOOTH_BASALT : d > radius - 1.6 ? Blocks.CALCITE
                    : random.nextInt(9) == 0 ? Blocks.BUDDING_AMETHYST : Blocks.AMETHYST_BLOCK;
            set(level, p, shell.defaultBlockState());
        }
        for (int i = 0; i < 60; i++) {
            BlockPos p = centre.offset(random.nextInt(2 * reach + 1) - reach, random.nextInt(2 * reach + 1) - reach, random.nextInt(2 * reach + 1) - reach);
            Direction out = Direction.getRandom(random);
            BlockState host = level.getBlockState(p.relative(out.getOpposite()));
            if (level.getBlockState(p).isAir() && (host.is(Blocks.AMETHYST_BLOCK) || host.is(Blocks.BUDDING_AMETHYST))) {
                set(level, p, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, out));
            }
        }
        return true;
    }

    private static boolean hut(WorldGenLevel level, RandomSource random, BlockPos ground, Direction front) {
        Direction side = front.getClockWise();
        if (!level(level, ground, front, 4, 2) || !level(level, ground, side, 4, 2)) return false;
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState(), planks = Blocks.SPRUCE_PLANKS.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int f = -3; f <= 3; f++) for (int s = -3; s <= 3; s++) {
            BlockPos column = ground.relative(front, f).relative(side, s);
            boolean corner = Math.abs(f) == 3 && Math.abs(s) == 3, wall = Math.abs(f) == 3 || Math.abs(s) == 3;
            for (int down = 1; down < 6 && !level.getBlockState(column.below(down)).isSolidRender(level, column.below(down)); down++) {
                set(level, column.below(down), Blocks.COBBLESTONE.defaultBlockState());
            }
            set(level, column, wall ? Blocks.COBBLESTONE.defaultBlockState() : planks);
            for (int y = 1; y <= 3; y++) set(level, column.above(y), corner ? log : wall ? planks : air);
            for (int y = 4; y <= 8; y++) set(level, column.above(y), air);
        }
        // A gabled roof whose ridge runs front to back, with eaves.
        for (int s = -4; s <= 4; s++) for (int f = -4; f <= 4; f++) {
            BlockPos eave = ground.relative(front, f).relative(side, s).above(8 - Math.abs(s));
            set(level, eave, s == 0 ? Blocks.SPRUCE_SLAB.defaultBlockState()
                    : Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, s > 0 ? side.getOpposite() : side));
            if (Math.abs(f) == 3) for (int y = 4; y < 8 - Math.abs(s); y++) set(level, ground.relative(front, f).relative(side, s).above(y), planks);
        }
        for (int s : new int[] {-3, 3}) set(level, ground.relative(side, s).above(2), Blocks.GLASS_PANE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH, side.getAxis() == Direction.Axis.X)
                .setValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH, side.getAxis() == Direction.Axis.X)
                .setValue(net.minecraft.world.level.block.CrossCollisionBlock.EAST, side.getAxis() == Direction.Axis.Z)
                .setValue(net.minecraft.world.level.block.CrossCollisionBlock.WEST, side.getAxis() == Direction.Axis.Z));
        BlockPos door = ground.relative(front, 3).above();
        BlockState leaf = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, front.getOpposite());
        set(level, door, leaf);
        set(level, door.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos step = door.relative(front);
        for (int y = 0; y < 3; y++) if (level.getBlockState(step.above(y)).isSolidRender(level, step.above(y))) set(level, step.above(y), air);
        // Inside: a bed, a chest, a bench and a light.
        BlockPos in = ground.above();
        BlockState bed = Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, front.getOpposite());
        set(level, in.relative(side, 2).relative(front, -1), bed);
        set(level, in.relative(side, 2).relative(front, -2), bed.setValue(BedBlock.PART, BedPart.HEAD));
        BlockPos chest = in.relative(side, -2).relative(front, -2);
        set(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, front));
        RandomizableContainer.setBlockEntityLootTable(level, random, chest, HUT_LOOT);
        set(level, in.relative(side, -2), Blocks.CRAFTING_TABLE.defaultBlockState());
        set(level, in.relative(side, -2).relative(front, 1), Blocks.FURNACE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, side));
        set(level, in.relative(front, -2), Blocks.BOOKSHELF.defaultBlockState());
        set(level, ground.above(7), planks);
        set(level, ground.above(6), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        return true;
    }
}
