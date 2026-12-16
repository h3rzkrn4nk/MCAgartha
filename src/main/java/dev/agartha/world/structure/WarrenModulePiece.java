package dev.agartha.world.structure;

import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** Reusable Warren template. Room exits are cut only where the layout put a passage. */
public final class WarrenModulePiece extends StructurePiece {
    private final String module;
    private final BlockPos origin;
    private final Rotation rotation;
    private final int exits;
    private final StructureTemplate template;

    WarrenModulePiece(StructureTemplateManager manager, String module, BlockPos origin, Rotation rotation, int exits) {
        super(AgarthaStructures.WARREN_MODULE.get(), 0, load(manager, module).getBoundingBox(settings(rotation), origin));
        this.module = module;
        this.origin = origin;
        this.rotation = rotation;
        this.exits = exits;
        this.template = load(manager, module);
    }

    static WarrenModulePiece centeredRoom(StructureTemplateManager manager, String module, BlockPos center,
            int radius, Rotation rotation, int exits) {
        BlockPos rotatedCenter = StructureTemplate.calculateRelativePosition(settings(rotation), new BlockPos(radius, 0, radius));
        return new WarrenModulePiece(manager, module, center.subtract(rotatedCenter), rotation, exits);
    }

    WarrenModulePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(AgarthaStructures.WARREN_MODULE.get(), tag);
        module = tag.getString("Module");
        origin = new BlockPos(tag.getInt("PX"), tag.getInt("PY"), tag.getInt("PZ"));
        rotation = Rotation.valueOf((tag.contains("Rotation") ? tag.getString("Rotation") : "NONE"));
        exits = tag.getInt("Exits");
        template = load(context.structureTemplateManager(), module);
    }

    private static StructureTemplate load(StructureTemplateManager manager, String module) {
        return manager.getOrCreate(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "hollowed_warren/modules/" + module));
    }

    private static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setRotationPivot(new BlockPos(3, 0, 0))
                .setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
    }

    static int door(Direction direction) {
        return 1 << direction.get2DDataValue();
    }

    static Rotation face(Direction direction) {
        return switch (direction) {
            case SOUTH -> Rotation.NONE;
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> throw new IllegalArgumentException("Expected a horizontal Warren passage");
        };
    }

    public String module() {
        return module;
    }

    public int templateLength() {
        return template.getSize().getZ();
    }

    public BlockPos at(int x, int y, int z) {
        return StructureTemplate.calculateRelativePosition(settings(rotation), new BlockPos(x, y, z)).offset(origin);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Module", module);
        tag.putInt("PX", origin.getX());
        tag.putInt("PY", origin.getY());
        tag.putInt("PZ", origin.getZ());
        tag.putString("Rotation", rotation.name());
        tag.putInt("Exits", exits);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos referencePos) {
        template.placeInWorld(level, origin, origin, settings(rotation).setBoundingBox(chunkBox), random, 2);
        if (exits == 0) return;
        BoundingBox box = getBoundingBox();
        BlockPos centre = new BlockPos(box.getCenter().getX(), box.minY(), box.getCenter().getZ());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if ((exits & door(side)) == 0) continue;
            BlockPos face = centre.relative(side, box.getXSpan() / 2);
            Direction across = side.getClockWise();
            for (int offset = -1; offset <= 1; offset++) {
                for (int y = 1; y <= 4; y++) {
                    BlockPos pos = face.relative(across, offset).above(y);
                    if (chunkBox.isInside(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }
}
