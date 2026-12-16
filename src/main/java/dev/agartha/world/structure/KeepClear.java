package dev.agartha.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Another structure set a site keeps clear of: no start of that set may be possible within
 * {@code chunks} chunks. Like a vanilla exclusion zone, but a site may list several sets, and a
 * candidate counts only where the biome lets one of the set's structures stand. Starts are not
 * read (they may not exist yet); the check is the same arithmetic the other set's placement uses.
 */
public record KeepClear(ResourceLocation set, int chunks) {
    public static final Codec<KeepClear> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("set").forGetter(KeepClear::set),
            Codec.intRange(1, 32).fieldOf("chunks").forGetter(KeepClear::chunks)
    ).apply(i, KeepClear::new));
    public static final Codec<List<KeepClear>> LIST = CODEC.listOf();

    /** Whether any of the listed sets could start a structure near this chunk. */
    public static boolean crowded(Structure.GenerationContext context, List<KeepClear> avoid) {
        for (KeepClear clear : avoid) if (clear.near(context)) return true;
        return false;
    }

    boolean near(Structure.GenerationContext context) {
        var found = context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET)
                .getHolder(ResourceKey.create(Registries.STRUCTURE_SET, set));
        if (found.isEmpty()) return false;
        StructureSet other = found.get().value();
        if (!(other.placement() instanceof RandomSpreadStructurePlacement spread)) return false;
        ChunkPos at = context.chunkPos();
        int spacing = spread.spacing();
        for (int rx = Math.floorDiv(at.x - chunks, spacing); rx <= Math.floorDiv(at.x + chunks, spacing); rx++) {
            for (int rz = Math.floorDiv(at.z - chunks, spacing); rz <= Math.floorDiv(at.z + chunks, spacing); rz++) {
                ChunkPos candidate = spread.getPotentialStructureChunk(context.seed(), rx * spacing, rz * spacing);
                if (Math.abs(candidate.x - at.x) > chunks || Math.abs(candidate.z - at.z) > chunks) continue;
                if (fits(context, other, candidate)) return true;
            }
        }
        return false;
    }

    /** Whether the candidate's biome (at the surface of its middle) suits one of the set's structures. */
    private static boolean fits(Structure.GenerationContext context, StructureSet set, ChunkPos chunk) {
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        int y = context.chunkGenerator().getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
        var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z),
                context.randomState().sampler());
        for (var entry : set.structures()) {
            if (entry.structure().value().biomes().contains(biome)) return true;
        }
        return false;
    }
}
