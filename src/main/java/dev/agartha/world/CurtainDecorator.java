package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

public final class CurtainDecorator extends TreeDecorator {
    public static final MapCodec<CurtainDecorator> CODEC=RecordCodecBuilder.mapCodec(i -> i.group(
        BlockStateProvider.CODEC.fieldOf("provider").forGetter(p -> p.provider),
        Codec.intRange(1,5).fieldOf("min_length").forGetter(p -> p.min),
        Codec.intRange(1,5).fieldOf("max_length").forGetter(p -> p.max),
        Codec.floatRange(0,1).fieldOf("probability").forGetter(p -> p.probability),
        Codec.BOOL.optionalFieldOf("from_logs",false).forGetter(p -> p.fromLogs)
    ).apply(i,CurtainDecorator::new));
    private final BlockStateProvider provider;
    private final int min,max;
    private final float probability;
    private final boolean fromLogs;
    public CurtainDecorator(BlockStateProvider provider,int min,int max,float probability,boolean fromLogs) {
        this.provider=provider;this.min=min;this.max=max;this.probability=probability;this.fromLogs=fromLogs;
        if(max<min)throw new IllegalArgumentException("Curtain length range");
    }
    @Override protected TreeDecoratorType<?> type(){return AgarthaTreeTypes.CURTAIN.get();}
    @Override public void place(Context c){
        var anchors=fromLogs?c.logs():c.leaves();
        int top=c.logs().isEmpty()?0:c.logs().getLast().getY();
        for(BlockPos anchor:anchors){
            if(fromLogs && anchor.getY()<top-1 || c.random().nextFloat()>probability)continue;
            BlockPos start=fromLogs?anchor.relative(Direction.Plane.HORIZONTAL.getRandomDirection(c.random())):anchor.below();
            int length=min+c.random().nextInt(max-min+1);
            for(int y=0;y<length;y++){
                BlockPos pos=start.below(y);
                if(!c.isAir(pos))break;
                c.setBlock(pos,provider.getState(c.level(),c.random(),pos));
            }
        }
    }
}
