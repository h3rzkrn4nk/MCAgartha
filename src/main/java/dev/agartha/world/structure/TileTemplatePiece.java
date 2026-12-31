package dev.agartha.world.structure;

import dev.agartha.Agartha;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * One tile of a {@link TiledSiteStructure}: a template read straight from the data pack, not
 * through the server's template manager, which keeps every template it loads for good (the castle's
 * tiles together hold 3.4 million blocks). A few recent tiles are kept; each fills one chunk.
 * A tile with no file places nothing.
 */
public final class TileTemplatePiece extends StructurePiece {
    private final Identifier template;
    private final BlockPos origin;

    public TileTemplatePiece(Identifier template, BlockPos origin, int sizeX, int sizeY, int sizeZ) {
        super(AgarthaStructures.TILE_PIECE.get(), 0, new BoundingBox(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + sizeX - 1, origin.getY() + sizeY - 1, origin.getZ() + sizeZ - 1));
        this.template = template;
        this.origin = origin;
    }

    public TileTemplatePiece(CompoundTag tag) {
        super(AgarthaStructures.TILE_PIECE.get(), tag);
        this.template = Identifier.parse(tag.getStringOr("Template", "agartha:missing"));
        this.origin = new BlockPos(tag.getIntOr("TPX", 0), tag.getIntOr("TPY", 0), tag.getIntOr("TPZ", 0));
    }

    /** The tile's column and row in its site, from its template name ({@code tile_<x>_<z>}). */
    int @Nullable [] tileIndex() {
        String path = template.getPath();
        int at = path.lastIndexOf("/tile_");
        if (at < 0) return null;
        String[] parts = path.substring(at + 6).split("_");
        if (parts.length != 2) return null;
        try {
            return new int[] {Integer.parseInt(parts[0]), Integer.parseInt(parts[1])};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Whether this tile was cut from the given site template folder (e.g. {@code agartha:heart_of_the_sun}). */
    public boolean ofSite(Identifier tiles) {
        return template.getNamespace().equals(tiles.getNamespace())
                && template.getPath().startsWith(tiles.getPath() + "/tile_");
    }

    /** The whole site's corner: the template origin of tile 0_0. Sites are never rotated. */
    public @Nullable BlockPos siteOrigin() {
        int[] index = tileIndex();
        return index == null ? null : origin.offset(-index[0] * TiledSiteStructure.TILE, 0, -index[1] * TiledSiteStructure.TILE);
    }

    BlockPos origin() { return origin; }

    /** The tile's template, or null if it has no file. */
    @Nullable StructureTemplate template(WorldGenLevel level) { return load(level, template); }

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
        // Atlantis stores waterlogging explicitly. Taking water from the prefilled basin
        // would turn the dry gallery stairs and observatory buds into water sources.
        if (template.getNamespace().equals(Agartha.MOD_ID) && template.getPath().startsWith("atlantis/tile_")) {
            settings.setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }
        tile.placeInWorld(level, origin, origin, settings, random, 2);
    }

    /** Recently used tiles; an empty value marks a tile without a file. */
    private static final Map<Identifier, Optional<StructureTemplate>> RECENT = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Identifier, Optional<StructureTemplate>> eldest) {
            return size() > 16;
        }
    };

    private static StructureTemplate load(WorldGenLevel level, Identifier id) {
        synchronized (RECENT) {
            Optional<StructureTemplate> known = RECENT.get(id);
            if (known != null) return known.orElse(null);
        }
        MinecraftServer server = level.getLevel().getServer();
        Identifier file = Identifier.fromNamespaceAndPath(id.getNamespace(), "structure/" + id.getPath() + ".nbt");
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
