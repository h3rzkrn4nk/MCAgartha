package dev.agartha.validation;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.agartha.boss.DreamArena;
import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.boss.DreamTrials;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;

/** Opt-in dedicated-server smoke check, invoked with the existing validator's "dreams" mode. */
public final class DreamPrototypeValidation {
    private DreamPrototypeValidation() {}
    public static void run(MinecraftServer server) {
        JsonObject report=new JsonObject();
        report.addProperty("seed",server.getWorldData().worldGenOptions().seed());
        report.add("biomes",new JsonObject());
        JsonObject dreams=new JsonObject();report.add("dreams",dreams);
        ServerLevel level=server.getLevel(DreamEncounterManager.ASTRAL);
        if(level==null) throw new IllegalStateException("Astral dimension did not load");
        var commands=server.getCommands().getDispatcher().getRoot().getChild("agartha").getChild("boss").getChild("guardian");
        var debug=commands.getChild("debug");
        if(commands.getChild("start")==null || commands.getChild("phase")==null || commands.getChild("chance")==null
            || commands.getChild("conditions")==null || debug==null || debug.getChild("effects")==null
            || debug.getChild("effects").getChild("on")==null || debug.getChild("effects").getChild("off")==null)
            throw new IllegalStateException("Missing boss commands");
        dreams.addProperty("dimension_loaded",true);dreams.addProperty("commands_registered",true);
        // Use a dedicated test cell; never change a player's arena or Overworld terrain.
        int slot=100;BlockPos o=DreamArena.origin(slot);
        int[] bounds=DreamArena.bounds("water");
        int minChunkX=Math.floorDiv(o.getX()+bounds[0],16),maxChunkX=Math.floorDiv(o.getX()+bounds[3],16);
        int minChunkZ=Math.floorDiv(o.getZ()+bounds[2],16),maxChunkZ=Math.floorDiv(o.getZ()+bounds[5],16);
        for(int x=minChunkX;x<=maxChunkX;x++)
            for(int z=minChunkZ;z<=maxChunkZ;z++) { level.setChunkForced(x,z,true);level.getChunk(x,z); }
        try {
            for(String stage:new String[]{"air","mirror","fire","water","guardian"}) {
                long started=System.nanoTime();
                DreamArena.build(level,slot,stage);
                if(level.getBlockState(o).isAir()) throw new IllegalStateException(stage+" missing spawn floor");
                if(stage.equals("fire")) {
                    BlockPos lake=o.offset(0,DreamArena.FIRE_LAVA_Y,DreamArena.FIRE_CENTER_Z);
                    if(!level.getBlockState(lake).is(Blocks.LAVA) || !level.getBlockState(lake.above(2)).isAir())
                        throw new IllegalStateException("Fire caldera throat is obstructed or missing lava");
                    if(level.getBlockState(o.above()).is(dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get()))
                        throw new IllegalStateException("Fire intro spawn must not burn the participant");
                    int shore=DreamArena.fireCenterX(0)-DreamArena.firePathHalfWidth(0)-1;
                    if(!level.getFluidState(o.offset(shore,0,0)).is(FluidTags.WATER)
                            || !level.getBlockState(o.offset(8,DreamArena.forestHeight(8,8),8)).is(Blocks.GRASS_BLOCK))
                        throw new IllegalStateException("Fire needs adjacent left ocean and intact grassy right forest");
                    int climb=DreamArena.FIRE_SUMMIT_Z-10;
                    if(!level.getBlockState(o.offset(DreamArena.fireCenterX(climb),DreamArena.fireHeight(climb),climb)).is(Blocks.OBSIDIAN)
                            || !level.getBlockState(o.offset(DreamArena.fireCenterX(20),DreamArena.fireHeight(20),20)).is(Blocks.GRASS_BLOCK))
                        throw new IllegalStateException("Fire path must be grass on the meadow and obsidian up the volcano");
                    int ground=DreamArena.forestHeight(8,8);
                    var trunk=level.getBlockState(o.offset(8,ground+1,8)).getBlock();
                    if(ground<=0 || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(trunk)
                            .getNamespace().equals("agartha"))
                        throw new IllegalStateException("Fire forest must be hilly and use Agartha wood");
                }
                if(stage.equals("mirror")) {
                    if(!level.getBlockState(o.offset(-6,2,0)).is(dev.agartha.registry.AgarthaBlocks.MIRROR.get())
                            || !level.getBlockState(o.offset(6,2,0)).is(dev.agartha.registry.AgarthaBlocks.MIRROR.get())
                            || !level.getBlockState(o.offset(0,7,0)).is(dev.agartha.registry.AgarthaBlocks.MIRROR.get())
                            || !level.getBlockState(o.offset(0,0,0)).is(Blocks.BARRIER))
                        throw new IllegalStateException("Mirror corridor walls, ceiling and transparent floor are missing");
                }
                if(stage.equals("water")) {
                    if(!level.getBlockState(o.offset(0,DreamArena.WATER_BOTTOM_Y-1,0)).isAir())
                        throw new IllegalStateException("Water ocean must not have a floor");
                    int waylights=0;
                    for(int[][] route:DreamArena.waterRoutes(12345)) for(int[] point:route)
                        for(BlockPos near:BlockPos.betweenClosed(o.offset(point[0]-6,point[1]-6,point[2]-6),o.offset(point[0]+6,point[1]+6,point[2]+6)))
                            if(level.getBlockState(near).is(Blocks.SEA_LANTERN)) waylights++;
                    if(waylights<12) throw new IllegalStateException("Water generated paths are not visibly marked");
                    if(!level.getFluidState(o.offset(0,DreamArena.WATER_PORTAL_Y,DreamArena.WATER_PORTAL_Z))
                            .is(FluidTags.WATER))
                        throw new IllegalStateException("Water route markers obstruct the portal aperture");
                    for(int[] pocket:DreamArena.WATER_POCKETS) {
                        int edge=pocket[0]+pocket[3];
                        // Water closes each pocket; merged bubbles may open into a neighbour instead.
                        boolean sealed=level.getFluidState(o.offset(edge,pocket[1],pocket[2])).is(FluidTags.WATER)
                                || DreamArena.waterPocketAir(edge,pocket[1],pocket[2]);
                        if(!level.getBlockState(o.offset(pocket[0],pocket[1],pocket[2])).isAir() || !sealed)
                            throw new IllegalStateException("Water air pocket is flooded or not sealed");
                    }
                    if(!level.getBlockState(o.offset(0,DreamArena.WATER_PORTAL_Y-4,DreamArena.WATER_PORTAL_Z))
                            .is(Blocks.CRYING_OBSIDIAN)
                            || !level.getBlockState(o.offset(7,DreamArena.WATER_PORTAL_Y,DreamArena.WATER_PORTAL_Z)).is(Blocks.SEA_LANTERN))
                        throw new IllegalStateException("Water submerged portal frame or its lantern halo is missing");
                }
                if(!stage.equals("guardian")) {
                    try(DreamTrials trials=new DreamTrials(stage,o)) {
                        for(int tick=0;tick<=DreamArena.introTicks(stage);tick++) trials.intro(level,tick);
                        if(stage.equals("water") && !level.getFluidState(o).is(FluidTags.WATER))
                            throw new IllegalStateException("Water intro did not sink the starting platform");
                        if(stage.equals("air")) {
                            int[] first=DreamArena.AIR[1], goal=DreamArena.AIR[DreamArena.AIR.length-1];
                            if(level.getBlockState(o.offset(first[0],first[1],first[2])).isAir())
                                throw new IllegalStateException("Air opening segment did not assemble");
                            if(!level.getBlockState(o.offset(goal[0],goal[1],goal[2])).isAir())
                                throw new IllegalStateException("Air goal assembled before its checkpoint");
                        }
                    }
                } else if(stage.equals("guardian")) {
                    if(!level.getBlockState(o.offset(DreamArena.GUARDIAN_RADIUS,0,0)).is(Blocks.BARRIER))
                        throw new IllegalStateException("Guardian arena radius is not built");
                    if(!level.getBlockState(o.offset(DreamArena.GUARDIAN_RADIUS-1,3,0)).is(Blocks.BARRIER))
                        throw new IllegalStateException("Guardian arena perimeter is not built");
                    for(int[] anchor:new int[][]{{0,15},{-13,-8},{13,-8}})
                        if(!level.getBlockState(o.offset(anchor[0],2,anchor[1])).isAir())
                            throw new IllegalStateException("Guardian arena must have no pillars");
                }
                DreamArena.clear(level,slot,stage);
                if(!level.getBlockState(o).isAir()) throw new IllegalStateException(stage+" cleanup left spawn floor");
                dreams.addProperty(stage+"_build_intro_clear_ms",(System.nanoTime()-started)/1_000_000);
            }
            dreams.add("session_simulation",DreamSessionValidation.run(server));
            dreams.addProperty("passed",true);
            Path out=Path.of(System.getProperty("agartha.validate.out","agartha-validation.json"));
            if(out.getParent()!=null) Files.createDirectories(out.getParent());
            Files.writeString(out,new GsonBuilder().setPrettyPrinting().create().toJson(report));
        } catch(java.io.IOException ex) { throw new IllegalStateException("Could not save Guardian validation",ex); }
        finally {
            for(int x=minChunkX;x<=maxChunkX;x++)
                for(int z=minChunkZ;z<=maxChunkZ;z++) level.setChunkForced(x,z,false);
        }
        if(Boolean.parseBoolean(System.getProperty("agartha.validate.stop","true"))) SeedValidator.finish(server);
    }
}
