package dev.agartha.world;

import dev.agartha.registry.AgarthaFlora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Rare Understory accent, promoted under leylines and near leyline marker blocks. */
public final class LacedRootsFeature extends Feature<NoneFeatureConfiguration> {
    private static final TagKey<Block> MARKERS=TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath("agartha","leyline_markers"));
    public LacedRootsFeature() { super(NoneFeatureConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level=context.level();var origin=context.origin();
        if (origin.getY()<5 || origin.getY()>52 || !level.isEmptyBlock(origin)
                || !level.getBiome(origin).is(ResourceLocation.fromNamespaceAndPath("agartha","understory"))) return false;
        // Leylines run on through the Understory below.
        boolean marker=Leylines.forSeed(level.getSeed()).strength(origin.getX()+0.5,origin.getZ()+0.5)>0.4;int bx=origin.getX() & ~15,bz=origin.getZ() & ~15;
        for (int dx=-4;dx<=4;dx++) for (int dz=-4;dz<=4;dz++) {
            int x=origin.getX()+dx,z=origin.getZ()+dz;
            if (x<bx || x>=bx+16 || z<bz || z>=bz+16) continue;
            if (level.getBlockState(new BlockPos(x,origin.getY()-1,z)).is(MARKERS)) marker=true;
        }
        if (context.random().nextInt(marker ? 10 : 50)!=0) return false;
        var state=AgarthaFlora.block("vael_laced_dead_vael_roots").defaultBlockState();
        if (!state.canSurvive(level,origin)) return false;
        return level.setBlock(origin,state,2);
    }
}
