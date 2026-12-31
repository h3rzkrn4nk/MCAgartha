package dev.agartha.entity.dinosaur;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Where dinosaurs may appear by themselves. The biome modifiers named {@code dinosaur_spawns_*} say which biomes;
 * here each kind is further kept to regions of its own, so a hunter is met in some valleys and not in
 * others and herds arrive whole (a chance per animal would thin them out).
 */
public final class DinosaurSpawning {
    /** Side of a region, in blocks. */
    private static final int REGION = 160;
    /** No more of a kind than one herd within this many blocks. */
    private static final double SPACING = 56.0;
    /** How far (blocks) from the water a shore kind may appear. */
    private static final int SHORE = 8;
    /** How far (blocks) above the land itself a dinosaur may still appear. What floats does so much higher: the Seeker Observatory, the lowest, at 64. */
    static final int ABOVE_LAND = 32;

    private DinosaurSpawning() {
    }

    public static boolean check(EntityType<? extends Mob> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) return true;
        DinosaurKind kind = DinosaurKind.of(type);
        // While a chunk generates, its neighbours' animals can't be asked for.
        return isHome(kind, level.getLevel().getSeed(), pos) && fits(kind, level, pos) && (reason == EntitySpawnReason.CHUNK_GENERATION || level.getEntitiesOfClass(Dinosaur.class,
                new AABB(pos).inflate(SPACING), other -> other.getType() == type).size() < kind.range.herd())
                // Last, because it works out the shape of the land.
                && (kind.realm == DinosaurKind.Realm.WATER || onLand(level, pos));
    }

    /** Whether the spot belongs to the land, rather than to the Castle in the Sky or anything else that floats over it. */
    public static boolean onLand(ServerLevelAccessor level, BlockPos pos) {
        var chunks = level.getLevel().getChunkSource();
        return pos.getY() <= ABOVE_LAND + chunks.getGenerator().getBaseHeight(pos.getX(), pos.getZ(),
                Heightmap.Types.WORLD_SURFACE_WG, level, chunks.randomState());
    }

    /** Whether the spot itself suits the kind, whoever's region it is in. */
    public static boolean fits(DinosaurKind kind, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.realm) {
            case LAND -> onSurface(level, pos);
            case SHORE -> onSurface(level, pos) && nearWater(level, pos);
            case WATER -> inOpenWater(kind, level, pos);
        };
    }

    /** Whether the region around {@code pos} is one this kind lives in: one in {@link DinosaurKind.Range#rarity}. */
    public static boolean isHome(DinosaurKind kind, long seed, BlockPos pos) {
        long mixed = Mth.getSeed(Math.floorDiv(pos.getX(), REGION), 31 * (kind.ordinal() + 1), Math.floorDiv(pos.getZ(), REGION)) ^ seed;
        return RandomSource.create(mixed).nextInt(kind.range.rarity()) == 0;
    }

    /** Under the sky or a tree, never in a cave. */
    public static boolean onSurface(ServerLevelAccessor level, BlockPos pos) {
        return pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ())
                && level.getRawBrightness(pos, 0) > 4;
    }

    /** Whether water lies within {@link #SHORE} blocks. */
    public static boolean nearWater(ServerLevelAccessor level, BlockPos pos) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -SHORE; dx <= SHORE; dx += 2) {
            for (int dz = -SHORE; dz <= SHORE; dz += 2) {
                for (int dy = 0; dy >= -4; dy--) {
                    if (level.getFluidState(at.setWithOffset(pos, dx, dy, dz)).is(FluidTags.WATER)) return true;
                }
            }
        }
        return false;
    }

    /** Off the bottom and under the surface of the sea (not a flooded cave), with room for the great kinds. */
    private static boolean inOpenWater(DinosaurKind kind, ServerLevelAccessor level, BlockPos pos) {
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ());
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        return pos.getY() > floor && pos.getY() + Mth.ceil(kind.body.height()) < top && top - floor >= 2 + 2 * kind.size
                && level.getFluidState(pos.above(Mth.ceil(kind.body.height()))).is(FluidTags.WATER);
    }
}
