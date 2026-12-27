package dev.agartha.world.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * A wrecked explorer ship (design: Wrecked Ships): one of the vanilla shipwreck templates, placed
 * like vanilla's but with Agartha loot on its three marked chests and one of three ways to lie:
 *
 * <ul>
 *   <li>{@code coastal}: in shallow water (at most {@link #SHALLOW} deep) on the seabed, its hull
 *       breaking the surface; on dry shore half buried, as a vanilla beached wreck;</li>
 *   <li>{@code deep}: on the seabed under at least {@link #DEEP} blocks of water;</li>
 *   <li>{@code dreaming}: hanging in the middle of deep water, with a broken copy of itself (the
 *       echo) floating above it, turned the other way and without loot.</li>
 * </ul>
 *
 * The height is read from the generator's terrain when the start is made, so every chunk of the
 * wreck agrees on it. A ship should only list templates with a {@code map_chest} marker: that chest
 * holds the explorer's journal. Sunken treasure uses the same placement with its own templates, which
 * hold a {@code treasure_chest} only.
 */
public final class WreckStructure extends Structure {
    public enum Mode implements StringRepresentable {
        COASTAL("coastal"), DEEP("deep"), DREAMING("dreaming");

        public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);
        private final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final MapCodec<WreckStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Mode.CODEC.fieldOf("mode").forGetter(s -> s.mode),
            ResourceLocation.CODEC.listOf().fieldOf("templates").forGetter(s -> s.templates),
            WreckPiece.Loot.CODEC.fieldOf("loot").forGetter(s -> s.loot),
            net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType.LIST_CODEC.optionalFieldOf("processors").forGetter(s -> s.processors),
            Codec.intRange(0, 16).optionalFieldOf("sunk", 0).forGetter(s -> s.sunk)
    ).apply(i, WreckStructure::new));

    /** The deepest water a coastal wreck lies in. */
    static final int SHALLOW = 10;
    /** The least water over a deep wreck. */
    static final int DEEP = 12;
    /** The least water over a dreaming wreck: it rests on the shelf, and hangs in the water with its echo above only where the sea is deep enough. */
    static final int DREAMING_DEPTH = 12;
    /** Water kept over a dreaming wreck's echo. */
    private static final int ECHO_COVER = 3;

    private final Mode mode;
    private final List<ResourceLocation> templates;
    private final WreckPiece.Loot loot;
    private final Optional<Holder<StructureProcessorList>> processors;
    /** How many of the template's lowest layers lie buried in the seabed. */
    private final int sunk;

    public WreckStructure(StructureSettings settings, Mode mode, List<ResourceLocation> templates, WreckPiece.Loot loot,
            Optional<Holder<StructureProcessorList>> processors, int sunk) {
        super(settings);
        this.sunk = sunk;
        this.mode = mode;
        this.templates = templates;
        this.loot = loot;
        this.processors = processors;
    }

    /**
     * The mean ocean-floor height under the corners and middle of the hull, as vanilla seats its wrecks.
     * {@link Structure#getMeanFirstOccupiedHeight} reads the world surface, which at sea is the water line.
     */
    private static int seabed(GenerationContext context, BoundingBox box) {
        var generator = context.chunkGenerator();
        int[][] at = {{box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()},
                {(box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2}};
        int sum = 0;
        for (int[] p : at) sum += generator.getBaseHeight(p[0], p[1], Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
        return sum / at.length;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (templates.isEmpty()) return Optional.empty();
        RandomSource random = context.random();
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        // No hull lands in a grounded site (Atlantis, the Heart of the Sun) or against its edge.
        if (TiledSiteStructure.claimed(context, x, z, 24)) return Optional.empty();
        var generator = context.chunkGenerator();
        long column = dev.agartha.world.GroundColumn.heights(generator, x, z, context.heightAccessor(), context.randomState());
        int surface = dev.agartha.world.GroundColumn.surface(column), floor = dev.agartha.world.GroundColumn.floor(column);
        int depth = surface - floor;
        boolean beached = false;
        switch (mode) {
            case COASTAL -> {
                if (depth > SHALLOW) return Optional.empty();
                beached = depth == 0;
            }
            case DEEP -> {
                if (depth < DEEP) return Optional.empty();
            }
            case DREAMING -> {
                if (depth < DREAMING_DEPTH) return Optional.empty();
            }
        }
        ResourceLocation template = templates.get(random.nextInt(templates.size()));
        Rotation rotation = Rotation.getRandom(random);
        BlockPos corner = new BlockPos(context.chunkPos().getMinBlockX(), floor, context.chunkPos().getMinBlockZ());
        var manager = context.structureTemplateManager();
        Optional<StructureTemplate> loaded = manager.get(template);
        if (loaded.isEmpty()) return Optional.empty();
        WreckPiece wreck = new WreckPiece(manager, template, corner, rotation, loot, processors, false);
        BoundingBox box = wreck.getBoundingBox();
        int height = loaded.get().getSize().getY();
        int y;
        if (beached) {
            // As vanilla: half buried below the lowest ground under it.
            y = Structure.getLowestY(context, box.minX(), box.minZ(), box.getXSpan(), box.getZSpan()) - height / 2 - random.nextInt(3);
        } else {
            int seabed = seabed(context, box);
            y = mode == Mode.DREAMING ? seabed + Math.max(0, (depth - 2 * height - ECHO_COVER) / 2) : seabed - sunk;
        }
        wreck.moveTo(y);
        StructurePiecesBuilder builder = new StructurePiecesBuilder();
        builder.addPiece(wreck);
        if (mode == Mode.DREAMING) {
            // The echo: the same hull turned the other way in the water above, half rotted away.
            WreckPiece echo = new WreckPiece(manager, template, corner.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3),
                    rotation.getRotated(Rotation.CLOCKWISE_180), loot, processors, true);
            echo.moveTo(y + height + 2 + random.nextInt(3));
            if (echo.getBoundingBox().maxY() <= surface - ECHO_COVER) builder.addPiece(echo);
        }
        return Optional.of(new GenerationStub(box.getCenter().atY(y), Either.right(builder)));
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.WRECK.get();
    }
}
