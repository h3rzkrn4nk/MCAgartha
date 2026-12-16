package dev.agartha.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import javax.annotation.Nullable;

/** The surface landing of the Archive's paired lodestones. */
final class ArchiveLiftPiece extends StructurePiece {
    private static final int RADIUS = 2;
    private static final int FOUNDATION = 6;
    /** The sign's first line: which site the lift serves. */
    private final String label;

    private ArchiveLiftPiece(BlockPos pad, String label) {
        super(AgarthaStructures.ARCHIVE_LIFT.get(), 0, BoundingBox.fromCorners(
                pad.offset(-RADIUS, -FOUNDATION, -RADIUS), pad.offset(RADIUS, 3, RADIUS)));
        this.label = label;
    }

    ArchiveLiftPiece(CompoundTag tag) {
        super(AgarthaStructures.ARCHIVE_LIFT.get(), tag);
        label = tag.contains("Label", net.minecraft.nbt.Tag.TAG_STRING) ? tag.getString("Label") : "High Archive";
    }

    static @Nullable ArchiveLiftPiece findSite(Structure.GenerationContext context, BoundingBox archive, String label) {
        var generator = context.chunkGenerator();
        var heights = context.heightAccessor();
        var random = context.randomState();
        var center = archive.getCenter();
        BlockPos best = null;
        int bestSlope = Integer.MAX_VALUE;
        for (BlockPos candidate : BlockPos.spiralAround(BlockPos.ZERO, 4, Direction.EAST, Direction.SOUTH)) {
            int x = center.getX() + candidate.getX() * 8, z = center.getZ() + candidate.getZ() * 8;
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (int dx = -RADIUS; dx <= RADIUS; dx += RADIUS) {
                for (int dz = -RADIUS; dz <= RADIUS; dz += RADIUS) {
                    int floor = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
                    int surface = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
                    if (surface != floor || surface + 4 >= archive.minY()) max = Integer.MAX_VALUE;
                    min = Math.min(min, floor);
                    max = Math.max(max, surface);
                }
            }
            if (max == Integer.MAX_VALUE) continue;
            int slope = max - min;
            if (slope >= bestSlope) continue;
            best = new BlockPos(x, min + slope / 2, z);
            bestSlope = slope;
            if (slope <= 2) break;
        }
        return best == null || bestSlope > 4 ? null : new ArchiveLiftPiece(best, label);
    }

    BlockPos lodestone() {
        var box = getBoundingBox();
        return box.getCenter().atY(box.minY() + FOUNDATION + 1);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Label", label);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos referencePos) {
        var box = getBoundingBox();
        var stone = lodestone();
        int floor = stone.getY() - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                for (int y = floor - 1; y >= box.minY(); y--) {
                    pos.set(x, y, z);
                    if (level.getBlockState(pos).isSolidRender(level, pos)) break;
                    level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), 2);
                }
                level.setBlock(pos.set(x, floor, z), Blocks.POLISHED_TUFF.defaultBlockState(), 2);
                for (int y = floor + 1; y <= box.maxY(); y++) {
                    level.setBlock(pos.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        if (chunkBox.isInside(stone)) level.setBlock(stone, Blocks.LODESTONE.defaultBlockState(), 2);
        for (int dx : new int[]{-2, 2}) {
            BlockPos lamp = stone.offset(dx, 0, 0);
            if (chunkBox.isInside(lamp)) {
                level.setBlock(lamp, Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
                level.setBlock(lamp.above(), Blocks.LANTERN.defaultBlockState(), 2);
            }
        }
        BlockPos sign = stone.north(2);
        if (chunkBox.isInside(sign)) {
            level.setBlock(sign, Blocks.SPRUCE_SIGN.defaultBlockState(), 2);
            if (level.getBlockEntity(sign) instanceof SignBlockEntity signEntity) {
                var messages = new ListTag();
                for (String line : new String[]{label, "Lodestone lift", "Use empty hand", ""}) {
                    // 1.21.1 stores each sign line as a JSON component.
                    messages.add(StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(
                            net.minecraft.network.chat.Component.literal(line), level.registryAccess())));
                }
                var text = new CompoundTag();
                text.put("messages", messages);
                var tag = new CompoundTag();
                tag.put("front_text", text);
                tag.put("back_text", text.copy());
                signEntity.loadWithComponents(tag, level.registryAccess());
            }
        }
    }
}
