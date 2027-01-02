package dev.agartha.validation;

import com.google.gson.JsonObject;
import dev.agartha.registry.AgarthaFlora;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;

/** Exercises real sapling stage progression on disposable Overworld platforms, outside home biomes. */
public final class FloraValidation {
    public static final String[] FAMILIES={"frostpine","galewood","cinderthorn","cloudcedar","brinewood","sinterwood","azurecap","hollowwood","moonbirch","crimsonmaple","goldenash","cragpine","bloomwillow","glassroot","dreamcap","bonewood"};
    public static JsonObject run(ServerLevel l){
        JsonObject out=new JsonObject();
        var original=new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<net.minecraft.world.level.block.state.BlockState>();
        for(var state:Blocks.OAK_LEAVES.getStateDefinition().getPossibleStates())original.put(state,200);
        for(var state:Blocks.OAK_SAPLING.getStateDefinition().getPossibleStates())original.put(state,300);
        for(var state:Blocks.DANDELION.getStateDefinition().getPossibleStates())original.put(state,400);
        original.put(AgarthaFlora.block("frostpine_leaves").defaultBlockState(),999);
        var aliases=new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>(original);
        dev.agartha.client.compat.IrisFoliageMaterials.addAliases(original,aliases);
        for(int i=0;i<FAMILIES.length;i++){
            String family=FAMILIES[i];BlockPos origin=new BlockPos(100000+i*32,300,100000);
            for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
                l.setBlock(origin.offset(x,-1,z),Blocks.DIRT.defaultBlockState(),2);
                for(int y=0;y<24;y++)l.setBlock(origin.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);
            }
            var block=(SaplingBlock)AgarthaFlora.block(family+"_sapling");
            l.setBlock(origin,block.defaultBlockState(),2);
            block.advanceTree(l,origin,l.getBlockState(origin),RandomSource.create(12345+i));
            boolean staged=l.getBlockState(origin).is(block)&&l.getBlockState(origin).getValue(SaplingBlock.STAGE)==1;
            block.advanceTree(l,origin,l.getBlockState(origin),RandomSource.create(12345+i));
            boolean grew=l.getBlockState(origin).is(AgarthaFlora.block(family.equals("bloomwillow")
                    ? "bloomwillow_wood" : family+"_log"));
            JsonObject row=new JsonObject();row.addProperty("stage_advanced",staged);row.addProperty("grew",grew);row.addProperty("position",origin.toShortString());
            if(family.equals("bloomwillow")){
                boolean wideBase=true;
                for(int y=0;y<4;y++)for(int x=0;x<2;x++)for(int z=0;z<2;z++)
                    wideBase&=l.getBlockState(origin.offset(x,y,z)).is(AgarthaFlora.block("bloomwillow_wood"));
                row.addProperty("wide_base_2x2",wideBase);
            }
            if(family.equals("cragpine")){
                boolean straight=true;
                for(int y=0;y<6;y++)straight&=l.getBlockState(origin.above(y)).is(AgarthaFlora.block("cragpine_log"));
                row.addProperty("straight_centered_trunk",straight);
            }
            row.addProperty("biome",l.getBiome(origin).unwrapKey().orElseThrow().identifier().toString());
            String[] extras={"cone","tumbleweed","thorns","mist_moss","coral_fruit","crust","shelf","stalagwood","catkin","fallen_leaf","seedpod","boulder_moss","blossom_vine","shard","shelf","ribs"};
            String extra=family+"_"+extras[i];var extraBlock=AgarthaFlora.block(extra);var extraState=extraBlock.defaultBlockState();
            BlockPos ep=origin.offset(-6,0,-6);
            if(extra.endsWith("_shelf"))l.setBlock(ep.east(),AgarthaFlora.block(family+"_log").defaultBlockState(),2);
            if(java.util.Set.of("mist_moss","coral_fruit","catkin","blossom_vine").contains(extras[i]))
                l.setBlock(ep.above(),AgarthaFlora.block(family+"_leaves").defaultBlockState(),2);
            l.setBlock(ep,extraState,2);
            if(extra.endsWith("_shelf")){
                // One without a direction, as older worlds have them, turns to its mushroom; those that grew hang on theirs.
                l.getBlockState(ep).randomTick(l,ep,l.getRandom());
                var facing=AgarthaFlora.ShelfFungus.FACING;
                row.addProperty("shelf_turns",l.getBlockState(ep).is(extraBlock)&&l.getBlockState(ep).getValue(facing)==net.minecraft.core.Direction.WEST);
                int shelves=0,loose=0;
                for(BlockPos p:BlockPos.betweenClosed(origin.offset(-3,0,-3),origin.offset(4,16,4))){
                    var state=l.getBlockState(p);
                    if(!state.is(extraBlock))continue;
                    shelves++;
                    if(!(l.getBlockState(p.relative(state.getValue(facing).getOpposite())).getBlock() instanceof net.minecraft.world.level.block.HugeMushroomBlock))loose++;
                }
                row.addProperty("shelves",shelves);row.addProperty("shelves_loose",loose);
            }
            row.addProperty("extra_survives",extraState.canSurvive(l,ep));
            row.addProperty("extra_drops",!net.minecraft.world.level.block.Block.getDrops(extraState,l,ep,null).isEmpty());
            String foliage=family+((family.equals("azurecap")||family.equals("dreamcap"))?"_cap":family.equals("hollowwood")?"_roots":"_leaves");
            var leaf=AgarthaFlora.block(foliage).defaultBlockState();
            row.addProperty("foliage_alias",leaf.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                    ? aliases.getInt(leaf)==(family.equals("frostpine")?999:200):!aliases.containsKey(leaf));
            row.addProperty("sapling_alias",aliases.getInt(block.defaultBlockState())==300);
            boolean stationary=java.util.Set.of("crust","shelf","mist_moss").contains(extras[i]);
            row.addProperty("extra_alias",stationary?!aliases.containsKey(extraState):aliases.getInt(extraState)==400);
            out.add(family,row);
        }
        return out;
    }
    private FloraValidation(){}
}
