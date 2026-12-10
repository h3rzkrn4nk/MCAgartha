package dev.agartha.world.structure;

import dev.agartha.Agartha;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * One tile of a {@link TiledSiteStructure}: a template read straight from the data pack, not
 * through the server's template manager, which keeps every template it loads for good (the castle's
 * tiles together hold 3.4 million blocks). A few recent tiles are kept; each fills one chunk.
 * A tile with no file places nothing.
 */
public final class TileTemplatePiece extends StructurePiece {
    private final ResourceLocation template;
    private final BlockPos origin;

    public TileTemplatePiece(ResourceLocation template, BlockPos origin, int sizeX, int sizeY, int sizeZ) {
        super(AgarthaStructures.TILE_PIECE.get(), 0, new BoundingBox(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + sizeX - 1, origin.getY() + sizeY - 1, origin.getZ() + sizeZ - 1));
        this.template = template;
        this.origin = origin;
    }

    public TileTemplatePiece(CompoundTag tag) {
        super(AgarthaStructures.TILE_PIECE.get(), tag);
        this.template = ResourceLocation.parse((tag.contains("Template", net.minecraft.nbt.Tag.TAG_STRING) ? tag.getString("Template") : "agartha:missing"));
        this.origin = new BlockPos((tag.contains("TPX", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getInt("TPX") : 0), (tag.contains("TPY", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getInt("TPY") : 0), (tag.contains("TPZ", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getInt("TPZ") : 0));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Template", template.toString());
        tag.putInt("TPX", origin.getX());
        tag.putInt("TPY", origin.getY());
        tag.putInt("TPZ", origin.getZ());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos referencePos) {
        StructureTemplate tile = load(level, template);
        if (tile == null) return;
        // Known shape, as vanilla jigsaw pieces: the saved build already holds each block's
        // connections, so the neighbour-shape pass (half the placing time) is skipped.
        StructurePlaceSettings settings = new StructurePlaceSettings().setBoundingBox(chunkBox).setKnownShape(true);
        tile.placeInWorld(level, origin, origin, settings, random, 2);
    }

    /** Recently used tiles; an empty value marks a tile without a file. */
    private static final Map<ResourceLocation, Optional<StructureTemplate>> RECENT = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ResourceLocation, Optional<StructureTemplate>> eldest) {
            return size() > 16;
        }
    };

    private static StructureTemplate load(WorldGenLevel level, ResourceLocation id) {
        synchronized (RECENT) {
            Optional<StructureTemplate> known = RECENT.get(id);
            if (known != null) return known.orElse(null);
        }
        MinecraftServer server = level.getLevel().getServer();
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "structure/" + id.getPath() + ".nbt");
        StructureTemplate loaded = null;
        var resource = server.getResourceManager().getResource(file);
        if (resource.isPresent()) {
            try (InputStream input = resource.get().open()) {
                CompoundTag tag = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
                loaded = new StructureTemplate();
                loaded.load(level.holderLookup(Registries.BLOCK), DataFixTypes.STRUCTURE.updateToCurrentVersion(
                        server.getFixerUpper(), tag, NbtUtils.getDataVersion(tag, 500)));
            } catch (Exception exception) {
                Agartha.LOGGER.error("Could not read structure tile {}", file, exception);
                loaded = null;
            }
        }
        synchronized (RECENT) {
            RECENT.put(id, Optional.ofNullable(loaded));
        }
        return loaded;
    }
}
