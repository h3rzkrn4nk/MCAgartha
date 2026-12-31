package dev.agartha.world.structure;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.world.LowlandWaterFeature;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Seats the wheelhouse on a bank with the millrace along an existing river channel. */
public final class VaelMillRuinStructure extends Structure {
    public static final MapCodec<VaelMillRuinStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(structure -> structure.startPool),
            // The intact mill stands near a leyline instead of far from every one.
            com.mojang.serialization.Codec.BOOL.optionalFieldOf("near_leylines", false).forGetter(structure -> structure.nearLeylines)
    ).apply(instance, VaelMillRuinStructure::new));

    private static final int WATERLINE = LowlandWaterFeature.WATERLINE;
    // Local coordinates in the hand-built river mill template (structure/vael_mill_ruin/river_mill.nbt):
    // the race water fills layers 0-1 between x 17 and 21 (the wheel stands in it at x 19, z 14-16), and
    // the bank's ground layer is layer 2. The template keeps no air: the ground above the bank is cleared here.
    private static final int BANK_LEVEL = 2;
    private static final int BASE_Y = WATERLINE - BANK_LEVEL;
    private static final int BANK_EDGE = 15;
    private static final int TEMPLATE_WIDTH = 23;
    private static final int RACE_CENTER = 19;
    private static final int RACE_MIDDLE = 14;
    private static final int RACE_LENGTH = 28;
    /** Depth the noise must give at both ends; the race itself is {@link #RACE_DEPTH} deep, and features may
     *  raise the finished bed a little. */
    private static final int MIN_RIVER_DEPTH = 5;
    public static final int RACE_DEPTH = 2;
    /** How far the land around the mill may rise above the waterline: more is a gorge. */
    private static final int MAX_BANK_RISE = 12;
    /** Template-local x, z points around the footprint (x 0-22 across the river, z 0-27 along it). */
    private static final int[][] GORGE_RING = {{-8, -8}, {-8, 14}, {-8, 35}, {4, -10}, {4, 37}, {12, -10}, {12, 37},
            {34, -8}, {34, 14}, {34, 35}, {42, 14}};
    /** The ruin stands at least this far from every leyline. Smaller than the other ruins' distance, since few
     *  places have a river; the intact mill keeps inside it, so the two never claim the same bank. */
    public static final int LEYLINE_DISTANCE = 600;
    private static final int PADDED_MILL_RADIUS = 42;
    // Twice this plus the mill's length must stay within the sets' separation (8 chunks), so mills cannot overlap.
    private static final int SEARCH_RADIUS = 48;
    private static final int SEARCH_STEP = 3;

    private final Holder<StructureTemplatePool> startPool;
    private final boolean nearLeylines;

    public VaelMillRuinStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, boolean nearLeylines) {
        super(settings);
        this.startPool = startPool;
        this.nearLeylines = nearLeylines;
    }

    /** The intact mill's reach to a leyline or node: wider than the settlements', since it also needs a river. */
    public static final int NEAR_REACH = 600;

    /** Whether a mill centred here keeps its leyline rule: far from every line (the ruin), or beside
     *  one without standing on it (the intact mill). */
    private boolean leylinesFit(long seed, int x, int z, int pad) {
        if (!nearLeylines) return VaelSiteStructure.remoteEnough(seed, x, z, LEYLINE_DISTANCE + pad);
        if (!VaelSiteStructure.nearLeyline(seed, x, z, NEAR_REACH)) return false;
        var lines = dev.agartha.world.Leylines.forSeed(seed);
        for (int dx = -pad; dx <= pad; dx += 6) {
            for (int dz = -pad; dz <= pad; dz += 6) {
                if (lines.strength(x + dx, z + dz) > 0.0) return false;
            }
        }
        return true;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        if (!nearLeylines && !VaelSiteStructure.remoteEnough(context.seed(), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(),
                LEYLINE_DISTANCE - SEARCH_RADIUS - 12)) {
            return Optional.empty();
        }
        if (nearLeylines && !VaelSiteStructure.nearLeyline(context.seed(), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(),
                NEAR_REACH + SEARCH_RADIUS + 12)) {
            return Optional.empty();
        }
        NormalNoise channels = context.randomState().getOrCreateNoise(LowlandWaterFeature.CHANNELS);
        Rotation[] rotations = Rotation.values();
        int firstRotation = context.random().nextInt(rotations.length);
        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx += SEARCH_STEP) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz += SEARCH_STEP) {
                BlockPos middle = new BlockPos(chunk.getMiddleBlockX() + dx, BASE_Y, chunk.getMiddleBlockZ() + dz);
                if (!nearChannel(channels, middle) || surface(context, middle) > WATERLINE - MIN_RIVER_DEPTH) continue;
                for (int i = 0; i < rotations.length; i++) {
                    Rotation rotation = rotations[(firstRotation + i) % rotations.length];
                    BlockPos origin = middle.subtract(new BlockPos(RACE_CENTER, 0, RACE_MIDDLE).rotate(rotation));
                    if (!fits(context, channels, origin, rotation)) continue;
                    var template = startPool.value().getRandomTemplate(context.random());
                    if (template == EmptyPoolElement.INSTANCE) return Optional.empty();
                    var manager = context.structureTemplateManager();
                    var box = template.getBoundingBox(manager, origin, rotation);
                    BlockPos center = box.getCenter();
                    if (!leylinesFit(context.seed(), center.getX(), center.getZ(), PADDED_MILL_RADIUS)) continue;
                    var piece = new PoolElementStructurePiece(manager, template, origin, template.getGroundLevelDelta(),
                            rotation, box, LiquidSettings.IGNORE_WATERLOGGING);
                    BlockPos bank = at(origin, rotation, 8, BANK_LEVEL, RACE_MIDDLE);
                    return Optional.of(new GenerationStub(bank, builder -> builder.addPiece(piece)));
                }
            }
        }
        return Optional.empty();
    }

    private static boolean fits(GenerationContext context, NormalNoise channels, BlockPos origin, Rotation rotation) {
        BlockPos bank = at(origin, rotation, 8, BANK_LEVEL, RACE_MIDDLE);
        if (!context.validBiome().test(biome(context, bank))) return false;

        // A river must continue beyond both ends. Let the millrace straighten small bends
        // inside the footprint, and use the depth at each end to rule out shallow basins.
        if (surface(context, at(origin, rotation, RACE_CENTER, BANK_LEVEL, RACE_MIDDLE)) > WATERLINE - 1) return false;
        for (int z : new int[]{-5, -1, RACE_LENGTH, RACE_LENGTH + 4}) {
            BlockPos center = at(origin, rotation, RACE_CENTER, BANK_LEVEL, z);
            if (!nearChannel(channels, center) || surface(context, center) > WATERLINE - MIN_RIVER_DEPTH
                    || !LowlandWaterFeature.canFill(biome(context, center), channels, center)) return false;
        }
        for (int z : new int[]{-1, RACE_LENGTH}) {
            for (int x = 17; x <= 21; x++) { // the whole race width, both banks of the wheel
                BlockPos mouth = at(origin, rotation, x, BANK_LEVEL, z);
                int floor = floor(context, mouth);
                if (floor < WATERLINE - LowlandWaterFeature.MAX_DEPTH || floor >= WATERLINE
                        || !LowlandWaterFeature.canFill(biome(context, mouth), channels, mouth)) return false;
            }
        }
        for (int z : new int[]{-5, -1, RACE_LENGTH, RACE_LENGTH + 4}) {
            int depth = WATERLINE - floor(context, at(origin, rotation, RACE_CENTER, BANK_LEVEL, z));
            if (depth < MIN_RIVER_DEPTH || depth > LowlandWaterFeature.MAX_DEPTH) return false;
        }
        // Keep a mostly dry, gentle bank beneath the yard and wheelhouse.
        for (int x : new int[]{1, 8}) {
            for (int z : new int[]{1, 7, 14, 21, 26}) {
                double height = surface(context, at(origin, rotation, x, BANK_LEVEL, z));
                if (height < WATERLINE - 2 || height > WATERLINE + 10) return false;
            }
        }
        // No gorge: the land around the mill, behind the yard, past both ends and across the river,
        // stays within a few blocks of the bank, so the mill stands in an open valley.
        for (int[] ring : GORGE_RING) {
            if (surface(context, at(origin, rotation, ring[0], BANK_LEVEL, ring[1])) > WATERLINE + MAX_BANK_RISE) return false;
        }
        return true;
    }

    private static boolean nearChannel(NormalNoise channels, BlockPos pos) {
        return Math.abs(channels.getValue(pos.getX(), 0, pos.getZ())) < 0.06; // where LowlandWaterFeature fills rivers
    }

    private static double surface(GenerationContext context, BlockPos pos) {
        // 1.21.1 has no 2D surface level: invert the converted density, (surface - y) / 32 + 0.390625 + 1/64
        // (tools/port_to_1_21_1.py), read at y = 0.
        return (context.randomState().router().initialDensityWithoutJaggedness()
                .compute(new DensityFunction.SinglePointContext(pos.getX(), 0, pos.getZ())) - 0.390625 - 1.0 / 64.0) * 32.0;
    }

    private static int floor(GenerationContext context, BlockPos pos) {
        return context.chunkGenerator().getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
    }

    private static Holder<Biome> biome(GenerationContext context, BlockPos pos) {
        return context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(pos.getX()),
                QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()), context.randomState().sampler());
    }

    private static BlockPos at(BlockPos origin, Rotation rotation, int x, int y, int z) {
        return origin.offset(new BlockPos(x, y, z).rotate(rotation));
    }

    @Override
    public BoundingBox adjustBoundingBox(BoundingBox box) {
        return VaelSiteStructure.withSkirt(box);
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, PiecesContainer pieces) {
        var nearby = VaelSiteStructure.nearbyPieces(structures, chunk, pieces);
        for (var rawPiece : pieces.pieces()) {
            if (!(rawPiece instanceof PoolElementStructurePiece piece) || piece.getPosition().getY() != BASE_Y) continue;
            BoundingBox box = piece.getBoundingBox();
            // Starts saved before rivers used the old, wider dry-mill template.
            if (Math.min(box.getXSpan(), box.getZSpan()) != TEMPLATE_WIDTH) continue;
            BlockPos origin = piece.getPosition();
            Rotation rotation = piece.getRotation();
            VaelSiteStructure.skirt(level, box, chunkBox, false, WATERLINE, BANK_LEVEL, nearby);
            if (!box.intersects(chunkBox)) continue;
            // The template keeps no air: clear the bank's ground and anything grown on it from the ground layer
            // up, then set the mill again, so no hillside or tree stands inside the buildings or over the race.
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int top = Math.min((level.getMaxBuildHeight() - 1), box.maxY() + VaelSiteStructure.CLEAR_ABOVE);
            for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
                for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                    for (int y = origin.getY() + BANK_LEVEL; y <= top; y++) {
                        if (!level.getBlockState(pos.set(x, y, z)).isAir() && !VaelSiteStructure.inAny(nearby, pos)) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
            piece.postProcess(level, structures, generator, random, chunkBox, chunk, box.getCenter());
            startPool.unwrapKey().ifPresent(key -> HamletWallBlock.place(level, piece, chunkBox, key.location()));
            BoundingBox bank = BoundingBox.fromCorners(at(origin, rotation, 0, BANK_LEVEL, 0),
                    at(origin, rotation, BANK_EDGE, BANK_LEVEL, RACE_LENGTH - 1));
            VaelSiteStructure.foundation(level, bank, chunkBox);
        }
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.VAEL_MILL_RUIN.get();
    }
}
