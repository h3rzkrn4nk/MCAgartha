package dev.agartha.world.structure;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.world.PolarMawLocator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdStructure;

/**
 * A vanilla stronghold under Agartha's land. The rooms are vanilla's; only the place differs: the biome is the
 * surface's (vanilla asks at y 0, which in Agartha is a cave biome), the rooms keep above the Crustglass floor and
 * clear of Polar Maws, and other great buried sites are left their room.
 */
public final class AgarthaStrongholdStructure extends Structure {
    public static final MapCodec<AgarthaStrongholdStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            KeepClear.LIST.optionalFieldOf("avoid", List.of()).forGetter(s -> s.avoid)
    ).apply(i, AgarthaStrongholdStructure::new));

    /** Lowest room floor above the world floor (five layers of Crustglass), and from the highest room up to sea level. */
    private static final int ABOVE_FLOOR = 8, COVER = 10;
    /** Above all land and caves, where {@link dev.agartha.world.AgarthaBiomeSource} gives the surface biome of the
     *  column whatever its height. An Eye of Ender tries many places at once on the server thread, and working out
     *  the ground's height at each (and at every neighbour) took seconds. */
    private static final int SKY_Y = 320;
    /** A Maw's shaft and return platform with rock around them. */
    private static final int MAW_MARGIN = 24;
    /** How far from its start a stronghold's rooms can reach, in chunks. */
    private static final int REACH_CHUNKS = 9;

    private final List<KeepClear> avoid;

    public AgarthaStrongholdStructure(StructureSettings settings, List<KeepClear> avoid) {
        super(settings);
        this.avoid = avoid;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(SKY_Y), QuartPos.fromBlock(z),
                context.randomState().sampler());
        if (!context.validBiome().test(biome) || KeepClear.crowded(context, avoid, SKY_Y)) return Optional.empty();
        var rooms = new StrongholdStructure(new StructureSettings(biomes())).findGenerationPoint(context);
        if (rooms.isEmpty()) return Optional.empty();
        StructurePiecesBuilder pieces = rooms.get().getPiecesBuilder();
        int top = context.chunkGenerator().getSeaLevel() - COVER;
        pieces.moveInsideHeights(context.random(), context.chunkGenerator().getMinY() + ABOVE_FLOOR, top);
        if (throughMaw(context.seed(), context.chunkPos(), pieces.getBoundingBox())) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(x, SKY_Y, z), com.mojang.datafixers.util.Either.right(pieces)));
    }

    private static boolean throughMaw(long seed, ChunkPos at, BoundingBox box) {
        BoundingBox wide = box.inflatedBy(MAW_MARGIN);
        int chance = PolarMawLocator.agarthaChance();
        for (int cx = at.x() - REACH_CHUNKS; cx <= at.x() + REACH_CHUNKS; cx++) {
            for (int cz = at.z() - REACH_CHUNKS; cz <= at.z() + REACH_CHUNKS; cz++) {
                if (PolarMawLocator.isMawChunk(seed, cx, cz, chance) && wide.intersects(cx * 16, cz * 16, cx * 16 + 15, cz * 16 + 15)) return true;
            }
        }
        return false;
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.STRONGHOLD.get();
    }
}
