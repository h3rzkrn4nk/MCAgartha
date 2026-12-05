package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

/** Bounded horizontal steps retain face-connected trunks, with an optional 2-wide base. */
public final class LeaningTrunkPlacer extends TrunkPlacer {
    public static final MapCodec<LeaningTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(i -> trunkPlacerParts(i).and(i.group(
        Direction.CODEC.fieldOf("direction").forGetter(p -> p.direction),
        Codec.intRange(0, 4).fieldOf("amount").forGetter(p -> p.amount),
        Codec.intRange(1, 2).optionalFieldOf("width", 1).forGetter(p -> p.width)
    )).apply(i, LeaningTrunkPlacer::new));
    private final Direction direction;
    private final int amount, width;
    public LeaningTrunkPlacer(int base, int a, int b, Direction direction, int amount, int width) {
        super(base,a,b); this.direction=direction; this.amount=amount; this.width=width;
        if (direction.getAxis().isVertical()) throw new IllegalArgumentException("Trunk lean must be horizontal");
    }
    @Override protected TrunkPlacerType<?> type() { return AgarthaTreeTypes.LEANING.get(); }
    @Override public List<FoliagePlacer.FoliageAttachment> placeTrunk(LevelSimulatedReader level, BiConsumer<BlockPos,BlockState> setter,
            RandomSource random, int height, BlockPos origin, TreeConfiguration config) {
        // Keep the configured direction for resource compatibility, but vary the lean per tree.
        Direction actualDirection = Direction.from2DDataValue(random.nextInt(4));
        List<BlockPos> positions=new ArrayList<>();
        int previous=0;
        for (int y=0;y<height;y++) {
            // A wide willow has a continuous 2x2 buttress before its crown leans.
            int lean=amount*Math.max(0,y-(width==2?3:0))/Math.max(1,height-1-(width==2?3:0));
            // Horizontal connector on the previous layer avoids diagonal floating segments.
            if (lean!=previous) positions.add(origin.above(Math.max(0,y-1)).relative(actualDirection,lean));
            for(int x=0;x<(y<4?width:1);x++) for(int z=0;z<(y<4?width:1);z++)
                positions.add(origin.offset(x,y,z).relative(actualDirection,lean));
            previous=lean;
        }
        // Preflight the displaced trunk too; vanilla's clearance scan is centered on origin.
        for(BlockPos pos:positions) if(!validTreePos(level,pos)) return List.of();
        for(int x=0;x<width;x++) for(int z=0;z<width;z++) setDirtAt(level,setter,random,origin.offset(x,-1,z),config);
        for(BlockPos pos:positions) placeLog(level,setter,random,pos,config);
        return List.of(new FoliagePlacer.FoliageAttachment(origin.above(height).relative(actualDirection,amount),0,false));
    }
}
