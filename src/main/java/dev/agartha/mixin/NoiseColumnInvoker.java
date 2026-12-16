package dev.agartha.mixin;

import java.util.OptionalInt;
import java.util.function.Predicate;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets {@link dev.agartha.world.GroundColumn} read both worldgen heightmaps from one column scan. */
@Mixin(NoiseBasedChunkGenerator.class)
public interface NoiseColumnInvoker {
    @Invoker("iterateNoiseColumn")
    OptionalInt agartha$iterateNoiseColumn(LevelHeightAccessor heights, RandomState random, int blockX, int blockZ,
            MutableObject<NoiseColumn> column, Predicate<BlockState> tester);
}
