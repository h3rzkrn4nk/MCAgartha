package dev.agartha.mixin;

import dev.agartha.world.AgarthaBiomeSource;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** No vanilla structures in Agartha.
 *
 * <p>Vanilla filler biomes (plains, taiga, savanna...) are mixed into the Agartha climate
 * grid, and vanilla structure sets select biomes through vanilla biome tags, so villages,
 * outposts, ruined portals etc. would start generating there. Editing those tags would also
 * remove them from the Overworld. Instead, the Agartha dimension's structure state simply
 * skips every {@code minecraft:} structure set; Agartha's own sets still apply, among them its strongholds.
 */
@Mixin(ChunkGeneratorStructureState.class)
public abstract class ChunkGeneratorStructureStateMixin {
    @Redirect(method = "createForNormal",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/HolderLookup;listElements()Ljava/util/stream/Stream;"))
    private static Stream<Holder.Reference<StructureSet>> agartha$skipVanillaStructures(HolderLookup<StructureSet> lookup,
            RandomState randomState, long seed, BiomeSource biomeSource, HolderLookup<StructureSet> structureSets) {
        Stream<Holder.Reference<StructureSet>> all = lookup.listElements();
        if (!(biomeSource instanceof AgarthaBiomeSource)) return all;
        return all.filter(set -> !set.key().identifier().getNamespace().equals("minecraft"));
    }
}
